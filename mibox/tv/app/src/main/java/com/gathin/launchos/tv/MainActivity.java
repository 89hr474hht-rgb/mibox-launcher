package com.gathin.launchos.tv;

import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.gathin.launchos.design.Focus;
import com.gathin.launchos.design.Motion;

import java.util.List;

/**
 * The main screen: the {@link Rail} along the left edge (Rechercher, Accueil, TV, Films, Séries, Réglages) and one page at a time
 * (HomePage, LivePage with the {@link LivePlayer}, or a BrowsePage for Films and Séries). Main thread only.
 *
 * <p>Focus: every arrow goes through {@link Root}'s router ({@link #route}). Left at the edge of a page enters the
 * rail on the section shown, for a press of its own (neither held down nor one of a quick series); Up and Down move
 * along it and change nothing else: OK or Right shows the section chosen and goes into it. Back steps out one level at
 * a time (full screen, small window, panel, the bar), then leaves the app.
 *
 * <p>Lifecycle: the account is read again in onResume (a changed account reloads every page); the live stream stops
 * in onStop and starts again in onStart. The start-up screen ({@link StartScreen}) shows only when the app is opened
 * from the launcher; a key ends it, and does nothing else.
 */
public final class MainActivity extends RemoteActivity {
    static final String EXTRA_PLAY_CHANNEL = "play_channel";
    /** With it: the programme on now, from its start, when the provider keeps it. */
    static final String EXTRA_FROM_START = "from_start";
    /** How far back the start channel is looked for, past those that may not be shown. */
    private static final int LAST = 20;
    private static final int NAV_SEARCH = 0, NAV_HOME = 1, NAV_LIVE = 2, NAV_MOVIES = 3, NAV_SERIES = 4, NAV_SETTINGS = 5;
    /** The login screen opens by itself once, when there is no account yet. */
    private static boolean loginOffered;

    private Root root;
    private Rail bar;
    /** The rail's items by NAV_*, and in the order they sit on screen (for Up and Down). */
    private View[] navItems, barOrder;
    private View[] sectionItems;
    private View navUpdates;
    private TextView banner, status;
    private LivePage live;
    private BrowsePage moviesPage, seriesPage;
    private HomePage homePage;
    /** Accueil is shown (section then only says which section the bar last had). */
    private boolean home = true;
    private LivePlayer player;
    private FrameLayout liveLayer;

    private Xtream api;
    private int accountVersion = -1;
    private Xtream.Section section = Xtream.Section.LIVE;
    /** The last view focused in the page, to go back to from the bar. */
    private View pageFocus;
    private boolean resumed;
    /** The channel another screen or app asked for, until this one is in front. */
    private String asked;
    private boolean askedFromStart;
    /** The page shown is older than the lists (see listsReplaced). */
    private boolean stale;
    /** The start-up screen, while it shows (opened from the launcher, not when coming back). */
    private StartScreen start;
    /** Where the app opens (Réglages › Général), used once, when it was started from the home screen. */
    private Options.StartPage opening;
    private static String bannerShownFor;
    private final Updater.Listener updates = this::showUpdate;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        // The pages paint the whole screen themselves (see ground): nothing to paint under them.
        getWindow().setBackgroundDrawable(null);
        if (state == null && android.content.Intent.ACTION_MAIN.equals(getIntent().getAction())) {
            start = StartScreen.show(this);
            opening = Options.startPage(this);
        }
        Options.applyGlobals(this);
        root = findViewById(R.id.root);
        bar = findViewById(R.id.rail);
        bar.setShade(findViewById(R.id.rail_shade));
        status = findViewById(R.id.status);
        banner = findViewById(R.id.update_banner);
        liveLayer = findViewById(R.id.live_layer);

        int[] ids = {R.id.nav_search, R.id.nav_home, R.id.nav_live, R.id.nav_movies, R.id.nav_series,
                R.id.nav_settings};
        navItems = new View[ids.length];
        for (int i = 0; i < ids.length; i++) navItems[i] = findViewById(ids[i]);
        barOrder = new View[]{navItems[NAV_SEARCH], navItems[NAV_HOME], navItems[NAV_LIVE], navItems[NAV_MOVIES],
                navItems[NAV_SERIES], navItems[NAV_SETTINGS]};
        sectionItems = new View[]{navItems[NAV_LIVE], navItems[NAV_MOVIES], navItems[NAV_SERIES]};
        // Réglages holds the account, the lists' refresh and the updates.
        navUpdates = navItems[NAV_SETTINGS];
        Xtream.Section[] sections = Xtream.Section.values();
        for (int i = 0; i < sectionItems.length; i++) {
            Xtream.Section s = sections[i];
            sectionItems[i].setOnClickListener(v -> {
                if (s != section || home) showSection(s, false);
                enterPage();
            });
        }
        navItems[NAV_HOME].setOnClickListener(v -> {
            if (!home) showHome(false);
            enterPage();
        });
        navItems[NAV_SEARCH].setOnClickListener(v -> startActivity(new Intent(this, SearchActivity.class)));
        navItems[NAV_SETTINGS].setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));

        player = new LivePlayer(this, liveLayer, new LivePlayer.Host() {
            @Override
            public Rect miniBounds() {
                return section == Xtream.Section.LIVE && !home ? live.miniBounds() : null;
            }

            @Override
            public void modeChanged(LivePlayer.Mode mode) {
                bar.setVisibility(mode == LivePlayer.Mode.FULL ? View.INVISIBLE : View.VISIBLE);
                live.modeChanged(mode);
            }

            @Override
            public void channelChanged(Item channel) {
                live.channelChanged(channel);
            }

            @Override
            public void tune(Item channel) {
                live.play(channel);
            }

            @Override
            public Item numbered(int number) {
                return live.numbered(number);
            }
        });
        live = new LivePage(this, findViewById(R.id.page_live), player);
        moviesPage = new BrowsePage(this, findViewById(R.id.page_movies), Xtream.Section.MOVIES);
        seriesPage = new BrowsePage(this, findViewById(R.id.page_series), Xtream.Section.SERIES);
        homePage = new HomePage(this, findViewById(R.id.page_home));

        root.setRouter(this::route);
        root.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) -> focusMoved(newFocus));

        // Same logic as LaunchOS: a daily check in the background, and one when the app opens (at most hourly).
        UpdateScheduler.schedule(this);
        UpdateScheduler.checkSoon(this);
        handle(getIntent());
    }

    Root root() {
        return root;
    }

    View liveLayer() {
        return liveLayer;
    }

    /** True while the activity is in front and page is the one shown. */
    boolean showing(Object page) {
        return resumed && page == current();
    }

    private Object current() {
        if (home) return homePage;
        return section == Xtream.Section.LIVE ? live : section == Xtream.Section.MOVIES ? moviesPage : seriesPage;
    }

    private View pageRoot(Xtream.Section s) {
        return s == Xtream.Section.LIVE ? live.root : s == Xtream.Section.MOVIES ? moviesPage.root : seriesPage.root;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handle(intent);
    }

    /** True while the focus is in the bar (a page loading then leaves the focus where it is). */
    boolean inBar() {
        View f = getCurrentFocus();
        return f != null && Root.inside(f, bar);
    }

    /** Counts the remote's presses (see {@link KeyGuard#presses}). */
    int presses() {
        return guard.presses();
    }

    /** Another section, and into it (Accueil's shortcuts). */
    void go(Xtream.Section s) {
        showSection(s, true);
    }

    /** Accueil, Films or Séries when it is the page shown, else null (Direct). */
    private HubPage hub() {
        return home ? homePage : section == Xtream.Section.MOVIES ? moviesPage : section == Xtream.Section.SERIES ? seriesPage : null;
    }

    /** A channel chosen on Accueil plays in Chaînes. */
    void playChannel(Item c) {
        if (home || section != Xtream.Section.LIVE) showSection(Xtream.Section.LIVE, false);
        root.post(() -> live.play(c));
    }

    /** Shows the main screen with this channel playing. */
    static Intent play(android.content.Context c, String channelId) {
        return new Intent(c, MainActivity.class).putExtra(EXTRA_PLAY_CHANNEL, channelId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    /** A channel chosen in search, in the guide, on the home screen or from a reminder: played once in front. */
    private void handle(Intent intent) {
        String id = intent == null ? null : intent.getStringExtra(EXTRA_PLAY_CHANNEL);
        if (id == null) return;
        intent.removeExtra(EXTRA_PLAY_CHANNEL);
        asked = id;
        askedFromStart = intent.getBooleanExtra(EXTRA_FROM_START, false);
        opening = null;
        home = false;
        section = Xtream.Section.LIVE;
    }

    /** Another app can ask too: only a channel the lists show is played, once they are there. */
    private void playAsked() {
        String id = asked;
        asked = null;
        if (id == null) return;
        whenListed(() -> {
            Item c = Access.of(this).find(Xtream.Section.LIVE, id);
            if (c == null) {
                Notice.show(this, getString(R.string.open_none), false);
                return;
            }
            if (askedFromStart) player.fromStartNext(c);
            askedFromStart = false;
            playChannel(c);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        player.resume();
    }

    @Override
    protected void onStop() {
        super.onStop();
        player.pause();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        Updater.get().removeListener(updates);
        Library.onReplaced(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        Updater.get().addListener(updates);
        showUpdate();
        int version = AccountStore.version();
        Library.forAccount(version);
        Epg.forAccount(version);
        Details.forAccount(version);
        boolean first = accountVersion == -1;
        if (version != accountVersion) {
            accountVersion = version;
            Account a = AccountStore.load(this);
            api = a == null ? null : new Xtream(a);
            player.setApi(api);
        }
        if (api == null) {
            for (Xtream.Section s : Xtream.Section.values()) pageRoot(s).setVisibility(View.GONE);
            homePage.root.setVisibility(View.GONE);
            status.setText(R.string.no_account);
            status.setVisibility(View.VISIBLE);
            markSection();
            root.setBackgroundColor(getColor(R.color.page));
            navItems[NAV_SETTINGS].requestFocus();
            // No account yet: the login screen opens by itself, once.
            if (!loginOffered) {
                loginOffered = true;
                startActivity(new Intent(this, AccountActivity.class));
            }
            return;
        }
        status.setVisibility(View.GONE);
        Options.StartPage open = opening;
        opening = null;
        if (open == Options.StartPage.LIVE || open == Options.StartPage.LAST_CHANNEL
                || open == Options.StartPage.FAVOURITES) {
            home = false;
            section = Xtream.Section.LIVE;
        }
        if (home) showHome(first);
        else showSection(section, first);
        stale = false;
        Library.onReplaced(this::listsReplaced);
        playAsked();
        // Favoris: a favourite channel at random, and Up and Down through the favourites. None yet: TV, as it is.
        if (open == Options.StartPage.FAVOURITES) root.post(() -> {
            if (!live.playRandomFavourite()) whenListed(live::playRandomFavourite);
        });
        if (open == Options.StartPage.LAST_CHANNEL) {
            // The channel watched last plays at once, from History, even before the list is read again.
            root.post(() -> {
                if (playLast()) whenListed(live::widen);   // then Up and Down zap through the list, from that channel
                else whenListed(this::playLast);
            });
        }
    }

    /**
     * The lists shown since the start were those kept on the box, and the provider's own have arrived with changes:
     * the page is drawn again at once when the remote is not in its rows, else the next time it leaves them.
     */
    private void listsReplaced() {
        stale = true;
        refreshStale();
    }

    private void refreshStale() {
        if (!stale || !resumed || api == null || player.isFull()) return;
        View f = getCurrentFocus();
        if (f != null && !Root.inside(f, bar) && !(hub() != null && hub().atTop(f))) return;
        stale = false;
        if (hub() != null) hub().show(api);
        else live.show(api);
    }

    /** The last channel watched that may be shown, full screen; false when there is none, or none known yet. */
    private boolean playLast() {
        History h = History.get(this);
        List<Item> last = h == null ? new java.util.ArrayList<>() : Access.of(this).remembered(h.recentChannels(LAST));
        if (last.isEmpty()) return false;
        live.play(last.get(0));
        return true;
    }

    /** Once the channels' list is there, if TV is still what is shown. */
    private void whenListed(Runnable then) {
        Library.of(Xtream.Section.LIVE).load(api, () -> {
            if (resumed && !home && section == Xtream.Section.LIVE) then.run();
        });
    }

    // ---- sections ----

    /** Accueil: the dashboard. The live player stops, as for Films and Séries. */
    private void showHome(boolean focusPage) {
        if (player.mode() != LivePlayer.Mode.HIDDEN) player.stop();
        home = true;
        markSection();
        for (Xtream.Section x : Xtream.Section.values()) pageRoot(x).setVisibility(View.GONE);
        arrive(homePage.root);
        homePage.show(api);
        pageFocus = null;
        if (focusPage) root.post(this::enterAnew);
    }

    private void showSection(Xtream.Section s, boolean focusPage) {
        if (s != Xtream.Section.LIVE && player.mode() != LivePlayer.Mode.HIDDEN) player.stop();
        section = s;
        home = false;
        homePage.root.setVisibility(View.GONE);
        markSection();
        for (Xtream.Section x : Xtream.Section.values()) if (x != s) pageRoot(x).setVisibility(View.GONE);
        arrive(pageRoot(s));
        if (s == Xtream.Section.LIVE) {
            live.show(api);
        } else {
            (s == Xtream.Section.MOVIES ? moviesPage : seriesPage).show(api);
        }
        pageFocus = null;
        if (focusPage) root.post(this::enterAnew);
    }

    /**
     * A page coming in: what is on it rises a little. The page itself is there at once: faded in whole, the screen
     * was drawn into a layer of its own at every step.
     */
    private void arrive(View page) {
        // Accueil, Films and Séries are opaque; Direct stands on the root's own colour.
        if (hub() != null) root.setBackground(null);
        else root.setBackgroundColor(getColor(R.color.page));
        if (page.getVisibility() == View.VISIBLE) return;
        page.setVisibility(View.VISIBLE);
        if (hub() != null) {
            hub().arrive();
            return;
        }
        page.setTranslationY(Motion.on() ? Ui.dp(this, 16) : 0);
        page.animate().translationY(0f).setDuration(Motion.on() ? 260 : 0).setInterpolator(Motion.ENTER).start();
    }

    /** Accueil is the page shown. */
    boolean showingHome() {
        return home;
    }

    private void markSection() {
        for (int i = 0; i < sectionItems.length; i++) sectionItems[i].setActivated(!home && i == section.ordinal());
        navItems[NAV_HOME].setActivated(home);
    }

    /** The bar item of the page shown. */
    private View shownItem() {
        return home ? navItems[NAV_HOME] : sectionItems[section.ordinal()];
    }

    private View shownRoot() {
        return home ? homePage.root : pageRoot(section);
    }

    /** Puts the focus in the page: where it was, else the page's own start. */
    private void enterPage() {
        View v = pageTarget();
        if (v != null) v.requestFocus();
    }

    /** Into a page just shown, at its own start: Android may have put the focus on its first view meanwhile. */
    private void enterAnew() {
        pageFocus = null;
        enterPage();
    }

    private View pageTarget() {
        if (pageFocus != null && pageFocus.isAttachedToWindow() && pageFocus.isShown()
                && (Root.inside(pageFocus, shownRoot()) || (!home && pageFocus == liveLayer))) {
            return pageFocus;
        }
        if (hub() != null) return hub().defaultFocus();
        View v = live.defaultFocus();
        if (v == null) live.focusGroups();
        return v;
    }

    // ---- the remote ----

    private View route(View focused, int direction, View proposed) {
        if (player.isFull()) return focused;
        if (focused == null) return proposed;
        if (Root.inside(focused, bar)) {
            if (direction == View.FOCUS_RIGHT) {
                if (api == null) return focused;
                // Beside a section: into that one. Beside Rechercher or Réglages: back where it was.
                if (focused == navItems[NAV_HOME] && !home) showHome(false);
                for (int i = 0; i < sectionItems.length; i++) {
                    Xtream.Section s = Xtream.Section.values()[i];
                    if (focused == sectionItems[i] && (home || s != section)) showSection(s, false);
                }
                View v = pageTarget();
                return v != null ? v : focused;
            }
            if (direction == View.FOCUS_UP || direction == View.FOCUS_DOWN) {
                return barStep(focused, direction == View.FOCUS_DOWN ? 1 : -1);
            }
            return focused;
        }
        View r = hub() != null ? hub().route(focused, direction, proposed) : live.route(focused, direction, proposed);
        // A page hands Left at its edge (null) to the rail, on the section shown; other edges stay where they are.
        if (r == null || Root.inside(r, bar)) {
            return direction == View.FOCUS_LEFT && guard.deliberate() ? shownItem() : focused;
        }
        return r;
    }

    /**
     * Up and Down in the rail go to the next item, in screen order. Android's own search could jump into the page from
     * an item far from its neighbour; this keeps the remote on the rail.
     */
    private View barStep(View focused, int step) {
        int at = -1;
        for (int i = 0; i < barOrder.length; i++) if (Root.inside(focused, barOrder[i])) at = i;
        if (at < 0) return focused;
        for (int i = at + step; i >= 0 && i < barOrder.length; i += step) {
            if (barOrder[i].getVisibility() == View.VISIBLE && barOrder[i].isFocusable()) return barOrder[i];
        }
        return focused;
    }

    private void focusMoved(View now) {
        if (now == null) return;
        boolean inBar = Root.inside(now, bar);
        if (!inBar) {
            // Android puts the first focus on an empty list, for want of anything else: not a place to go back to.
            pageFocus = now instanceof androidx.recyclerview.widget.RecyclerView ? null : now;
            if (hub() != null) hub().focusChanged(now);
        }
        bar.open(inBar);
        if (stale) root.post(this::refreshStale);
    }

    /** The first focus is given before the window is shown, when no focus change is reported: catch up here. */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) focusMoved(getCurrentFocus());
    }

    @Override
    boolean remote(KeyEvent event) {
        if (start != null && start.showing()) {
            // Any key ends the start-up screen. One pressed to skip it is not meant for a page nobody has seen yet.
            start.leave();
            if (KeyGuard.moves(event.getKeyCode())) {
                guard.forget(event.getKeyCode());
                return true;
            }
        }
        if (player.key(event)) return true;
        return super.remote(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode != KeyEvent.KEYCODE_BACK) return super.onKeyDown(keyCode, event);
        View f = getCurrentFocus();
        if (f != null && !Root.inside(f, bar)) {
            if (section == Xtream.Section.LIVE && !home && live.back(f)) return true;
            if (hub() != null) {
                // Back in the modules goes to the top of the page first.
                View first = hub().defaultFocus();
                if (first != null && f != first) {
                    first.requestFocus();
                    return true;
                }
            }
            shownItem().requestFocus();
            return true;
        }
        if (player.mode() == LivePlayer.Mode.MINI) {
            player.stop();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ---- updates ----

    /** Réglages in the bar says when a newer version is waiting; the banner says it once per version and session. */
    private void showUpdate() {
        UpdateState state = new UpdateState(this);
        Release r = state.available();
        boolean newer = r != null && r.version.isNewerThan(UpdateState.installed(this));
        navUpdates.setContentDescription(getString(newer ? R.string.nav_settings_update : R.string.nav_settings));
        navUpdates.findViewById(R.id.nav_dot).setVisibility(newer ? View.VISIBLE : View.GONE);
        if (newer && state.shouldPrompt(this) && !String.valueOf(r.version).equals(bannerShownFor)) {
            bannerShownFor = String.valueOf(r.version);
            banner.setText(getString(R.string.upd_banner, bannerShownFor));
            banner.setAlpha(0f);
            banner.setTranslationY(Ui.dp(this, 30));
            banner.setVisibility(View.VISIBLE);
            banner.animate().alpha(1f).translationY(0).setDuration(320).start();
            banner.postDelayed(() -> banner.animate().alpha(0f).setDuration(400)
                    .withEndAction(() -> banner.setVisibility(View.GONE)).start(), 9000);
        }
    }
}
