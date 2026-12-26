package com.gathin.tvhome.mibox;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.gathin.launchos.design.Motion;

import java.util.ArrayList;
import java.util.List;

/**
 * What plays, over the whole screen: its picture and the controls on the left; its lyrics, or what comes next, on the
 * right. After a while with nobody at the remote only the music's own things stay lit, and the first key brings the rest
 * back without doing anything else.
 */
@SuppressLint("ViewConstructor")
final class MusicNow extends FrameLayout {
    private static final long TICK_MS = 500, REST_MS = 12_000, STEP_MS = 10_000;
    private static final float LEFT = 48, COVER = 252, RIGHT = 356;

    private final MusicActivity home;
    private final MusicPlayer player;
    private final MusicLibrary library;
    final CoverView cover;
    private final TextView title, artist, time, length;
    private final MusicUi.Line line;
    private final FrameLayout shuffle, back, play, next, repeat, heart, timer, tune;
    private final LinearLayout controls, more, names;
    private final Tabs tabs;
    private final View words, coming;
    private final LyricsView lyrics;
    private final MusicList queue;
    private MusicLibrary.Track shown;
    private List<MusicLibrary.Track> listed;
    private boolean resting, running;
    /** Which side was asked for with the remote; until then, the lyrics when there are some. */
    private Boolean asked;
    private boolean queueShown;

    MusicNow(MusicActivity home, MusicPlayer player, MusicLibrary library) {
        super(home);
        this.home = home;
        this.player = player;
        this.library = library;
        setClipChildren(false);
        forceHasOverlappingRendering(false);
        cover = new CoverView(home, 18);
        addView(cover, MusicUi.at(home, LEFT, 50, COVER, COVER));
        names = new LinearLayout(home);
        names.setOrientation(LinearLayout.VERTICAL);
        title = Vision.text(home, "", Vision.HEADING, Vision.IVORY, true);
        artist = Vision.text(home, "", Vision.BODY, Vision.IVORY_2, false);
        names.addView(title);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(MusicUi.WRAP, MusicUi.WRAP);
        ap.topMargin = Vision.px(home, 5);
        names.addView(artist, ap);
        addView(names, MusicUi.at(home, LEFT, 320, COVER, MusicUi.WRAP));
        line = new MusicUi.Line(home);
        line.setFocusable(true);
        line.setContentDescription(home.getString(R.string.mibox_music_seek));
        line.setOnClickListener(v -> player.toggle());
        addView(line, MusicUi.at(home, LEFT - 8, 372, COVER + 16, 26));
        time = clock();
        addView(time, MusicUi.at(home, LEFT, 400, 80, MusicUi.WRAP));
        length = clock();
        length.setGravity(Gravity.END);
        addView(length, MusicUi.at(home, LEFT + COVER - 80, 400, 80, MusicUi.WRAP));

        controls = new LinearLayout(home);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setClipChildren(false);
        shuffle = MusicUi.round(home, R.drawable.mibox_sym_shuffle, 44, 22, "Lecture aléatoire", () -> player.setShuffle(!player.shuffled()));
        back = MusicUi.round(home, R.drawable.mibox_ic_prev, 44, 26, home.getString(R.string.mibox_music_prev), player::previous);
        play = MusicUi.round(home, R.drawable.mibox_ic_play, 58, 32, home.getString(R.string.mibox_music_play), player::toggle);
        next = MusicUi.round(home, R.drawable.mibox_ic_next, 44, 26, home.getString(R.string.mibox_music_next), player::next);
        repeat = MusicUi.round(home, R.drawable.mibox_sym_repeat, 44, 22, "Répéter", () -> player.setRepeat((player.repeat() + 1) % 3));
        float[] sizes = {44, 44, 58, 44, 44};
        View[] all = {shuffle, back, play, next, repeat};
        for (int i = 0; i < all.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Vision.px(home, sizes[i]), Vision.px(home, sizes[i]));
            if (i > 0) p.setMarginStart(Vision.px(home, 6));
            controls.addView(all[i], p);
        }
        addView(controls, MusicUi.at(home, LEFT - 3, 428, MusicUi.WRAP, 62));

        tabs = new Tabs(home);
        words = tabs.add(home.getString(R.string.mibox_music_menu_lyrics), false, Vision.BODY);
        coming = tabs.add("À suivre", true, Vision.BODY);
        for (View v : new View[]{words, coming}) v.setOnClickListener(x -> {
            asked = (Boolean) v.getTag();
            side();
        });
        addView(tabs, MusicUi.at(home, RIGHT - 16, 44, MusicUi.WRAP, MusicUi.WRAP));
        more = new LinearLayout(home);
        more.setClipChildren(false);
        heart = MusicUi.round(home, R.drawable.mibox_ic_heart_outline, 40, 21, home.getString(R.string.mibox_music_favorite_add), () -> library.toggleFavorite(player.track()));
        timer = MusicUi.round(home, R.drawable.mibox_ic_timer, 40, 21, home.getString(R.string.mibox_timer_title), this::timer);
        tune = MusicUi.round(home, R.drawable.mibox_ic_tune, 40, 21, home.getString(R.string.mibox_music_lyrics_options), this::options);
        for (View v : new View[]{tune, heart, timer}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Vision.px(home, 40), Vision.px(home, 40));
            p.setMarginStart(Vision.px(home, 8));
            more.addView(v, p);
        }
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(MusicUi.WRAP, MusicUi.WRAP, Gravity.TOP | Gravity.END);
        mp.topMargin = Vision.px(home, 42);
        mp.rightMargin = Vision.px(home, 48);
        addView(more, mp);

        lyrics = new LyricsView(home);
        lyrics.setClock(player::lyricsPosition);
        style();
        addView(lyrics, MusicUi.at(home, RIGHT, 100, 960 - RIGHT - 48, 400));
        queue = new MusicList(home, 1, 48, player, library, home.lines);
        addView(queue, MusicUi.at(home, RIGHT - 48, 88, 960 - RIGHT + 48, 452));
        queue.setVisibility(GONE);
    }

    private TextView clock() {
        TextView t = Vision.text(home, "", Vision.LABEL, Vision.IVORY_3, false);
        t.setFontFeatureSettings("tnum");
        return t;
    }

    // ---- shown or not ----

    /** The page is in front (or no more): only then does anything here run. */
    void run(boolean on) {
        running = on;
        removeCallbacks(tick);
        removeCallbacks(rest);
        light();
        if (on) {
            changed();
            wake();
        } else {
            lyrics.setPlaying(false);
        }
    }

    /** Opened anew: the lyrics when there are some, whatever was asked for last time. */
    void opened() {
        asked = null;
        side();
    }

    void focus() {
        play.requestFocus();
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            progress();
            if (running && player.isPlaying()) postDelayed(this, TICK_MS);
        }
    };

    private void progress() {
        long at = player.position(), of = player.duration();
        line.set(at, of);
        String a = MusicUi.clock(at);
        if (!a.contentEquals(time.getText())) time.setText(a);
        String b = of > 0 ? MusicUi.clock(of) : "";
        if (!b.contentEquals(length.getText())) length.setText(b);
    }

    void changed() {
        MusicLibrary.Track t = player.track();
        if (t == null) return;
        if (!t.equals(shown)) {
            boolean first = shown == null;
            shown = t;
            title.setText(t.title);
            artist.setText(t.artist.isEmpty() ? t.record() : t.artist);
            cover.show(t);
            if (!first && running && Vision.moves(home)) {
                names.setAlpha(0);
                names.animate().alpha(1).setDuration(Motion.LONG).setInterpolator(Motion.ENTER).start();
            }
        }
        boolean playing = player.isPlaying(), liked = library.isFavorite(t);
        MusicUi.set(play, playing ? R.drawable.mibox_ic_pause : R.drawable.mibox_ic_play, home.getString(playing ? R.string.mibox_music_pause : R.string.mibox_music_play));
        MusicUi.set(heart, liked ? R.drawable.mibox_ic_heart : R.drawable.mibox_ic_heart_outline, home.getString(liked ? R.string.mibox_music_favorite_remove : R.string.mibox_music_favorite_add));
        MusicUi.on(heart, liked);
        MusicUi.on(shuffle, player.shuffled());
        int r = player.repeat();
        MusicUi.set(repeat, r == MusicQueue.ONE ? R.drawable.mibox_sym_repeat_one : R.drawable.mibox_sym_repeat, r == MusicQueue.ONE ? "Répéter ce titre" : r == MusicQueue.ALL ? "Répéter tout" : "Répéter");
        MusicUi.on(repeat, r != MusicQueue.OFF);
        MusicUi.on(timer, SleepTimer.active(home));
        lyrics.setLyrics(player.lyrics(), home.getString(player.lyricsLoading() ? R.string.mibox_music_lyrics_loading : R.string.mibox_music_no_lyrics));
        side();
        queue.refresh();
        progress();
        removeCallbacks(tick);
        if (running && playing) postDelayed(tick, TICK_MS);
        if (!playing) wake();
        else later();
    }

    /** The lyrics, or what comes next. */
    private void side() {
        boolean q = asked != null ? asked : player.lyrics() == null && !player.lyricsLoading();
        boolean had = queue.hasFocus();
        if (q) fill();
        lyrics.setPlaying(running && !q && player.isPlaying());
        tune.setVisibility(q ? INVISIBLE : VISIBLE);
        tabs.choose(q ? coming : words);
        if (q == queueShown) return;
        queueShown = q;
        queue.setVisibility(q ? VISIBLE : GONE);
        lyrics.setVisibility(q ? GONE : VISIBLE);
        if (had) coming.requestFocus();
        if (running && Vision.moves(home)) {
            View v = q ? queue : lyrics;
            v.setAlpha(0);
            v.animate().alpha(1).setDuration(Motion.MEDIUM).setInterpolator(Motion.ENTER).start();
        }
    }

    private void fill() {
        List<MusicLibrary.Track> now = player.coming();
        if (now.equals(listed)) return;
        listed = now;
        List<MusicList.Item> items = new ArrayList<>();
        for (MusicLibrary.Track t : now) {
            items.add(MusicList.Item.track(t, 0, MusicUi.join(t.artist, t.record()), () -> {
                player.go(t);
                queue.scrollToPosition(0);
                coming.requestFocus();
            }, null));
        }
        if (now.isEmpty()) {
            TextView none = Vision.wrap(Vision.text(home, player.repeat() == MusicQueue.ALL ? "Tout recommence après ce titre." : "Rien après ce titre.", Vision.BODY, Vision.IVORY_3, false), 2);
            none.setPadding(Vision.px(home, 9), Vision.px(home, 6), 0, 0);
            items.add(MusicList.Item.view("none", none));
        }
        queue.set(items);
    }

    // ---- menus ----

    private void timer() {
        MiboxMenu m = TimerPill.menu(home, timer, () -> MusicUi.on(timer, SleepTimer.active(home)));
        m.edged(home.getString(R.string.mibox_timer_title));
        m.show();
    }

    private void style() {
        lyrics.setStyle(LyricsStyle.size(home), LyricsStyle.translation(home), LyricsStyle.words(home));
    }

    private void options() {
        MiboxMenu m = new MiboxMenu(home, tune, R.string.mibox_music_lyrics_options);
        m.edged(home.getString(R.string.mibox_music_lyrics_options));
        rows(m);
        m.show();
    }

    private void rows(MiboxMenu m) {
        int size = LyricsStyle.size(home), by = player.lyricsOffset();
        option(m, R.drawable.mibox_ic_lyrics, R.string.mibox_music_opt_size, home.getString(size == LyricsStyle.SMALL ? R.string.mibox_music_size_small : size == LyricsStyle.LARGE ? R.string.mibox_music_size_large : R.string.mibox_music_size_medium),
                () -> LyricsStyle.setSize(home, (size + 1) % 3));
        option(m, R.drawable.mibox_ic_line_library, R.string.mibox_music_opt_translation, home.getString(LyricsStyle.translation(home) ? R.string.mibox_music_shown : R.string.mibox_music_hidden),
                () -> LyricsStyle.setTranslation(home, !LyricsStyle.translation(home)));
        option(m, R.drawable.mibox_ic_line_lyrics, R.string.mibox_music_opt_words, home.getString(LyricsStyle.words(home) ? R.string.mibox_music_on : R.string.mibox_music_off),
                () -> LyricsStyle.setWords(home, !LyricsStyle.words(home)));
        String off = LyricsStyle.offsetText(by);
        m.addRow(R.drawable.mibox_ic_prev, "Paroles plus tard", off, false, () -> shift(m, by - LyricsStyle.OFFSET_STEP));
        m.addRow(R.drawable.mibox_ic_next, "Paroles plus tôt", off, false, () -> shift(m, by + LyricsStyle.OFFSET_STEP));
    }

    private void option(MiboxMenu m, int icon, int name, String value, Runnable turn) {
        m.addRow(icon, home.getString(name), value, false, () -> {
            turn.run();
            style();
            m.clearRows();
            rows(m);
        });
    }

    private void shift(MiboxMenu m, int to) {
        player.setLyricsOffset(LyricsStyle.clampOffset(to));
        m.clearRows();
        rows(m);
    }

    // ---- the remote ----

    private final Runnable rest = this::rest;

    private void rest() {
        if (!running || !player.isPlaying() || !hasWindowFocus()) return;
        resting = true;
        light();
    }

    private void later() {
        removeCallbacks(rest);
        if (running) postDelayed(rest, REST_MS);
    }

    /** True when the page was resting: the key only lit it again. */
    private boolean wake() {
        boolean was = resting;
        resting = false;
        if (was) light();
        later();
        return was;
    }

    private void light() {
        for (View v : new View[]{controls, tabs, more, line, time, length}) {
            v.animate().cancel();
            float to = resting && running ? 0 : 1;
            if (Vision.moves(home) && running) v.animate().alpha(to).setDuration(to == 0 ? 700 : 160).start();
            else v.setAlpha(to);
        }
    }

    /** True when the key was for this page. */
    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BACK) return false;
        if (wake()) return true;
        View f = findFocus();
        if (f == null) {
            focus();
            return true;
        }
        boolean up = k == KeyEvent.KEYCODE_DPAD_UP, down = k == KeyEvent.KEYCODE_DPAD_DOWN, left = k == KeyEvent.KEYCODE_DPAD_LEFT, right = k == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (!up && !down && !left && !right) return false;
        if (f == line) {
            if (left || right) {
                // Held down, it goes faster.
                long by = STEP_MS * (1 + Math.min(5, e.getRepeatCount() / 6));
                player.seekBy(left ? -by : by);
            } else if (up) {
                chosen().requestFocus();
            } else {
                focus();
            }
            return true;
        }
        if (f.getParent() == controls) {
            if (up) line.requestFocus();
            else if (left) step(controls, f, -1);
            else if (right && !step(controls, f, 1)) {
                if (queueShown && queue.open()) queue.into();
                else chosen().requestFocus();
            }
            return true;
        }
        if (f.getParent() == tabs || f.getParent() == more) {
            ViewGroup g = (ViewGroup) f.getParent();
            if (down) {
                if (queueShown && queue.open()) queue.into();
                else focus();
            } else if (left && !step(g, f, -1)) {
                if (g == more) chosen().requestFocus();
                else focus();
            } else if (right && !step(g, f, 1) && g == tabs) {
                (queueShown ? heart : tune).requestFocus();
            }
            return true;
        }
        if (queue.hasFocus()) {
            if (left) focus();
            else if (up && queue.atEnd(FOCUS_UP)) chosen().requestFocus();
            else return right || down && queue.atEnd(FOCUS_DOWN);
            return true;
        }
        return false;
    }

    private View chosen() {
        return queueShown ? coming : words;
    }

    private static boolean step(ViewGroup of, View from, int way) {
        View to = of.getChildAt(of.indexOfChild(from) + way);
        return to != null && to.getVisibility() == VISIBLE && to.requestFocus();
    }
}
