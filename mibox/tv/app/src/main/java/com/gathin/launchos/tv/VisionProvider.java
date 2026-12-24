package com.gathin.launchos.tv;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Process;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * What the home screen shows of this app, read only: what can be resumed, and a search in the lists kept on the box.
 * Only an app signed with the same key gets an answer. Nothing here says where the account is or what a stream's
 * address is. The home screen is in front of the whole family, so what the parental code guards is left out whether
 * or not the code was given here.
 *
 * <p>{@code /resume}: {@link #RESUME_COLUMNS}, the latest first. {@code /search?q=}: {@link #SEARCH_COLUMNS}, at most
 * {@link #MAX_RESULTS}. {@link OpenActivity} opens a line. Runs on Android's binder threads: it reads the preferences
 * and {@link CatalogueDb} itself and leaves the screens' own caches alone.
 */
public final class VisionProvider extends ContentProvider {
    static final String[] RESUME_COLUMNS = {"id", "kind", "title", "subtitle", "position", "duration", "art"};
    static final String[] SEARCH_COLUMNS = {"id", "kind", "title", "subtitle"};
    static final int MAX_RESULTS = 20, MAX_RESUME = 12, MAX_ART_BYTES = 60 * 1024;
    private static final int ART_WIDTH = 480;

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        Context c = getContext();
        if (c == null) return null;
        checkCaller(c);
        List<String> path = uri.getPathSegments();
        String what = path.size() == 1 ? path.get(0) : "";
        if (what.equals("resume")) return resume(c);
        if (what.equals("search")) return search(c, uri.getQueryParameter("q"));
        throw new IllegalArgumentException("Unknown path");
    }

    private static void checkCaller(Context c) {
        if (c.getPackageManager().checkSignatures(Binder.getCallingUid(), Process.myUid())
                != PackageManager.SIGNATURE_MATCH) {
            throw new SecurityException("Not signed with the same key");
        }
    }

    // ---- what may be shown ----

    /** The parental rule for the home screen, worked out from what is on disk. */
    private static final class Judge {
        final String account;
        final Groups groups;
        final boolean code, hideAdult;
        final Set<String> hiddenChannels;

        Judge(Context c, Account a) {
            account = AccountStore.key(a);
            groups = Groups.get(c);
            Channels chs = Channels.get(c);
            hiddenChannels = chs == null ? Collections.emptySet() : chs.hiddenIds();
            code = Parental.hasCode(c);
            hideAdult = code || Options.hideAdult(c);
        }

        boolean shows(CatalogueDb.Hit h) {
            if (h.section == Xtream.Section.LIVE && hiddenChannels.contains(h.id)) return false;
            return VisionProvider.shows(h.adult, group(h), code, hideAdult,
                    groups == null || h.categoryId.isEmpty() ? null : groups.choice(h.section, h.categoryId));
        }

        /** Remembered from before, and not in the lists kept: the group must be known not to be for adults. */
        boolean shows(Context c, Xtream.Section s, String category, boolean adult) {
            Access.Adult g = Groups.keptSafe(c, account, s).contains(category) ? Access.Adult.NO : Access.Adult.UNKNOWN;
            return VisionProvider.shows(adult, g, code, hideAdult,
                    groups == null || category.isEmpty() ? null : groups.choice(s, category));
        }
    }

    /** What the panel's name for the group says; in no group, there is nothing to hold against it but its own mark. */
    static Access.Adult group(CatalogueDb.Hit h) {
        if (h.categoryId.isEmpty()) return Access.Adult.NO;
        return h.groupName == null ? Access.Adult.UNKNOWN : Smart.adult(h.groupName) ? Access.Adult.YES : Access.Adult.NO;
    }

    static boolean shows(boolean adult, Access.Adult group, boolean code, boolean hideAdult, Boolean choice) {
        return !Access.hidden(adult, group, code, hideAdult, choice);
    }

    // ---- /resume ----

    private static Cursor resume(Context c) {
        MatrixCursor out = new MatrixCursor(RESUME_COLUMNS);
        Account a = AccountStore.load(c);
        if (a == null) return out;
        Judge judge = new Judge(c, a);
        CatalogueDb db = CatalogueDb.get(c);
        JSONObject stopped = History.stored(c, judge.account, History.RESUME);
        JSONObject series = History.stored(c, judge.account, History.SERIES);
        for (History.Entry e : latest(stopped)) {
            if (out.getCount() >= MAX_RESUME) break;
            boolean episode = !e.extra.isEmpty();
            Xtream.Section s = episode ? Xtream.Section.SERIES : Xtream.Section.MOVIES;
            CatalogueDb.Hit h = db.find(judge.account, s, episode ? e.extra : e.id);
            JSONObject of = episode ? series.optJSONObject(e.extra) : null;
            String category = of != null ? of.optString(History.S_CAT) : e.category;
            boolean adult = e.adult || (of != null && of.optBoolean(History.S_ADULT));
            if (h != null ? !judge.shows(h) : !judge.shows(c, s, category, adult)) continue;
            String title, sub, picture = e.image;
            if (episode) {
                title = h != null ? h.title : of == null ? e.name : Names.clean(of.optString(History.S_NAME)).title;
                sub = of != null && e.id.equals(of.optString(History.S_EPISODE))
                        ? c.getString(R.string.home_episode, of.optInt(History.S_SEASON), of.optInt(History.S_NUM)) : e.name;
                if (picture.isEmpty() && of != null) picture = of.optString(History.S_COVER);
            } else {
                title = h != null ? h.title : e.film().title;
                sub = h == null ? "" : Ui.meta(h.year > 0 ? String.valueOf(h.year) : "", h.genre);
            }
            out.addRow(new Object[]{e.id, episode ? OpenActivity.EPISODE : OpenActivity.MOVIE, title, sub, e.position,
                    e.duration, Images.thumbnail(c, picture, ART_WIDTH, MAX_ART_BYTES)});
        }
        return out;
    }

    /** What was stopped part way, the latest first, one episode per series. Pure. */
    static List<History.Entry> latest(JSONObject stopped) {
        List<History.Entry> all = new ArrayList<>();
        for (Iterator<String> it = stopped.keys(); it.hasNext(); ) {
            String k = it.next();
            JSONObject o = stopped.optJSONObject(k);
            if (o == null || k.length() < 3) continue;
            History.Entry e = History.entry(k.substring(2), o);
            // An episode without its series cannot be opened again.
            if (k.startsWith("m:") ? e.extra.isEmpty() : k.startsWith("e:") && !e.extra.isEmpty()) all.add(e);
        }
        all.sort((x, y) -> Long.compare(y.at, x.at));
        Set<String> seen = new HashSet<>();
        List<History.Entry> out = new ArrayList<>();
        for (History.Entry e : all) if (e.extra.isEmpty() || seen.add(e.extra)) out.add(e);
        return out;
    }

    // ---- /search ----

    private static Cursor search(Context c, String q) {
        MatrixCursor out = new MatrixCursor(SEARCH_COLUMNS);
        Account a = AccountStore.load(c);
        String words = q == null ? "" : Names.fold(q.length() > 64 ? q.substring(0, 64) : q).trim();
        if (a == null || words.length() < 2) return out;
        Judge judge = new Judge(c, a);
        List<List<CatalogueDb.Hit>> found = new ArrayList<>();
        for (Xtream.Section s : new Xtream.Section[]{Xtream.Section.MOVIES, Xtream.Section.SERIES, Xtream.Section.LIVE}) {
            List<CatalogueDb.Hit> shown = new ArrayList<>();
            // More than needed: what may not be shown is taken out after.
            for (CatalogueDb.Hit h : CatalogueDb.get(c).search(judge.account, s, words, MAX_RESULTS * 6)) {
                if (shown.size() < MAX_RESULTS && judge.shows(h)) shown.add(h);
            }
            found.add(shown);
        }
        for (CatalogueDb.Hit h : shared(found, MAX_RESULTS)) {
            String kind = h.section == Xtream.Section.LIVE ? OpenActivity.LIVE
                    : h.section == Xtream.Section.MOVIES ? OpenActivity.MOVIE : OpenActivity.SERIES;
            String sub = h.section == Xtream.Section.LIVE ? Ui.meta(c.getString(R.string.home_channel), h.tag)
                    : Ui.meta(h.section == Xtream.Section.SERIES ? c.getString(R.string.home_series) : "",
                    h.year > 0 ? String.valueOf(h.year) : "", h.genre);
            out.addRow(new Object[]{h.id, kind, h.title, sub});
        }
        return out;
    }

    /** The first of each list in turn, up to max, then each list's lines together: every kind has its chance. Pure. */
    static <X> List<X> shared(List<List<X>> lists, int max) {
        int[] taken = new int[lists.size()];
        int total = 0;
        boolean more = true;
        while (more && total < max) {
            more = false;
            for (int i = 0; i < taken.length && total < max; i++) {
                if (taken[i] >= lists.get(i).size()) continue;
                taken[i]++;
                total++;
                more = true;
            }
        }
        List<X> out = new ArrayList<>();
        for (int i = 0; i < taken.length; i++) out.addAll(lists.get(i).subList(0, taken[i]));
        return out;
    }

    // ---- read only ----

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read only");
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        throw new UnsupportedOperationException("Read only");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException("Read only");
    }
}
