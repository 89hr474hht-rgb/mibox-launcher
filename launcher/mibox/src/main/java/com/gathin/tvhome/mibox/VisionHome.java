package com.gathin.tvhome.mibox;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * LaunchOS Vision's home screen, laid over the classic one: the time, a glass capsule with the box's state, what can
 * be picked up again, and one row of apps under five tabs. The classic home stays underneath, hidden and unchanged,
 * with its own order of apps; Settings → Apparence goes back to it at any time.
 */
@SuppressLint("ViewConstructor")
final class VisionHome extends FrameLayout {
    static final String[] TABS = {"favoris", "recentes", "video", "musique", "toutes"};
    private static final String[] TAB_NAMES = {"Favoris", "Récentes", "Vidéo", "Musique", "Toutes"};
    static final String FAVORITES = "favorites_v", RECENTS = "recents_v";
    /** Away longer than this, home comes back on its first tab. */
    private static final long FORGET_MS = 60_000, FREE_SCENE_MS = 8_000, AGAIN_MS = 250;

    private static final class Pic {
        Bitmap banner, icon;
        int tone;
    }

    /** Pictures survive the screen being rebuilt; an app updated since is read again. */
    private static final Map<String, Pic> PICS = new HashMap<>();
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> new Thread(() -> {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT + 4);   // the screen goes first
        r.run();
    }, "apps"));

    private final Activity home;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SharedPreferences prefs;
    private final ClockView clock;
    private final TextView date;
    private final LinearLayout capsule, widgets, cards;
    private final Tabs tabs;
    private final Strip scroll;
    private final TextView empty;
    private final View[] sections;
    private final View when;
    private final View[] last = new View[4];
    private final float scale;
    private SceneView scene;
    private boolean resumed, loaded;
    private long pausedAt;
    private String tab;
    private List<HomeApps.App> all = new ArrayList<>();
    private String moving;
    private int tone;
    private ControlCenter center;
    private final String builtFor;
    /** The grid: a card and the space after it. What can be picked up again takes two cards, so every edge lines up. */
    private static final int CARD = 192, HIGH = 108, GAP = 20, ROUND = 18;

    private final BroadcastReceiver ticks = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (later(() -> {
                time();
                capsule();
            })) return;
            if (Intent.ACTION_TIME_TICK.equals(i.getAction()) || Intent.ACTION_TIME_CHANGED.equals(i.getAction())
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) time();
            capsule();
        }
    };
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (!later(VisionHome.this::load)) load();
        }
    };
    private final AudioDeviceCallback audio = new AudioDeviceCallback() {
        @Override
        public void onAudioDevicesAdded(AudioDeviceInfo[] d) {
            if (!later(VisionHome.this::capsule)) capsule();
        }

        @Override
        public void onAudioDevicesRemoved(AudioDeviceInfo[] d) {
            if (!later(VisionHome.this::capsule)) capsule();
        }
    };

    /** Puts the Vision home over the classic one; null when the launcher's layout has no root to lay it on. */
    static VisionHome attach(Activity home) {
        View root = UpstreamViews.find(home, "root");
        if (!(root instanceof FrameLayout)) return null;
        VisionHome v = new VisionHome(home);
        ((FrameLayout) root).addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        v.hideClassic();
        return v;
    }

    /** What was built from the settings: when it changes, the screen is built again. */
    static String signature(Context c) {
        StringBuilder s = new StringBuilder();
        for (Option o : new Option[]{Vision.HOME, Vision.ACCENT, Vision.TEXT, Vision.CLOCK, Vision.FACE, Vision.RESUME, Vision.CAP_NET, Vision.CAP_AUDIO, Vision.FOCUS, Vision.PROFILE}) {
            s.append(Vision.get(c, o)).append('|');
        }
        return s.toString();
    }

    boolean stale() {
        return !builtFor.equals(signature(home));
    }

    private void hideClassic() {
        ViewGroup root = (ViewGroup) getParent();
        for (int i = 0; root != null && i < root.getChildCount(); i++) {
            View v = root.getChildAt(i);
            if (v == this) continue;
            v.setVisibility(GONE);
            if (v instanceof ViewGroup) ((ViewGroup) v).setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        }
    }

    private VisionHome(Activity home) {
        super(home);
        this.home = home;
        prefs = Vision.prefs(home);
        builtFor = signature(home);
        scale = 1f + Vision.number(home, Vision.FOCUS) / 100f;
        tab = Vision.get(home, Vision.TAB);
        setBackgroundColor(Vision.BLACK);
        setClipChildren(false);

        if (!Light.ON) {   // there it is part of the picture
            View veil = new View(home);
            veil.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, Still.VEIL));
            addView(veil, match());
        }

        float k = Vision.textScale(home);
        int side = Vision.px(home, 48), top = Vision.px(home, 32);
        String look = Vision.get(home, Vision.CLOCK);
        LinearLayout when = column();
        this.when = when;
        boolean big = "grande".equals(look);
        date = Vision.text(home, "", (big ? Vision.BODY : Vision.SMALL) * k, Vision.IVORY, false);
        if (UiFonts.medium(home) != null) date.setTypeface(UiFonts.medium(home));
        date.setAlpha(0.8f);
        date.setShadowLayer(10 * Vision.dp(home), 0, 0, 0x73000000);
        clock = new ClockView(home, (big ? 92 : 40) * k, Vision.IVORY);
        clock.shadow();
        when.addView(date);
        LinearLayout.LayoutParams ck = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ck.topMargin = Vision.px(home, big ? 14 : 10);
        when.addView(clock, ck);
        when.setVisibility("aucune".equals(look) ? GONE : VISIBLE);
        LayoutParams wp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        wp.setMargins(side, top, 0, 0);
        addView(when, wp);

        capsule = line();
        LayoutParams cp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        cp.setMargins(0, top, side, 0);
        addView(capsule, cp);

        LinearLayout below = column();
        LayoutParams bp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        bp.bottomMargin = Vision.px(home, 14);
        addView(below, bp);

        widgets = line();
        widgets.setPadding(side, Vision.px(home, 8), side, Vision.px(home, 18));
        below.addView(widgets);

        tabs = new Tabs(home);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.setMarginStart(side);   // the pill, the cards, the date and the time all start on one line
        below.addView(tabs, tp);
        for (int i = 0; i < TABS.length; i++) {
            String t = TABS[i];
            TextView v = tabs.add(TAB_NAMES[i], t, Vision.BODY * k);
            v.setOnFocusChangeListener((x, f) -> {
                if (f && !emptying && !t.equals(tab)) pick(t);
            });
            v.setOnClickListener(x -> into(3));
        }

        cards = line();
        cards.setGravity(Gravity.TOP);
        cards.setPadding(side, Vision.px(home, 24), side, 0);
        scroll = new Strip(home, cards, side, Vision.px(home, 24), Vision.px(home, CARD), Vision.px(home, HIGH), Vision.px(home, GAP), ROUND, scale, this::toneAt);
        below.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Vision.px(home, 174)));
        empty = Vision.text(home, "", Vision.BODY * k, Vision.IVORY_2, false);
        empty.setPadding(0, Vision.px(home, 40), 0, 0);

        sections = new View[]{capsule, widgets, tabs, cards};
        for (View v : new View[]{when, capsule, widgets, tabs}) v.forceHasOverlappingRendering(false);
        time();
        capsule();
        marks();
    }

    private LayoutParams match() {
        return new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private LinearLayout line() {
        LinearLayout l = new LinearLayout(home);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setClipChildren(false);
        l.setClipToPadding(false);
        return l;
    }

    private LinearLayout column() {
        LinearLayout l = line();
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.START);
        return l;
    }

    // ---- life ----

    void resume() {
        resumed = true;
        held = BootSplash.isShowing(home);
        hideClassic();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(android.net.ConnectivityManager.CONNECTIVITY_ACTION);
        listen(ticks, f);
        IntentFilter p = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        p.addAction(Intent.ACTION_PACKAGE_REMOVED);
        p.addAction(Intent.ACTION_PACKAGE_CHANGED);
        p.addDataScheme("package");
        listen(packages, p);
        AudioManager am = home.getSystemService(AudioManager.class);
        if (am != null) am.registerAudioDeviceCallback(audio, main);
        // Android pauses and resumes the home at once when its key is pressed while it is already in front.
        long gone = SystemClock.elapsedRealtime() - pausedAt;
        if (pausedAt > 0 && (gone > FORGET_MS || gone < AGAIN_MS)) {
            last[3] = null;
            pick(Vision.get(home, Vision.TAB));
            into(3);
        }
        time();
        capsule();
        load();
        widgets();
        MusicPlayer m = MusicPlayer.peek();
        if (m != null) {
            song = song(m);
            m.addListener(music);
        }
        wallpaper();
        String told = SafetyNet.message(home);
        if (told != null) Toast.makeText(home, told, Toast.LENGTH_LONG).show();
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag") // system broadcasts only; the flag does not exist before Android 13
    private void listen(BroadcastReceiver r, IntentFilter f) {
        home.registerReceiver(r, f);
    }

    void pause() {
        if (!resumed) return;
        resumed = false;
        pausedAt = SystemClock.elapsedRealtime();
        home.unregisterReceiver(ticks);
        home.unregisterReceiver(packages);
        if (MusicPlayer.peek() != null) MusicPlayer.peek().removeListener(music);
        AudioManager am = home.getSystemService(AudioManager.class);
        if (am != null) am.unregisterAudioDeviceCallback(audio);
        if (center != null) center.dismiss();
        endMove();
        if (scene != null) {
            scene.pause();
            SafetyNet.sceneDrawn(home);
            main.postDelayed(freeScene, FREE_SCENE_MS);   // an app is in front: give its memory back
        }
    }

    void destroy() {
        pause();
        main.removeCallbacksAndMessages(null);
        freeScene.run();
    }

    // ---- behind the start-up screen ----

    /** While the start-up screen plays: everything is loaded and drawn once behind it, and then nothing moves. */
    private boolean held;
    private boolean picturesIn, sceneIn, widgetsIn;
    /** What came up while the opening played: done once the home is in place. */
    private final List<Runnable> waiting = new ArrayList<>();

    /** True when it has to wait: a change behind the opening would hold up its pictures. */
    private boolean later(Runnable change) {
        if (!held || !BootSplash.playing(home)) return false;
        waiting.add(change);
        return true;
    }

    /** The opening waits for the apps' pictures, Reprendre and the wallpaper's first one, then for the frame that draws them. */
    private void ready() {
        if (held && picturesIn && sceneIn && widgetsIn) main.postDelayed(() -> BootSplash.homeReady(home), 80);
    }

    /** The start-up screen is fading; right after it the top comes down, the rest rises, and the apps follow one after the other. */
    void enter() {
        if (!held) return;
        held = false;
        if (!Vision.moves(home)) {
            settled();
            return;
        }
        float dp = Vision.dp(home);
        long gone = BootSplash.LEAVE_MS;
        come(when, -14 * dp, gone + 40);
        come(capsule, -14 * dp, gone + 90);
        come(widgets, 20 * dp, gone + 90);
        come(tabs, 20 * dp, gone + 120);
        for (int i = 0; i < Math.min(8, cards.getChildCount()); i++) come(cards.getChildAt(i), 40 * dp, gone + 150 + 55L * i);
        // The wallpaper starts to move once the apps are in place.
        main.postDelayed(this::settled, gone + 1150);
    }

    private void settled() {
        if (!resumed) {
            waiting.clear();   // all read again when the home comes back
            return;
        }
        for (Runnable r : waiting) r.run();
        waiting.clear();
        if (scene != null) scene.resume();
    }

    private static void come(View v, float from, long after) {
        // Faded straight onto the screen: drawn apart first, as Android does otherwise, a dozen of them at once are too
        // much for the graphics chip while the box is still starting everything else.
        v.forceHasOverlappingRendering(false);
        v.setAlpha(0f);
        v.setTranslationY(from);
        v.animate().alpha(1f).translationY(0f).setStartDelay(after).setDuration(560)
                .setInterpolator(com.gathin.launchos.design.Motion.ENTER).start();
    }

    // ---- wallpaper ----

    private final Runnable freeScene = () -> {
        SceneView s = scene;
        scene = null;
        if (s != null) removeView(s);
    };

    private final Runnable recolor = this::wallpaper;

    private void wallpaper() {
        main.removeCallbacks(freeScene);
        if (Light.ON) {
            WORK.execute(() -> {
                Drawable d = Still.of(home, true);
                main.post(() -> {
                    if (d == null) setBackgroundColor(Vision.BLACK);
                    else setBackground(d);
                    sceneIn = true;
                    ready();
                });
            });
            return;
        }
        SceneView.Look look = Vision.look(home, tone);
        if (look == null) {
            freeScene.run();
            sceneIn = true;
            ready();
            return;
        }
        if (scene == null) {
            SafetyNet.sceneStarting(home);
            SceneView s = Vision.sceneView(home);
            scene = s;
            s.setAlpha(0f);
            s.setListener(new SceneView.Listener() {
                @Override
                public void ready() {
                    if (held) s.setAlpha(1f);
                    else s.animate().alpha(1f).setDuration(Vision.moves(home) ? 700 : 0).start();
                    sceneIn = true;
                    VisionHome.this.ready();
                    main.postDelayed(() -> SafetyNet.sceneDrawn(home), 1500);
                }

                @Override
                public void failed() {
                    SafetyNet.sceneDrawn(home);
                    if (scene == s) freeScene.run();
                    sceneIn = true;
                    VisionHome.this.ready();
                }
            });
            addView(s, 0, match());
        }
        scene.show(look);
        if (!held) scene.resume();
    }

    // ---- top ----

    private void time() {
        Date now = new Date();
        clock.set(new SimpleDateFormat("HH:mm", Locale.FRANCE).format(now));
        String d = new SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(now);
        date.setText(d.substring(0, 1).toUpperCase(Locale.FRANCE) + d.substring(1));
    }

    private void capsule() {
        int had = capsule.indexOfChild(capsule.getFocusedChild());
        List<View> v = new ArrayList<>();
        if (Vision.on(home, Vision.CAP_NET)) {
            NetworkStatus n = NetworkStatus.read(home);
            int icon = n.ethernet ? R.drawable.mibox_sym_lan : n.online ? R.drawable.mibox_sym_wifi : R.drawable.mibox_sym_wifi_off;
            v.add(button(icon, n.online ? null : "Hors ligne", "Réseau", x -> startActivitySafe(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)), false));
        }
        if (Vision.on(home, Vision.CAP_AUDIO)) {
            AudioOut a = AudioOut.read(home);
            v.add(button(a.icon(), a.bluetooth ? a.name : null, "Sortie audio : " + a.name, x -> center(), false));
        }
        if (SleepTimer.active(home)) {
            v.add(button(R.drawable.mibox_ic_timer, SleepTimer.duration(SleepTimer.remaining(home)), "Minuterie", x -> center(), false));
        }
        v.add(button(R.drawable.mibox_ic_tune, null, "Centre de contrôle", x -> center(), !Vision.cinema(home) && NowPlaying.waiting() > 0));
        v.add(button(R.drawable.mibox_ic_gear, null, "Réglages", x -> startActivitySafe(new Intent(home, VisionSettingsActivity.class)), false));
        empty(capsule);
        for (View x : v) capsule.addView(x);
        last[0] = null;
        if (had >= 0) capsule.getChildAt(Math.min(had, capsule.getChildCount() - 1)).requestFocus();
    }

    private View button(int icon, String text, String said, OnClickListener click, boolean dot) {
        LinearLayout b = line();
        int pad = Vision.px(home, 11);
        b.setPadding(pad, 0, pad, 0);
        b.setMinimumHeight(Vision.px(home, 42));
        b.setMinimumWidth(Vision.px(home, 42));
        b.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams apart = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        apart.setMarginStart(Vision.px(home, 10));
        b.setLayoutParams(apart);
        b.setFocusable(true);
        b.setClickable(true);
        b.setContentDescription(said);
        b.setBackground(round(home, 21));
        ImageView i = Vision.icon(home);
        i.setImageResource(icon);
        i.setImageTintList(ink());
        b.addView(i, new LinearLayout.LayoutParams(Vision.px(home, 20), Vision.px(home, 20)));
        if (text != null) {
            TextView t = Vision.text(home, text, Vision.SMALL, Vision.IVORY, false);
            t.setTextColor(ink());
            t.setDuplicateParentStateEnabled(true);
            t.setMaxWidth(Vision.px(home, 150));
            t.setPadding(Vision.px(home, 8), 0, 0, 0);
            b.addView(t);
        }
        if (dot) {
            View d = new View(home);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(Vision.WARM);
            d.setBackground(g);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Vision.px(home, 6), Vision.px(home, 6));
            dp.setMarginStart(Vision.px(home, 6));
            b.addView(d, dp);
        }
        b.setOnClickListener(click);
        b.setOnFocusChangeListener((v, f) -> Vision.lift(v, f, 1.06f));
        return b;
    }

    /** A button standing on the wallpaper: dark, ivory once the remote is on it. */
    private static android.graphics.drawable.StateListDrawable round(Context c, float radius) {
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        GradientDrawable on = new GradientDrawable();
        on.setColor(Vision.IVORY);
        on.setCornerRadius(radius * Vision.dp(c));
        s.setExitFadeDuration(120);
        s.addState(new int[]{android.R.attr.state_focused}, on);
        s.addState(new int[0], Edge.glass(c, radius, 0x8C101216));
        return s;
    }

    private static ColorStateList ink() {
        return new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{0xFF101216, Vision.IVORY});
    }

    private void center() {
        center = new ControlCenter(home, () -> {
            capsule();
            widgets();
            wallpaper();
        }, () -> {
            pick("toutes");
            into(3);
        });
        center.show();
    }

    // ---- what can be picked up again ----

    /** What the music's card shows, so that it is made again when that changes and at no other word from the player. */
    private String song = "";
    private final MusicPlayer.Listener music = this::songChanged;

    private void songChanged() {
        String now = song(MusicPlayer.peek());
        if (!resumed || now.equals(song)) return;
        song = now;
        widgets();
    }

    private String song(MusicPlayer m) {
        MusicLibrary.Track t = m.track();
        if (t == null) return "";
        boolean seen = MusicCovers.get(home).peek(t) != null;
        if (!seen && !MusicCovers.get(home).hasNone(t)) {
            MusicCovers.get(home).load(t, b -> {
                if (b != null) songChanged();
            });
        }
        return t.uri + "|" + m.isPlaying() + "|" + seen;
    }

    private void widgets() {
        boolean tv = Vision.on(home, Vision.RESUME);
        WORK.execute(() -> {
            TvLink.Item i = tv ? TvLink.resume(home) : null;
            main.post(() -> {
                if (resumed && !later(() -> {
                    widgets(i);
                    come(widgets, 0, 0);
                })) widgets(i);
                widgetsIn = true;
                ready();
            });
        });
    }

    private void widgets(TvLink.Item i) {
        boolean had = widgets.hasFocus();
        empty(widgets);
        last[1] = null;
        if (i != null) {
            widgets.addView(widget(i.art, R.drawable.mibox_ic_play, i.title,
                    i.duration > 0 ? TvLink.left(i.position, i.duration) : i.subtitle, i.duration > 0 ? (float) i.position / i.duration : 0,
                    v -> TvLink.open(home, "resume", i.id)));
        }
        NowPlaying.Track t = NowPlaying.read(home);
        if (t != null) {
            View w = widget(t.art, t.playing ? R.drawable.mibox_ic_pause : R.drawable.mibox_ic_play, t.title, t.artist, 0, v -> {
                t.toggle(home);
                if (!t.own) main.postDelayed(this::widgets, 400);   // our own player says so itself
            });
            if (t.own) w.setOnLongClickListener(v -> startActivitySafe(new Intent(home, MusicActivity.class).putExtra(MusicActivity.NOW, true)));
            widgets.addView(w);
        }
        widgets.setVisibility(widgets.getChildCount() == 0 ? GONE : VISIBLE);
        if (had && !into(1)) into(3);
    }

    private View widget(Bitmap art, int icon, String title, String line, float progress, OnClickListener click) {
        LinearLayout w = line();
        w.setBackground(Edge.glass(home, ROUND, 0xCC101216));
        w.setForeground(Edge.onFocus(home, ROUND));
        w.setFocusable(true);
        w.setClickable(true);
        w.setOnClickListener(click);
        w.setOnFocusChangeListener((v, f) -> Vision.lift(v, f, 1.04f));
        int pad = Vision.px(home, 10);
        w.setPadding(pad, pad, pad, pad);
        ImageView p = new ImageView(home);
        if (art != null) {
            p.setImageBitmap(art);
            p.setScaleType(ImageView.ScaleType.CENTER_CROP);
            round(p, 10);
        } else {
            p.setImageResource(icon);
            p.setImageTintList(ColorStateList.valueOf(Vision.IVORY));
            p.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        }
        w.addView(p, new LinearLayout.LayoutParams(Vision.px(home, art != null ? 100 : 36), Vision.px(home, 56)));
        LinearLayout c = column();
        c.setPadding(Vision.px(home, 14), 0, Vision.px(home, 6), 0);
        c.addView(Vision.text(home, title, Vision.BODY, Vision.IVORY, true));
        TextView l = Vision.text(home, line == null ? "" : line, Vision.LABEL, Vision.IVORY_2, false);
        l.setPadding(0, Vision.px(home, 4), 0, Vision.px(home, 6));
        c.addView(l);
        if (progress > 0) c.addView(new Gauge(home, progress), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Vision.px(home, 4)));
        w.addView(c, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Vision.px(home, 2 * CARD + GAP), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Vision.px(home, GAP));
        w.setLayoutParams(lp);
        return w;
    }

    private void round(View v, float dp) {
        float r = dp * Vision.dp(home);
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View x, android.graphics.Outline o) {
                o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), r);
            }
        });
        v.setClipToOutline(true);
    }

    /** A thin line filled to a share of its length. */
    private static final class Gauge extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final float share;

        Gauge(Context c, float share) {
            super(c);
            this.share = Math.max(0.02f, Math.min(1f, share));
        }

        @Override
        protected void onDraw(Canvas c) {
            float h = getHeight(), r = h / 2;
            p.setColor(0x3DF6F4EF);
            c.drawRoundRect(0, 0, getWidth(), h, r, r, p);
            p.setColor(Vision.accent(getContext()));
            c.drawRoundRect(0, 0, getWidth() * share, h, r, r, p);
        }
    }

    // ---- apps ----

    private void load() {
        WORK.execute(() -> {
            List<HomeApps.App> found = installed(home);
            List<String> classic = classicOrder(home);
            main.post(() -> {
                if (!prefs.contains(FAVORITES) && !found.isEmpty()) {
                    prefs.edit().putString(FAVORITES, HomeApps.join(HomeApps.firstFavorites(classic, found))).apply();
                }
                boolean same = loaded && ids(found).equals(ids(all));
                all = found;
                loaded = true;
                if (!same) forget(found);
                if (!same || "recentes".equals(tab) || !prefs.getString(FAVORITES, "").equals(filledWith)) fill();
                greet();
                // The pictures asked for just above are read in turn: this comes after the last one.
                if (held) WORK.execute(() -> main.post(() -> {
                    picturesIn = true;
                    ready();
                }));
            });
        });
    }

    /** Drops the pictures of apps that are gone, and those from before an update. */
    private static void forget(List<HomeApps.App> found) {
        java.util.Set<String> keep = new java.util.HashSet<>();
        for (HomeApps.App a : found) keep.add(a.picture);
        PICS.keySet().retainAll(keep);
    }

    private static List<String> ids(List<HomeApps.App> l) {
        List<String> out = new ArrayList<>();
        for (HomeApps.App a : l) out.add(a.picture + a.name);
        return out;
    }

    private static List<String> classicOrder(Context c) {
        try {
            File f = new File(c.getFilesDir(), "order.txt");
            return f.exists() ? HomeApps.classicOrder(Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) : Collections.emptyList();
        } catch (java.io.IOException e) {
            return Collections.emptyList();
        }
    }

    /** Every app with a TV screen, the phone apps the owner installed, and LaunchOS's own music player. */
    static List<HomeApps.App> installed(Context c) {
        PackageManager pm = c.getPackageManager();
        String[] h = UpstreamViews.array(c, "hidden_apps");
        Set<String> hidden = new HashSet<>(h == null ? Collections.emptyList() : Arrays.asList(h));
        Map<String, HomeApps.App> out = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            boolean tv = Intent.CATEGORY_LEANBACK_LAUNCHER.equals(category);
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                ActivityInfo a = r.activityInfo;
                ComponentName cn = new ComponentName(a.packageName, a.name);
                if (a.packageName.equals(c.getPackageName()) || hidden.contains(a.packageName) || hidden.contains(cn.flattenToShortString())) continue;
                boolean system = (a.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                if (!tv && (system || seen.contains(a.packageName))) continue;
                String id = cn.flattenToShortString();
                out.put(id, new HomeApps.App(id, a.packageName, String.valueOf(r.loadLabel(pm)), a.applicationInfo.category, a.applicationInfo.sourceDir));
                if (tv) seen.add(a.packageName);
            }
        }
        ComponentName music = new ComponentName(c, MusicActivity.class);
        out.put(music.flattenToShortString(), new HomeApps.App(music.flattenToShortString(), c.getPackageName(), "Musique", ApplicationInfo.CATEGORY_AUDIO));
        List<HomeApps.App> list = new ArrayList<>(out.values());
        java.text.Collator k = java.text.Collator.getInstance(Locale.FRANCE);
        list.sort((x, y) -> {
            int n = k.compare(x.name, y.name);
            return n != 0 ? n : x.id.compareTo(y.id);
        });
        return list;
    }

    private void marks() {
        last[2] = tabs.getChildAt(Math.max(0, Arrays.asList(TABS).indexOf(tab)));
        tabs.choose(last[2]);
    }

    private void pick(String t) {
        if (t.equals(tab)) return;
        boolean forward = Arrays.asList(TABS).indexOf(t) > Arrays.asList(TABS).indexOf(tab);
        tab = t;
        last[3] = null;
        marks();
        fill();
        arrive(forward ? 1 : -1);
    }

    /** The cards come in one after the other, from the side the pill went to; from below (0) when the home first shows. */
    private void arrive(int from) {
        if (!Vision.moves(home) || held) return;
        float far = 44 * Vision.dp(home);
        for (int i = 0; i < Math.min(8, cards.getChildCount()); i++) {
            View v = cards.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationX(from * far);
            v.setTranslationY(from == 0 ? far : 0);
            v.animate().alpha(1f).translationX(0f).translationY(0f).setStartDelay(30L * (from < 0 ? Math.min(4, cards.getChildCount() - 1) - Math.min(4, i) : i))
                    .setDuration(380).setInterpolator(com.gathin.launchos.design.Motion.ENTER).start();
        }
    }

    /** Set while a row loses its views: the focus then lands on a tab for a moment, and that is not a choice. */
    private boolean emptying;

    private void empty(ViewGroup g) {
        emptying = true;
        g.removeAllViews();
        emptying = false;
    }

    private String filledWith = "";

    private void fill() {
        filledWith = prefs.getString(FAVORITES, "");
        View f = cards.getFocusedChild();
        String keep = f == null ? null : ((HomeApps.App) f.getTag()).id;
        boolean first = cards.getChildCount() == 0;
        List<HomeApps.App> list = HomeApps.tab(tab, all, HomeApps.split(prefs.getString(FAVORITES, "")), HomeApps.split(prefs.getString(RECENTS, "")));
        empty(cards);
        last[3] = null;
        for (HomeApps.App a : list) cards.addView(card(a));
        if (list.isEmpty() && loaded) {
            empty.setText(Vision.french("recentes".equals(tab) ? "Les applis ouvertes depuis l’accueil apparaîtront ici."
                    : "favoris".equals(tab) ? "Aucun favori. Restez appuyé sur OK sur une appli pour l’ajouter." : "Aucune appli de ce type sur la box."));
            cards.addView(empty);
        }
        int now = 0;
        if (keep != null || (first && !hasFocus() && !home.isFinishing())) {
            for (int i = 0; i < cards.getChildCount(); i++) {
                View v = cards.getChildAt(i);
                if (v.getTag() != null && ((HomeApps.App) v.getTag()).id.equals(keep)) {
                    last[3] = v;
                    now = i;
                }
            }
            if (!into(3)) into(2);
        }
        scroll.jump(now);
        if (first && loaded && !list.isEmpty()) arrive(0);
    }

    private View card(HomeApps.App a) {
        LinearLayout box = column();
        box.setTag(a);
        // Fades without a buffer of its own, which would cost more and cut the ring's halo off.
        box.forceHasOverlappingRendering(false);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setFocusable(true);
        box.setClickable(true);
        box.setContentDescription(a.name);
        FrameLayout tile = new FrameLayout(home);
        if (Light.ON) {   // the picture has its round corners in it: nothing to clip, nothing behind it
            tile.setBackground(Edge.glass(home, ROUND, 0xFF171A20));
        } else {
            tile.setBackgroundColor(0xFF171A20);
            round(tile, ROUND);
        }
        ImageView img = new ImageView(home);
        tile.addView(img, match());
        FrameLayout frame = new FrameLayout(home);
        frame.setClipChildren(false);
        frame.addView(tile, match());
        box.addView(frame, new LinearLayout.LayoutParams(Vision.px(home, CARD), Vision.px(home, HIGH)));
        TextView name = Vision.text(home, a.name, Vision.SMALL * Vision.textScale(home), Vision.IVORY, true);
        name.setGravity(Gravity.CENTER);
        name.setMaxWidth(Vision.px(home, CARD));
        name.setAlpha(0.62f);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.topMargin = Vision.px(home, 15);
        box.addView(name, np);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMarginEnd(Vision.px(home, GAP));
        box.setLayoutParams(bp);
        box.setOnFocusChangeListener((v, f) -> {
            // The ring, the row's slide, the size and the name's light follow together (Strip).
            if (f) {
                scroll.to(cards.indexOfChild(v));
                recolor(a);
            } else {
                scroll.run();
            }
        });
        box.setOnClickListener(v -> {
            if (moving != null) endMove();
            else open(a, frame);
        });
        box.setOnLongClickListener(v -> {
            menu(frame, a);
            return true;
        });
        picture(a, img, tile, scroll::run);
        return box;
    }

    /** The colour of the card at this place in the row, 0 when there is none. */
    private int toneAt(int i) {
        View v = cards.getChildAt(i);
        return v == null || v.getTag() == null ? 0 : tone((HomeApps.App) v.getTag());
    }

    private void recolor(HomeApps.App a) {
        int t = tone(a);
        if (t != tone && Scenes.PALETTE_APP.equals(Vision.get(home, Vision.PALETTE))) {
            tone = t;
            main.removeCallbacks(recolor);
            main.postDelayed(recolor, 250);   // not for every card passed on the way
        }
    }

    private static int tone(HomeApps.App a) {
        Pic p = PICS.get(a.picture);
        return p == null ? 0 : p.tone;
    }

    private void picture(HomeApps.App a, ImageView img, View tile, Runnable known) {
        Pic had = PICS.get(a.picture);
        if (had != null) {
            put(had, img, tile);
            known.run();
            return;
        }
        WORK.execute(() -> {
            Pic p = read(a);
            main.post(() -> {
                PICS.put(a.picture, p);
                put(p, img, tile);
                known.run();
            });
        });
    }

    private void put(Pic p, ImageView img, View tile) {
        if (Light.ON && p.banner != null) {
            img.setImageBitmap(p.banner);
            tile.setBackground(null);
            return;
        }
        if (p.banner != null) {
            img.setImageBitmap(p.banner);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        } else {
            tile.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, ground(p.tone)));
            img.setImageBitmap(p.icon);
            img.setScaleType(ImageView.ScaleType.CENTER);
        }
    }

    private Pic read(HomeApps.App a) {
        Pic p = new Pic();
        PackageManager pm = home.getPackageManager();
        try {
            ComponentName cn = ComponentName.unflattenFromString(a.id);
            Drawable b = null, i;
            if (a.pkg.equals(home.getPackageName())) {
                i = home.getDrawable(R.drawable.mibox_ic_music);
                if (i != null) i.setTint(Vision.IVORY);
                p.tone = 0x2E9BFF;
            } else {
                ActivityInfo info = pm.getActivityInfo(cn, 0);
                b = info.loadBanner(pm);
                if (b == null) b = info.applicationInfo.loadBanner(pm);
                i = info.loadIcon(pm);
            }
            if (b != null && b.getIntrinsicWidth() < b.getIntrinsicHeight() * 1.4f) b = null;
            if (b != null) p.banner = bitmap(b, Vision.px(home, CARD), Vision.px(home, HIGH));
            else if (i != null) p.icon = bitmap(i, Vision.px(home, 60), Vision.px(home, 60));
            Bitmap from = p.banner != null ? p.banner : p.icon;
            if (from != null && p.tone == 0) {
                Bitmap s = Bitmap.createScaledBitmap(from, 24, 24, true);
                int[] px = new int[24 * 24];
                s.getPixels(px, 0, 24, 0, 0, 24, 24);
                p.tone = HomeApps.tone(px);
            }
            if (Light.ON && from != null) whole(p);
        } catch (PackageManager.NameNotFoundException | RuntimeException | OutOfMemoryError e) {
            Logs.failed("VisionHome.read", e);
        }
        return p;
    }

    /** The two colours an app without a banner stands on. */
    private static int[] ground(int tone) {
        int own = tone == 0 ? 0x3A424E : tone;
        return new int[]{0xFF000000 | Scenes.mix(0x15181D, own, 0.62f), 0xFF000000 | Scenes.mix(0x101216, own, 0.2f)};
    }

    /** The light edition's card: ground, picture and round corners in one bitmap, for the graphics chip to copy as it is. */
    private void whole(Pic p) {
        int w = Vision.px(home, CARD), h = Vision.px(home, HIGH);
        float r = ROUND * Vision.dp(home);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        android.graphics.Paint ink = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
        android.graphics.Shader.TileMode clamp = android.graphics.Shader.TileMode.CLAMP;
        int[] on = ground(p.tone);
        ink.setColor(0xFF171A20);
        c.drawRoundRect(0, 0, w, h, r, r, ink);   // some banners are see-through in places
        ink.setShader(p.banner != null ? new android.graphics.BitmapShader(p.banner, clamp, clamp)
                : new android.graphics.LinearGradient(0, 0, w, h, on[0], on[1], clamp));
        c.drawRoundRect(0, 0, w, h, r, r, ink);
        if (p.banner == null) c.drawBitmap(p.icon, (w - p.icon.getWidth()) / 2f, (h - p.icon.getHeight()) / 2f, null);
        b.prepareToDraw();
        p.banner = b;
        p.icon = null;
    }

    private static Bitmap bitmap(Drawable d, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        // Fills the picture without stretching it.
        float dw = Math.max(1, d.getIntrinsicWidth()), dh = Math.max(1, d.getIntrinsicHeight());
        float k = Math.max(w / dw, h / dh);
        int sw = Math.round(dw * k), sh = Math.round(dh * k);
        d.setBounds((w - sw) / 2, (h - sh) / 2, (w - sw) / 2 + sw, (h - sh) / 2 + sh);
        d.draw(c);
        return b;
    }

    private void open(HomeApps.App a, View from) {
        ComponentName cn = ComponentName.unflattenFromString(a.id);
        if (cn == null) return;
        opened(home, a.id);
        Intent i = new Intent(Intent.ACTION_MAIN).setComponent(cn);
        if (!a.pkg.equals(home.getPackageName())) {
            i.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        }
        // The app grows out of its card.
        android.os.Bundle grow = Vision.moves(home) ? android.app.ActivityOptions.makeScaleUpAnimation(from, 0, 0, from.getWidth(), from.getHeight()).toBundle() : null;
        startActivitySafe(i, grow);
    }

    static void opened(Context c, String id) {
        SharedPreferences p = Vision.prefs(c);
        p.edit().putString(RECENTS, HomeApps.join(HomeApps.opened(HomeApps.split(p.getString(RECENTS, "")), id))).apply();
    }

    private boolean startActivitySafe(Intent i) {
        return startActivitySafe(i, null);
    }

    private boolean startActivitySafe(Intent i, android.os.Bundle how) {
        try {
            home.startActivity(i, how);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(home, R.string.mibox_screen_unavailable, Toast.LENGTH_LONG).show();
            return false;
        }
    }

    // ---- an app's menu, and moving a favourite ----

    private void menu(View anchor, HomeApps.App a) {
        List<String> fav = HomeApps.split(prefs.getString(FAVORITES, ""));
        boolean in = fav.contains(a.id);
        MiboxMenu m = new MiboxMenu(home, anchor, R.string.mibox_vision_app);
        m.edged(a.name);
        m.addAction(in ? R.drawable.mibox_ic_heart : R.drawable.mibox_ic_heart_outline, in ? "Retirer des favoris" : "Ajouter aux favoris", () -> {
            m.dismiss();
            if (in) fav.remove(a.id);
            else fav.add(a.id);
            prefs.edit().putString(FAVORITES, HomeApps.join(fav)).apply();
            if ("favoris".equals(tab)) fill();
        });
        if (in && "favoris".equals(tab)) {
            m.addAction(R.drawable.mibox_sym_reorder, "Déplacer", () -> {
                m.dismiss();
                moving = a.id;
                Toast.makeText(home, "Gauche et droite pour déplacer, OK pour poser.", Toast.LENGTH_SHORT).show();
            });
        }
        if (!a.pkg.equals(home.getPackageName())) {
            m.addAction(R.drawable.mibox_sym_package_2, "Infos de l’appli", () -> {
                m.dismiss();
                startActivitySafe(new Intent("com.gathin.tvhome.action.APP_INFO").setPackage(home.getPackageName()).putExtra(AppInfoActivity.EXTRA_PACKAGE, a.pkg));
            });
        }
        if (removable(a.pkg)) {
            m.addAction(R.drawable.mibox_sym_delete, "Désinstaller", () -> {
                m.dismiss();
                // Android asks before removing anything; the home hears of it from Android and draws itself again.
                startActivitySafe(new Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:" + a.pkg)));
            });
        }
        m.above();
        m.show();
    }

    /** Only what the family installed: not what came with the box, nor the apps this box is there for. */
    private boolean removable(String pkg) {
        try {
            int flags = home.getPackageManager().getApplicationInfo(pkg, 0).flags;
            return HomeApps.removable(pkg, (flags & ApplicationInfo.FLAG_SYSTEM) != 0) && !pkg.equals(home.getPackageName());
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void move(int by) {
        View v = cards.getFocusedChild();
        if (v == null || v.getTag() == null) return;
        int from = cards.indexOfChild(v), to = from + by;
        if (to < 0 || to >= cards.getChildCount()) return;
        List<String> f = HomeApps.moved(HomeApps.split(prefs.getString(FAVORITES, "")), moving, by);
        // Its neighbour goes round it, so the focus never leaves the card being moved.
        View other = cards.getChildAt(to);
        cards.removeViewAt(to);
        cards.addView(other, from);
        float gap = by * Vision.px(home, CARD + GAP);
        if (Vision.moves(home)) {
            other.setTranslationX(gap);
            other.animate().translationX(0f).setStartDelay(0).setDuration(260).setInterpolator(com.gathin.launchos.design.Motion.ENTER).start();
        }
        prefs.edit().putString(FAVORITES, HomeApps.join(f)).apply();
        scroll.carry(v);
        scroll.to(to);
    }

    private void endMove() {
        moving = null;
    }

    // ---- the remote ----

    /** Which of the four rows has the focus, -1 for none. */
    private int section() {
        for (int i = 0; i < sections.length; i++) if (sections[i].hasFocus()) return i;
        return -1;
    }

    /** Focuses a row where it was left, else at its start; false when it has nothing to focus. */
    private boolean into(int i) {
        ViewGroup g = (ViewGroup) sections[i];
        if (g.getVisibility() != VISIBLE) return false;
        View v = last[i];
        if (v != null && v.getParent() == g && v.isFocusable()) return v.requestFocus();
        for (int j = 0; j < g.getChildCount(); j++) if (g.getChildAt(j).isFocusable()) return g.getChildAt(j).requestFocus();
        return false;
    }

    /** Set by the first key. Until then the focus belongs on the first app, wherever Android put it meanwhile. */
    private boolean used;

    private void greet() {
        if (!used && loaded) post(() -> {
            if (!used && section() != 3) into(3);
        });
    }

    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has) greet();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        used = true;
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        int s = section();
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (down && moving == null) {
                    if (s < 0) return into(3) || into(2);
                    last[s] = s == 2 ? last[2] : ((ViewGroup) sections[s]).getFocusedChild();
                    int step = code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
                    for (int i = s + step; i >= 0 && i < sections.length; i += step) if (into(i)) break;
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (down) {
                    int by = code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
                    if (s < 0) return into(3) || into(2);
                    if (moving != null) {
                        move(by);
                        return true;
                    }
                    ViewGroup g = (ViewGroup) sections[s];
                    int to = g.indexOfChild(g.getFocusedChild()) + by;
                    if (to >= 0 && to < g.getChildCount()) g.getChildAt(to).requestFocus();
                    else if (s == 3 && e.getRepeatCount() == 0) scroll.bump(by);
                }
                return true;
            case KeyEvent.KEYCODE_MENU:
                if (e.getAction() == KeyEvent.ACTION_UP && s == 3 && moving == null) {
                    View v = cards.getFocusedChild();
                    if (v != null && v.getTag() != null) menu(((ViewGroup) v).getChildAt(0), (HomeApps.App) v.getTag());
                }
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (e.getAction() == KeyEvent.ACTION_UP) {
                    if (moving != null) {
                        endMove();
                    } else {
                        last[3] = null;
                        pick(Vision.get(home, Vision.TAB));
                        if (!into(3)) into(2);
                    }
                }
                return true;
            default:
                return super.dispatchKeyEvent(e);
        }
    }
}
