package com.gathin.tvhome.mibox;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.TransitionDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.gathin.launchos.design.Motion;

import java.util.ArrayList;
import java.util.List;

/**
 * The music player's screen. Three pages, one over the other: the library behind its tabs, one collection (an album, an
 * artist), and what plays (MusicNow). Back goes to the page before. Everything is a view made here, in the Vision look.
 *
 * <p>Listens to MusicLibrary and MusicPlayer while resumed; everything runs on the main thread.
 */
public final class MusicActivity extends Activity implements MusicLibrary.Listener, MusicPlayer.Listener {
    /** Extra: open on what plays, when something does. */
    static final String NOW = "playing_first";
    private static final int ASK = 7, HOME = 0, ALBUMS = 1, ARTISTS = 2, TITLES = 3, LIKED = 4, SEARCH = 5;
    private static final int COLUMNS = 5, MOST = 80;
    private static final long STEP_MS = 10_000;

    private MusicLibrary library;
    private MusicPlayer player;
    /** The lines of every list of this screen, passed from one to the other. */
    final androidx.recyclerview.widget.RecyclerView.RecycledViewPool lines = MusicList.pool();
    private ImageView light;
    private FrameLayout shelf, one;
    private MusicNow now;
    /** The pages under the one in front, the first at the bottom. */
    private final List<View> under = new ArrayList<>();
    private View front;
    private long turnedAt;
    private boolean touched;

    // the library
    private Tabs tabs;
    private int tab = HOME;
    private EditText field;
    private MusicList list;
    private LinearLayout chip, hero;
    private CoverView chipCover, heroCover;
    private TextView chipTitle, heroLabel, heroTitle, heroArtist;
    private EqualizerView chipBars;
    private MusicUi.Line heroLine;
    private LinearLayout heroPlay, heroOpen;
    private String showing = "";

    // one collection
    private MusicLibrary.Collection collection;
    private CoverView cover;
    private TextView name, by, count;
    private LinearLayout playAll, mixAll;
    private MusicList tracks;
    private Bitmap collectionLight, nowLight, lit;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        library = MusicLibrary.get(this);
        player = MusicPlayer.get(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Vision.BLACK);
        light = new ImageView(this);
        light.setScaleType(ImageView.ScaleType.FIT_XY);
        light.setVisibility(View.GONE);
        root.addView(light, new FrameLayout.LayoutParams(MusicUi.FILL, MusicUi.FILL));
        shelf = shelf();
        one = one();
        now = new MusicNow(this, player, library);
        now.cover.tell(b -> MusicCovers.get(this).light(b, l -> {
            nowLight = l;
            shine();
        }));
        for (View v : new View[]{shelf, one, now}) {
            v.setVisibility(View.GONE);
            root.addView(v, new FrameLayout.LayoutParams(MusicUi.FILL, MusicUi.FILL));
        }
        setContentView(root);
        front = shelf;
        shelf.setVisibility(View.VISIBLE);
        arrive(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        arrive(i);
    }

    private void arrive(Intent i) {
        if (!i.getBooleanExtra(NOW, false) || player.track() == null || front == now) return;
        under.add(front);
        front.setVisibility(View.GONE);
        front = now;
        now.setVisibility(View.VISIBLE);
        now.opened();
        now.focus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        library.addListener(this);
        player.addListener(this);
        // The library follows drives and files on its own (mounts, the media index): read it here only once.
        if (!library.scanned()) library.refresh();
        libraryChanged();
        playerChanged();
        now.run(front == now);
        list.warm();
        if (getCurrentFocus() == null) focusPage();
    }

    @Override
    protected void onPause() {
        super.onPause();
        library.removeListener(this);
        player.removeListener(this);
        shelf.removeCallbacks(tick);
        now.run(false);
        list.rest();
        chipBars.setPlaying(false);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        library.refresh();
    }

    // ---- from page to page ----

    private void open(View page) {
        if (page == front) return;
        under.remove(page);
        under.add(front);
        turn(page, 1);
    }

    /** False on the first page: the screen closes. */
    private boolean goBack() {
        if (under.isEmpty()) return false;
        View page = under.remove(under.size() - 1);
        // Only the page of a collection that has gone since is passed over.
        if (page == one && collection != null && library.find(collection.key) == null && !under.isEmpty()) page = under.remove(under.size() - 1);
        turn(page, -1);
        return true;
    }

    private void turn(View page, int way) {
        View was = front;
        front = page;
        turnedAt = android.os.SystemClock.uptimeMillis();
        page.animate().cancel();
        was.animate().cancel();
        page.setVisibility(View.VISIBLE);
        if (page == now) {
            now.opened();
            now.focus();
        } else {
            focusPage();
        }
        now.run(page == now);
        shine();
        if (Vision.moves(this)) {
            page.setAlpha(0);
            page.setTranslationX(way * Vision.px(this, 28));
            page.animate().alpha(1).translationX(0).setDuration(Motion.LONG).setInterpolator(Motion.ENTER).withEndAction(null).start();
            was.animate().alpha(0).setDuration(Motion.SHORT).withEndAction(() -> {
                if (front != was) was.setVisibility(View.GONE);
            }).start();
        } else {
            page.setAlpha(1);
            page.setTranslationX(0);
            was.setVisibility(View.GONE);
        }
    }

    private void focusPage() {
        if (front == now) now.focus();
        else if (front == one) tracks.into();
        else if (list.open()) list.into();
        else tabs.getChildAt(tab).requestFocus();
    }

    /** The light of the picture in front, behind its page; the library stays black. */
    private void shine() {
        Bitmap want = front == now ? nowLight : front == one ? collectionLight : null;
        if (want == lit) return;
        Drawable from = lit == null ? new ColorDrawable(0) : new BitmapDrawable(getResources(), lit);
        Drawable to = want == null ? new ColorDrawable(0) : new BitmapDrawable(getResources(), want);
        lit = want;
        light.setVisibility(View.VISIBLE);
        TransitionDrawable t = new TransitionDrawable(new Drawable[]{from, to});
        t.setCrossFadeEnabled(true);
        light.setImageDrawable(t);
        int time = Vision.moves(this) ? 420 : 0;
        t.startTransition(time);
        // Two pictures only while one takes over from the other.
        light.removeCallbacks(settle);
        light.postDelayed(settle, time + 60);
    }

    private final Runnable settle = new Runnable() {
        @Override
        public void run() {
            if (lit == null) light.setVisibility(View.GONE);
            else light.setImageBitmap(lit);
        }
    };

    // ---- the library ----

    private FrameLayout shelf() {
        FrameLayout f = page();
        list = new MusicList(this, COLUMNS, 48, player, library, lines);
        list.forceHasOverlappingRendering(false);
        f.addView(list, MusicUi.at(this, 0, 76, 960, 464));
        // Lines fade under the tabs rather than being cut.
        View fade = new View(this);
        fade.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Vision.BLACK, 0}));
        fade.setVisibility(View.INVISIBLE);
        f.addView(fade, MusicUi.at(this, 0, 76, 960, 16));
        list.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@androidx.annotation.NonNull androidx.recyclerview.widget.RecyclerView v, int x, int y) {
                fade.setVisibility(tab != SEARCH && v.canScrollVertically(-1) ? View.VISIBLE : View.INVISIBLE);
            }
        });
        tabs = new Tabs(this);
        String[] names = {"Accueil", "Albums", "Artistes", "Titres", getString(R.string.mibox_music_favorites), "Recherche"};
        for (int i = 0; i < names.length; i++) {
            int at = i;
            TextView t = tabs.add(names[i], i, Vision.BODY);
            t.setOnFocusChangeListener((v, on) -> {
                shelf.removeCallbacks(arriveAt);
                if (!on || at == tab) return;
                wanted = at;
                shelf.postDelayed(arriveAt, 140);   // passing over a tab does not open it
            });
            t.setOnClickListener(v -> {
                arriveAt.run();
                down();
            });
        }
        tabs.choose(tabs.getChildAt(HOME));
        f.addView(tabs, MusicUi.at(this, 32, 27, MusicUi.WRAP, MusicUi.WRAP));

        field = new EditText(this);
        field.setHint("Titre, artiste, album ou numéro");
        field.setHintTextColor(Vision.IVORY_3);
        field.setTextColor(Vision.IVORY);
        field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, Vision.HEADING);
        field.setTypeface(UiFonts.regular(this));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setBackground(Edge.glass(this, 16, 0xFF14171D));
        field.setForeground(Edge.onFocus(this, 16));
        field.setPadding(Vision.px(this, 16), Vision.px(this, 12), Vision.px(this, 16), Vision.px(this, 12));
        field.setVisibility(View.GONE);
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                shelf.removeCallbacks(search);
                shelf.postDelayed(search, 200);
            }
        });
        f.addView(field, MusicUi.at(this, 48, 84, 864, MusicUi.WRAP));

        chip = new LinearLayout(this);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setFocusable(true);
        chip.setClickable(true);
        chip.setBackground(Row.ground(this, 20));
        chip.setPadding(Vision.px(this, 5), Vision.px(this, 4), Vision.px(this, 14), Vision.px(this, 4));
        chipCover = new CoverView(this, 15).small();
        chip.addView(chipCover, new LinearLayout.LayoutParams(Vision.px(this, 30), Vision.px(this, 30)));
        chipTitle = Vision.text(this, "", Vision.SMALL, Vision.IVORY, true);
        chipTitle.setMaxWidth(Vision.px(this, 150));
        chipTitle.setDuplicateParentStateEnabled(true);
        chipTitle.setTextColor(Row.ink(Vision.IVORY));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(MusicUi.WRAP, MusicUi.WRAP);
        tp.setMargins(Vision.px(this, 10), 0, Vision.px(this, 10), 0);
        chip.addView(chipTitle, tp);
        chipBars = new EqualizerView(this);
        chip.addView(chipBars, new LinearLayout.LayoutParams(Vision.px(this, 16), Vision.px(this, 13)));
        chip.setOnClickListener(v -> open(now));
        chip.setOnFocusChangeListener((v, on) -> chipBars.setColor(on ? 0xFF101216 : Vision.accent(this)));
        chipBars.setColor(Vision.accent(this));
        chip.setVisibility(View.GONE);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(MusicUi.WRAP, MusicUi.WRAP, Gravity.TOP | Gravity.END);
        cp.topMargin = Vision.px(this, 27);
        cp.rightMargin = Vision.px(this, 48);
        f.addView(chip, cp);
        hero = hero();
        return f;
    }

    private FrameLayout page() {
        FrameLayout f = new FrameLayout(this);
        f.setClipChildren(false);
        f.forceHasOverlappingRendering(false);
        return f;
    }

    /** What plays, or played last, at the top of the first tab. */
    private LinearLayout hero() {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setClipChildren(false);
        h.setClipToPadding(false);
        h.setPadding(Vision.px(this, 9), Vision.px(this, 6), Vision.px(this, 9), Vision.px(this, 12));
        heroCover = new CoverView(this, 16);
        h.addView(heroCover, new LinearLayout.LayoutParams(Vision.px(this, 154), Vision.px(this, 154)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setClipChildren(false);
        heroLabel = Vision.text(this, "", Vision.SMALL, Vision.accent(this), true);
        heroTitle = Vision.text(this, "", Vision.TITLE, Vision.IVORY, true);
        heroArtist = Vision.text(this, "", Vision.BODY, Vision.IVORY_2, false);
        heroLine = new MusicUi.Line(this);
        t.addView(heroLabel);
        t.addView(heroTitle, below(6));
        t.addView(heroArtist, below(5));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Vision.px(this, 320), Vision.px(this, 8));
        lp.topMargin = Vision.px(this, 8);
        t.addView(heroLine, lp);
        LinearLayout b = new LinearLayout(this);
        b.setClipChildren(false);
        heroPlay = MusicUi.pill(this, R.drawable.mibox_ic_play, getString(R.string.mibox_music_card_resume), () -> {
            boolean fresh = player.track() == null;
            player.toggle();
            if (fresh && player.track() != null) open(now);
        });
        heroOpen = MusicUi.pill(this, R.drawable.mibox_ic_lyrics, "Plein écran", () -> open(now));
        b.addView(heroPlay);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(MusicUi.WRAP, MusicUi.WRAP);
        op.setMarginStart(Vision.px(this, 12));
        b.addView(heroOpen, op);
        t.addView(b, below(14));
        LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(0, MusicUi.WRAP, 1);
        xp.setMarginStart(Vision.px(this, 26));
        h.addView(t, xp);
        return h;
    }

    private LinearLayout.LayoutParams below(float dp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MusicUi.WRAP, MusicUi.WRAP);
        p.topMargin = Vision.px(this, dp);
        return p;
    }

    private int wanted;
    private final Runnable arriveAt = () -> {
        if (wanted != tab) choose(wanted);
    };

    private void choose(int to) {
        tab = to;
        tabs.choose(tabs.getChildAt(to));
        field.setVisibility(to == SEARCH ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) list.getLayoutParams();
        p.topMargin = Vision.px(this, to == SEARCH ? 142 : 76);
        p.height = Vision.px(this, 540) - p.topMargin;
        list.setLayoutParams(p);
        showing = "";
        fill();
        chip();
        if (Vision.moves(this)) {
            list.setAlpha(0);
            list.animate().alpha(1).setDuration(Motion.MEDIUM).setInterpolator(Motion.ENTER).start();
        }
    }

    private final Runnable search = () -> {
        if (tab == SEARCH) {
            showing = "";
            fill();
        }
    };

    /** The lines of the tab, made again only when what they are made of has changed. */
    private void fill() {
        boolean fresh = showing.isEmpty();
        String sign = sign();
        if (sign.equals(showing)) return;
        showing = sign;
        List<MusicList.Item> items = items();
        if (fresh) list.start(items);
        else list.set(items);
    }

    private String sign() {
        StringBuilder s = new StringBuilder().append(tab).append(MusicLibrary.canRead(this)).append(library.scanned()).append(heroShown()).append('\n');
        for (MusicLibrary.Collection c : library.collections()) s.append(c.key).append(c.tracks.size()).append(c.added()).append('\n');
        if (tab == HOME) for (MusicLibrary.Collection c : library.recent()) s.append(c.key).append('\n');
        if (tab == LIKED) for (MusicLibrary.Track t : library.favorites().tracks) s.append(t.uri).append('\n');
        return s.toString();
    }

    private List<MusicList.Item> items() {
        List<MusicList.Item> out = new ArrayList<>();
        List<MusicLibrary.Collection> all = library.collections();
        if (all.isEmpty()) {
            boolean may = MusicLibrary.canRead(this);
            String say = getString(!may ? R.string.mibox_music_need_access : library.scanned() ? R.string.mibox_music_nothing : R.string.mibox_music_searching);
            out.add(MusicList.Item.view("say", message(say, may ? null : MusicUi.pill(this, R.drawable.mibox_ic_storage, getString(R.string.mibox_music_allow),
                    () -> requestPermissions(new String[]{MusicLibrary.permission()}, ASK)))));
            return out;
        }
        switch (tab) {
            case HOME:
                if (heroShown()) out.add(MusicList.Item.view("hero", hero));
                List<MusicLibrary.Collection> recent = library.recent();
                if (!recent.isEmpty()) {
                    out.add(MusicList.Item.head("Écoutés récemment"));
                    for (MusicLibrary.Collection c : recent.subList(0, Math.min(COLUMNS, recent.size()))) out.add(card("recent", c));
                }
                List<MusicLibrary.Collection> fresh = new ArrayList<>(all);
                if (all.size() > COLUMNS) fresh.sort((a, b) -> Long.compare(b.added(), a.added()));
                out.add(MusicList.Item.head(all.size() > COLUMNS ? "Ajoutés récemment" : "Vos albums"));
                for (MusicLibrary.Collection c : fresh.subList(0, Math.min(2 * COLUMNS, fresh.size()))) out.add(card("new", c));
                break;
            case ALBUMS:
                for (MusicLibrary.Collection c : all) out.add(card("all", c));
                break;
            case ARTISTS:
                for (MusicLibrary.Collection c : library.artists()) out.add(card("artist", c));
                if (out.isEmpty()) out.add(MusicList.Item.view("say", message("Aucun artiste n’est indiqué dans vos fichiers.", null)));
                break;
            case TITLES:
                songs(out, library.titles());
                break;
            case LIKED:
                if (library.favorites().tracks.isEmpty()) out.add(MusicList.Item.view("say", message(getString(R.string.mibox_music_favorites_empty), null)));
                else songs(out, library.favorites());
                break;
            default:
                found(out, field.getText().toString());
                break;
        }
        return out;
    }

    private void songs(List<MusicList.Item> out, MusicLibrary.Collection c) {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setClipChildren(false);
        b.setClipToPadding(false);
        b.setPadding(Vision.px(this, 9), Vision.px(this, 6), 0, Vision.px(this, 16));
        b.addView(MusicUi.pill(this, R.drawable.mibox_ic_play, getString(R.string.mibox_music_play), () -> play(c, 0)));
        LinearLayout mix = MusicUi.pill(this, R.drawable.mibox_sym_shuffle, "Aléatoire", () -> mix(c));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MusicUi.WRAP, MusicUi.WRAP);
        p.setMargins(Vision.px(this, 12), 0, Vision.px(this, 18), 0);
        b.addView(mix, p);
        b.addView(Vision.text(this, MusicUi.join(MusicUi.tracks(c.tracks.size()), MusicUi.lasts(c.durationMs())), Vision.BODY, Vision.IVORY_3, false));
        out.add(MusicList.Item.view("play", b));
        for (int i = 0; i < c.tracks.size(); i++) out.add(track(c, i, false));
    }

    private void found(List<MusicList.Item> out, String typed) {
        if (typed.trim().isEmpty()) {
            out.add(MusicList.Item.view("say", message("Tapez quelques lettres : les résultats arrivent aussitôt.", null)));
            return;
        }
        MusicLibrary.Query q = MusicLibrary.Query.of(typed);
        List<MusicLibrary.Collection> hits = new ArrayList<>();
        for (MusicLibrary.Collection c : library.artists()) if (q.matches(MusicLibrary.fold(c.name))) hits.add(c);
        for (MusicLibrary.Collection c : library.collections()) if (q.matches(MusicLibrary.fold(c.name + " " + c.album))) hits.add(c);
        if (!hits.isEmpty()) {
            out.add(MusicList.Item.head("Artistes et albums"));
            for (MusicLibrary.Collection c : hits.subList(0, Math.min(2 * COLUMNS, hits.size()))) out.add(card("found", c));
        }
        MusicLibrary.Collection titles = library.titles();
        int n = 0;
        for (int i = 0; i < titles.tracks.size() && n < MOST; i++) {
            if (!q.matches(titles.tracks.get(i).searchKey)) continue;
            if (n++ == 0) out.add(MusicList.Item.head("Titres"));
            out.add(track(titles, i, false));
        }
        if (out.isEmpty()) out.add(MusicList.Item.view("say", message("Rien trouvé pour « " + typed.trim() + " ».", null)));
    }

    private View message(String text, View button) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setClipChildren(false);
        b.setClipToPadding(false);
        b.setPadding(Vision.px(this, 9), Vision.px(this, 20), 0, Vision.px(this, 10));
        TextView t = Vision.wrap(Vision.text(this, text, Vision.BODY, Vision.IVORY_2, false), 4);
        t.setLineSpacing(0, 1.3f);
        t.setMaxWidth(Vision.px(this, 560));
        b.addView(t);
        if (button != null) b.addView(button, below(20));
        return b;
    }

    private MusicList.Item card(String part, MusicLibrary.Collection c) {
        boolean artist = c.key.startsWith(MusicLibrary.ARTIST);
        String by = artist ? "" : c.artist();
        return MusicList.Item.card(part, c, by.isEmpty() ? MusicUi.tracks(c.tracks.size()) : by, artist, () -> open(c), () -> {
            MiboxMenu m = menu(c.name);
            m.addAction(R.drawable.mibox_ic_play, getString(R.string.mibox_music_play), () -> {
                m.dismiss();
                play(c, 0);
            });
            m.addAction(R.drawable.mibox_sym_shuffle, "Lecture aléatoire", () -> {
                m.dismiss();
                mix(c);
            });
            m.show();
        });
    }

    private MusicList.Item track(MusicLibrary.Collection c, int i, boolean numbered) {
        MusicLibrary.Track t = c.tracks.get(i);
        String of = c == collection && t.artist.equals(c.artist()) ? "" : t.artist;
        return MusicList.Item.track(t, numbered ? i + 1 : 0, numbered ? of : MusicUi.join(t.artist, t.record()), () -> {
            // The one playing is not started again.
            if (t.equals(player.track())) open(now);
            else play(c, i);
        }, () -> menu(c, t));
    }

    private MiboxMenu menu(String title) {
        View on = getCurrentFocus() == null ? front : getCurrentFocus();
        MiboxMenu m = new MiboxMenu(this, on, R.string.mibox_music_title);
        int[] at = new int[2];
        on.getLocationInWindow(at);
        if (at[1] + on.getHeight() > Vision.px(this, 290)) m.above();   // no room left under it
        m.edged(title);
        return m;
    }

    private void menu(MusicLibrary.Collection c, MusicLibrary.Track t) {
        MiboxMenu m = menu(t.title);
        m.addAction(R.drawable.mibox_ic_line_play, "Lire ensuite", () -> {
            m.dismiss();
            queue(t, true, c);
        });
        m.addAction(R.drawable.mibox_sym_queue, "Ajouter à la file", () -> {
            m.dismiss();
            queue(t, false, c);
        });
        boolean liked = library.isFavorite(t);
        m.addAction(liked ? R.drawable.mibox_ic_heart : R.drawable.mibox_ic_heart_outline, getString(liked ? R.string.mibox_music_favorite_remove : R.string.mibox_music_favorite_add), () -> {
            m.dismiss();
            library.toggleFavorite(t);
        });
        MusicLibrary.Collection artist = t.artist.isEmpty() ? null : library.find(MusicLibrary.ARTIST + MusicLibrary.fold(MusicLibrary.mainArtist(t.artist)));
        if (artist != null && !artist.key.equals(c.key)) {
            m.addAction(R.drawable.mibox_sym_person, "Voir l’artiste", () -> {
                m.dismiss();
                open(artist);
            });
        }
        m.show();
    }

    private void queue(MusicLibrary.Track t, boolean next, MusicLibrary.Collection c) {
        boolean waits = player.track() != null;
        player.queue(t, next, c);
        if (waits) android.widget.Toast.makeText(this, next ? "Lu après ce titre" : "Ajouté à la fin de la file", android.widget.Toast.LENGTH_SHORT).show();
    }

    private void play(MusicLibrary.Collection c, int i) {
        player.play(c, i);
        open(now);
    }

    private void mix(MusicLibrary.Collection c) {
        player.playShuffled(c);
        open(now);
    }

    // ---- one collection ----

    private FrameLayout one() {
        FrameLayout f = page();
        cover = new CoverView(this, 18);
        cover.tell(b -> MusicCovers.get(this).light(b, l -> {
            collectionLight = l;
            shine();
        }));
        f.addView(cover, MusicUi.at(this, 48, 60, 232, 232));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setClipChildren(false);
        name = Vision.wrap(Vision.text(this, "", Vision.HEADING, Vision.IVORY, true), 2);
        by = Vision.text(this, "", Vision.BODY, Vision.IVORY_2, false);
        count = Vision.text(this, "", Vision.SMALL, Vision.IVORY_3, false);
        t.addView(name);
        t.addView(by, below(5));
        t.addView(count, below(5));
        playAll = MusicUi.pill(this, R.drawable.mibox_ic_play, getString(R.string.mibox_music_play), () -> play(collection, 0));
        mixAll = MusicUi.pill(this, R.drawable.mibox_sym_shuffle, "Aléatoire", () -> mix(collection));
        t.addView(playAll, below(16));
        t.addView(mixAll, below(10));
        f.addView(t, MusicUi.at(this, 48, 310, 232, MusicUi.WRAP));
        tracks = new MusicList(this, 1, 48, player, library, lines);
        f.addView(tracks, MusicUi.at(this, 278, 0, 682, 540));
        tracks.setPadding(tracks.getPaddingLeft(), Vision.px(this, 48), tracks.getPaddingRight(), Vision.px(this, 48));
        return f;
    }

    private void open(MusicLibrary.Collection c) {
        boolean other = collection == null || !collection.key.equals(c.key);
        fill(c);
        if (other) {
            tracks.start(lines(c));
            // An album opens on the track playing, when it is one of its own.
            MusicLibrary.Track t = player.track();
            tracks.into(t != null && c.tracks.contains(t) ? "track:" + t.uri : null);
        }
        if (front == one) tracks.into();
        else open(one);
    }

    private void fill(MusicLibrary.Collection c) {
        collection = c;
        cover.show(c);
        name.setText(c.name);
        String artist = c.key.startsWith(MusicLibrary.ARTIST) ? "" : c.artist();
        by.setText(artist);
        by.setVisibility(artist.isEmpty() ? View.GONE : View.VISIBLE);
        count.setText(MusicUi.join(MusicUi.tracks(c.tracks.size()), MusicUi.lasts(c.durationMs())));
    }

    private List<MusicList.Item> lines(MusicLibrary.Collection c) {
        List<MusicList.Item> out = new ArrayList<>();
        for (int i = 0; i < c.tracks.size(); i++) out.add(track(c, i, !c.key.startsWith(MusicLibrary.ARTIST)));
        return out;
    }

    // ---- what changes ----

    @Override
    public void libraryChanged() {
        fill();
        list.refresh();
        if (collection != null) {
            MusicLibrary.Collection c = library.find(collection.key);
            if (c != null && !c.tracks.equals(collection.tracks)) {
                fill(c);
                tracks.set(lines(c));
            } else if (c == null && front == one) {
                goBack();   // its drive was taken out
            }
            tracks.refresh();
        }
        playerChanged();
        // The music just found takes the remote, unless someone has already gone elsewhere with it.
        if (getCurrentFocus() == null || !touched && front == shelf && list.open() && !list.hasFocus()) focusPage();
    }

    @Override
    public void playerChanged() {
        if (front == now && player.track() == null) goBack();
        fill();
        hero(true);
        chip();
        list.refresh();
        tracks.refresh();
        now.changed();
        shelf.removeCallbacks(tick);
        if (player.isPlaying()) shelf.postDelayed(tick, 1000);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (front == shelf && tab == HOME) hero(false);
            if (player.isPlaying()) shelf.postDelayed(this, 1000);
        }
    };

    private boolean heroShown() {
        return player.track() != null || player.lastTitle() != null && player.lastTrack() != null;
    }

    private void hero(boolean all) {
        MusicLibrary.Track t = player.track();
        if (t != null) heroLine.set(player.position(), player.duration());
        if (!all) return;
        boolean last = t == null;
        if (last) t = player.lastTrack();
        if (t == null) return;
        boolean playing = player.isPlaying();
        heroLabel.setText(last ? "Reprendre" : getString(playing ? R.string.mibox_music_card_playing : R.string.mibox_music_card_paused));
        heroTitle.setText(t.title);
        heroArtist.setText(MusicUi.join(t.artist, t.record()));
        heroCover.show(t);
        heroLine.setVisibility(last ? View.GONE : View.VISIBLE);
        MusicUi.say(heroPlay, playing ? R.drawable.mibox_ic_pause : R.drawable.mibox_ic_play, getString(playing ? R.string.mibox_music_pause : last ? R.string.mibox_music_card_resume : R.string.mibox_music_play));
        heroOpen.setVisibility(last ? View.GONE : View.VISIBLE);
    }

    /** What plays, in the corner of the tabs that do not show it. */
    private void chip() {
        MusicLibrary.Track t = player.track();
        boolean on = t != null && tab != HOME;
        if (!on && chip.hasFocus()) tabs.getChildAt(tab).requestFocus();
        chip.setVisibility(on ? View.VISIBLE : View.GONE);
        chipBars.setPlaying(on && player.isPlaying());
        if (!on) return;
        chipTitle.setText(t.title);
        chip.setContentDescription(getString(R.string.mibox_music_menu_now) + ", " + t.title);
        chipCover.show(t);
    }

    // ---- the remote ----

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean press = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean moves = k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_BACK;
        // A key still held when the page turned was meant for the page before.
        if (moves && e.getDownTime() <= turnedAt) return true;
        if (!press) return super.dispatchKeyEvent(e);
        touched = true;
        switch (k) {
            case KeyEvent.KEYCODE_BACK:
                if (e.getRepeatCount() > 0) return true;
                if (goBack()) return true;
                if (tab != HOME) {
                    choose(HOME);
                    tabs.getChildAt(HOME).requestFocus();
                    return true;
                }
                finish();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_HEADSETHOOK:
                if (e.getRepeatCount() == 0) player.toggle();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                player.resume();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_STOP:
                player.pause();
                return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                if (e.getRepeatCount() == 0) player.next();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                if (e.getRepeatCount() == 0) player.previous();
                return true;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                player.seekBy(STEP_MS);
                return true;
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                player.seekBy(-STEP_MS);
                return true;
            default:
                break;
        }
        if (moves && (front == now ? now.key(e) : front == one ? oneKey(k) : shelfKey(k))) return true;
        return super.dispatchKeyEvent(e);
    }

    private boolean oneKey(int k) {
        View f = getCurrentFocus();
        if (f == null) {
            tracks.into();
            return true;
        }
        if (tracks.hasFocus()) {
            if (k == KeyEvent.KEYCODE_DPAD_LEFT) playAll.requestFocus();
            return k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT || ends(tracks, k);
        }
        if (k == KeyEvent.KEYCODE_DPAD_RIGHT) tracks.into();
        else if (k == KeyEvent.KEYCODE_DPAD_UP) playAll.requestFocus();
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) mixAll.requestFocus();
        else return k == KeyEvent.KEYCODE_DPAD_LEFT;
        return true;
    }

    private static boolean ends(MusicList l, int k) {
        return k == KeyEvent.KEYCODE_DPAD_UP && l.atEnd(View.FOCUS_UP) || k == KeyEvent.KEYCODE_DPAD_DOWN && l.atEnd(View.FOCUS_DOWN);
    }

    private boolean shelfKey(int k) {
        View f = getCurrentFocus();
        if (f == null) {
            focusPage();
            return true;
        }
        View top = tabs.getChildAt(tab);
        if (list.hasFocus()) {
            if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
                View to = list.beside(k == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : View.FOCUS_RIGHT);
                if (to != null) to.requestFocus();
                return true;
            }
            if (!ends(list, k)) return false;
            if (k == KeyEvent.KEYCODE_DPAD_UP) (tab == SEARCH ? field : top).requestFocus();
            return true;
        }
        if (f == field) {
            if (k == KeyEvent.KEYCODE_DPAD_UP) top.requestFocus();
            else if (k == KeyEvent.KEYCODE_DPAD_DOWN) into();
            else return false;
            return true;
        }
        if (f == chip) {
            if (k == KeyEvent.KEYCODE_DPAD_LEFT) top.requestFocus();
            else if (k == KeyEvent.KEYCODE_DPAD_DOWN) down();
            else return k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_RIGHT;
            return true;
        }
        int at = tabs.indexOfChild(f);
        if (at < 0) return false;
        if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            shelf.removeCallbacks(arriveAt);
            if (at != tab) choose(at);
            down();
        } else if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            View to = tabs.getChildAt(at + (k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1));
            if (to != null) to.requestFocus();
            else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && chip.getVisibility() == View.VISIBLE) chip.requestFocus();
        } else {
            return k == KeyEvent.KEYCODE_DPAD_UP;
        }
        return true;
    }

    private void down() {
        if (tab != SEARCH) {
            into();
            return;
        }
        field.requestFocus();
        InputMethodManager im = getSystemService(InputMethodManager.class);
        if (im != null && field.length() == 0) im.showSoftInput(field, 0);
    }

    private void into() {
        if (list.open()) list.into();
    }
}
