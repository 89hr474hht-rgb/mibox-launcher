package com.gathin.launchos.tv;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Rect;
import android.net.Uri;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Live TV inside the main screen, so a channel can shrink into the small window at the bottom right of Chaînes and
 * grow back without stopping. Full screen: Up/Down (or CH+/CH−) zap inside the list it was started from, held they
 * go back to the channel watched before; digits go to a number; OK shows what is on, held it opens the channel's
 * sheet ({@link LiveSheet}); Back shrinks it (or stops it when the mini player is off).
 *
 * <p>A stream that drops, or stands still ({@link Freeze}), is closed and asked for again after waits that grow
 * ({@link Relaunch}), once in the other format (MPEG-TS or HLS) when it never played; the format that played is
 * remembered for the account (Options), so the next channel asks for it first. "Depuis le début" plays the
 * provider's recording of the programme on now ({@link Replay}); at its end the live channel comes back.
 *
 * <p>A channel the parental code guards never starts here, whatever asked for it. The time spent on each channel feeds
 * the favourites. Main thread only.
 */
final class LivePlayer {
    enum Mode { HIDDEN, FULL, MINI }

    interface Host {
        /** Where the small window goes, in the root's coordinates; null when the page is not shown. */
        Rect miniBounds();

        void modeChanged(Mode mode);

        void channelChanged(Item channel);

        /** Plays a channel that may be outside the list Up and Down go through. */
        void tune(Item channel);

        /** The channel with this number, among all those shown; null when there is none. */
        Item numbered(int number);
    }

    private static final long INFO_MS = 4500;
    private static final long FLUSH_MS = 30_000;
    /** How often a still picture and the timer are looked at. */
    private static final long WATCH_MS = 2000;
    /** Held this long, Up, Down and OK do their second thing. */
    private static final long HOLD_MS = 450;
    /** How long a number typed waits for another digit. */
    private static final long DIAL_MS = 1600;
    private static final long JUMP_DELAY_MS = 700, JUMP_MS = 60_000;

    private final Activity activity;
    private final FrameLayout layer;
    private final PlayerView video;
    private final View info, error, frame;
    private final TextView badge, bigNumber, bigName, infoTitle, infoSub, infoNow, infoNext, errorText, caption, infoInitials, infoKeys;
    private final ImageView infoLogo;
    private final View infoGuide, infoBar, infoTrack;
    private final Host host;

    private ExoPlayer player;
    private Xtream api;
    private Mode mode = Mode.HIDDEN;
    private List<Item> channels = new ArrayList<>();
    private int index;
    private String group = "";
    /** The format asked for now. */
    private boolean hls;
    private final Relaunch relaunch = new Relaunch();
    private final Freeze freeze = new Freeze();
    private final LastChannel last = new LastChannel();
    private final Dial dial = new Dial();
    private Session session;
    /** The recording playing instead of the live channel, null for the live channel itself. */
    private Replay replay;
    private long jump;
    private boolean placeKept;
    private String startWanted;
    /** The key held down now, and whether it did its second thing already (its release then does nothing). */
    private int held = -1;
    private boolean heldUsed, askedBefore;
    /** When the channel filled the screen. */
    private long fullSince;
    private Epg.Listing guide;
    private String guideFor;
    private ValueAnimator move;
    /** Viewing time not yet counted: since when the picture has been playing (0 when it is not). */
    private long playingSince;
    private final Runnable hideInfo;
    private final Runnable flush = new Runnable() {
        @Override
        public void run() {
            countViewing();
            if (playingSince > 0) playingSince = System.currentTimeMillis();
            layer.postDelayed(this, FLUSH_MS);
        }
    };
    private final Runnable watch = new Runnable() {
        @Override
        public void run() {
            layer.postDelayed(this, WATCH_MS);
            if (player == null) return;
            if (SleepTimer.due(SleepTimer.now())) {
                stop();
                Notice.show(activity, activity.getString(R.string.sleep_done), true);
                return;
            }
            int state = player.getPlaybackState();
            boolean loading = state == Player.STATE_BUFFERING;
            boolean wanted = player.getPlayWhenReady() && (loading || state == Player.STATE_READY)
                    && player.getPlaybackSuppressionReason() == Player.PLAYBACK_SUPPRESSION_REASON_NONE;
            if (freeze.stuck(SleepTimer.now(), wanted, loading, place())) {
                freeze.reset();
                failed(null);
            }
        }
    };

    LivePlayer(Activity activity, FrameLayout layer, Host host) {
        this.activity = activity;
        this.layer = layer;
        this.host = host;
        video = layer.findViewById(R.id.live_video);
        info = layer.findViewById(R.id.info);
        error = layer.findViewById(R.id.error);
        frame = layer.findViewById(R.id.live_frame);
        badge = layer.findViewById(R.id.info_badge);
        bigNumber = layer.findViewById(R.id.live_number);
        bigName = layer.findViewById(R.id.live_name);
        infoTitle = layer.findViewById(R.id.info_title);
        infoSub = layer.findViewById(R.id.info_sub);
        infoNow = layer.findViewById(R.id.info_now);
        infoNext = layer.findViewById(R.id.info_next);
        infoGuide = layer.findViewById(R.id.info_guide);
        infoBar = layer.findViewById(R.id.info_bar);
        infoTrack = layer.findViewById(R.id.info_track);
        infoLogo = layer.findViewById(R.id.info_logo);
        infoInitials = layer.findViewById(R.id.info_initials);
        infoKeys = layer.findViewById(R.id.info_keys);
        errorText = layer.findViewById(R.id.error_text);
        caption = layer.findViewById(R.id.pip_caption);
        hideInfo = () -> {
            bigNumber.setVisibility(View.GONE);
            bigName.setVisibility(View.GONE);
            info.animate().alpha(0f).setDuration(250).withEndAction(() -> info.setVisibility(View.GONE)).start();
        };
        layer.setOnClickListener(v -> {
            if (mode == Mode.MINI) full();
        });
    }

    Mode mode() {
        return mode;
    }

    boolean isFull() {
        return mode == Mode.FULL;
    }

    /** The channel playing (or kept for the window), null when none. */
    Item current() {
        return mode == Mode.HIDDEN || channels.isEmpty() ? null : channels.get(index);
    }

    void setApi(Xtream api) {
        this.api = api;
        last.clear();
        if (api == null) stop();
    }

    // ---- what the page asks ----

    /** Plays channels.get(index) full screen; the same channel already in the window just grows back. */
    void play(List<Item> list, int i, String groupName) {
        if (api == null || list.isEmpty()) return;
        Item wanted = list.get(i);
        if (refused(wanted)) return;
        Item now = current();
        channels = new ArrayList<>(list);
        group = groupName;
        index = i;
        if (now != null && now.id.equals(wanted.id) && player != null) {
            full();
            return;
        }
        ensurePlayer();
        playChannel(i);
        setMode(Mode.FULL, true);
    }

    /**
     * The whole list arrived while a channel played alone (started from History before the list was read): Up and
     * Down now go through it, from that channel, and the stream goes on untouched.
     */
    void widen(ZapList list, String groupName) {
        Item now = current();
        if (now == null || channels.size() > 1 || !list.channels.get(list.index).id.equals(now.id)) return;
        channels = new ArrayList<>(list.channels);
        index = list.index;
        group = groupName;
    }

    /** The parental code guards this channel: it does not start, and the screen says why. */
    private boolean refused(Item c) {
        if (!Access.of(activity).guarded(c)) return false;
        Notice.show(activity, activity.getString(R.string.play_guarded), false);
        return true;
    }

    /** After the app left the screen, the code may be needed again: the channels it guards leave the list. */
    private void dropGuarded() {
        Access access = Access.of(activity);
        List<Item> left = new ArrayList<>();
        int at = 0;
        for (int i = 0; i < channels.size(); i++) {
            Item c = channels.get(i);
            if (access.guarded(c)) continue;
            if (i <= index) at = left.size();
            left.add(c);
        }
        channels = left;
        index = at;
    }

    /**
     * While in the window: plays list.get(i) there without growing it, and Up and Down full screen go on through that
     * list (Favoris: moving through the list changes the channel in the window).
     */
    void playInWindow(List<Item> list, int i, String groupName) {
        if (mode != Mode.MINI || api == null || list.isEmpty() || i < 0 || i >= list.size()) return;
        if (refused(list.get(i))) return;
        Item now = current();
        channels = new ArrayList<>(list);
        group = groupName;
        index = i;
        if (now != null && now.id.equals(list.get(i).id) && player != null) return;
        ensurePlayer();
        playChannel(i);
    }

    void full() {
        if (mode == Mode.HIDDEN) return;
        setMode(Mode.FULL, true);
        showInfo();
    }

    /** Back while full screen: into the window, or off. */
    void back() {
        if (mode != Mode.FULL) return;
        if (Options.miniPlayer(activity) && host.miniBounds() != null) setMode(Mode.MINI, true);
        else stop();
    }

    void stop() {
        if (mode == Mode.HIDDEN && player == null) return;
        countViewing();
        release();
        setMode(Mode.HIDDEN, false);
    }

    /** The activity is no longer visible: the stream stops; {@link #resume()} starts it again where it was. */
    void pause() {
        countViewing();
        keepPlace();
        release();
    }

    void resume() {
        Players.picture(video, activity);
        if (mode == Mode.HIDDEN || channels.isEmpty() || api == null) return;
        if (refused(channels.get(index))) {
            channels = new ArrayList<>();
            index = 0;
            setMode(Mode.HIDDEN, false);
            return;
        }
        dropGuarded();
        if (mode == Mode.MINI && host.miniBounds() == null) {
            setMode(Mode.HIDDEN, false);
            return;
        }
        ensurePlayer();
        Replay kept = replay;
        playChannel(index);
        if (kept != null) replay(kept);
        setMode(mode, false);
    }

    /** Keys while full screen. */
    boolean key(KeyEvent e) {
        if (mode != Mode.FULL) return false;
        int k = e.getKeyCode();
        int digit = NumberPad.digit(k);
        if (e.getAction() != KeyEvent.ACTION_DOWN) {
            boolean shortPress = k == held && !heldUsed && !e.isCanceled();
            if (k == held) held = -1;
            if (shortPress) pressed(k);
            return digit >= 0 || handles(k);
        }
        if (digit >= 0) {
            dial(digit);
            return true;
        }
        if (error.getVisibility() == View.VISIBLE && (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER)) {
            playChannel(index);
            return true;
        }
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                // Pressed while the channel was still growing: the arrow was meant for the list, not to zap.
                if (e.getRepeatCount() == 0 && !KeyGuard.settled(e.getEventTime(), fullSince)) return true;
                // These have a second meaning when held: the first one waits for the key to come up.
                if (e.getRepeatCount() == 0) {
                    held = k;
                    heldUsed = false;
                } else if (k == held && !heldUsed && e.getEventTime() - e.getDownTime() >= HOLD_MS) {
                    heldUsed = true;
                    if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) before();
                    else sheet();
                }
                return true;
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
                step(k == KeyEvent.KEYCODE_CHANNEL_UP);
                return true;
            case KeyEvent.KEYCODE_LAST_CHANNEL:
                before();
                return true;
            case KeyEvent.KEYCODE_MENU:
                sheet();
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (replay != null) jump(k == KeyEvent.KEYCODE_DPAD_RIGHT ? JUMP_MS : -JUMP_MS);
                else showInfo();
                return true;
            case KeyEvent.KEYCODE_INFO:
                showInfo();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                go();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_STOP:
                if (player != null) player.pause();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (player != null && player.getPlayWhenReady()) player.pause();
                else go();
                return true;
            case KeyEvent.KEYCODE_BACK:
                back();
                return true;
            default:
                return false;   // volume, Home and the like go to the system
        }
    }

    /** A short press of a key that also means something when held. */
    private void pressed(int k) {
        if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) {
            // The remote's Chaîne +/- keys always go up and down the list; the arrows follow Réglages › Lecture.
            step((k == KeyEvent.KEYCODE_DPAD_UP) != Options.zapInverted(activity));
        } else if (dial.number() > 0) {
            dialled();
        } else if (player != null && !player.getPlayWhenReady()) {
            go();
        } else {
            showInfo();
        }
    }

    private void step(boolean next) {
        int n = channels.size();
        if (n > 1) playChannel(next ? (index + 1) % n : (index - 1 + n) % n);
    }

    /** Playing again after a pause: a live channel starts from now, a recording from where it was. */
    private void go() {
        if (player == null || channels.isEmpty()) return;
        player.play();
        if (replay == null) start(channels.get(index));
        showInfo();
    }

    /** The channel watched before this one; without one yet, the last of the history that may be shown. */
    void before() {
        Item now = current();
        Item c = last.before();
        if (c == null) {
            History h = History.get(activity);
            List<Item> seen = h == null ? new ArrayList<>() : Access.of(activity).remembered(h.recentChannels(8));
            for (Item x : seen) if (c == null && (now == null || !x.id.equals(now.id))) c = x;
        }
        if (c == null) {
            Notice.show(activity, activity.getString(R.string.live_no_previous), false);
            return;
        }
        askedBefore = true;
        go(c);
        askedBefore = false;
    }

    /** Plays a channel: in the list Up and Down go through when it is there, else among all of them. */
    void go(Item c) {
        for (int i = 0; i < channels.size(); i++) {
            if (!channels.get(i).id.equals(c.id)) continue;
            if (refused(c)) return;
            ensurePlayer();
            playChannel(i);
            return;
        }
        host.tune(c);
    }

    // ---- a channel's number ----

    private final Runnable dialled = this::dialled;

    private void dial(int digit) {
        dial.add(digit);
        layer.removeCallbacks(dialled);
        layer.removeCallbacks(hideInfo);
        info.setVisibility(View.GONE);
        Item c = host.numbered(dial.number());
        bigNumber.setText(dial.text().isEmpty() ? "–" : dial.text());
        bigName.setText(c == null ? activity.getString(R.string.pad_none) : LivePage.display(activity, c));
        bigNumber.setVisibility(View.VISIBLE);
        bigName.setVisibility(View.VISIBLE);
        layer.postDelayed(dialled, dial.full() ? 400 : DIAL_MS);
    }

    private void dialled() {
        layer.removeCallbacks(dialled);
        int n = dial.number();
        dial.clear();
        tuneTo(n);
    }

    /** Goes to a channel by its number; says so when no channel has it. */
    void tuneTo(int n) {
        bigNumber.setVisibility(View.GONE);
        bigName.setVisibility(View.GONE);
        if (n <= 0) return;
        Item c = host.numbered(n);
        if (c == null) Notice.show(activity, activity.getString(R.string.pad_no_channel, n), false);
        else if (current() != null && c.id.equals(current().id)) showInfo();
        else go(c);
    }

    /** What the sheet asks while it is open. */
    Item numbered(int n) {
        return host.numbered(n);
    }

    private void sheet() {
        Item c = current();
        if (c == null) return;
        layer.removeCallbacks(hideInfo);
        hideInfo.run();
        LiveSheet.show(activity, this, c);
    }

    Player player() {
        return player;
    }

    /** What is on now on the channel playing, null when the guide does not say. */
    Epg.Programme onNow() {
        return guide == null ? null : guide.now(System.currentTimeMillis() / 1000);
    }

    // ---- "Depuis le début" ----

    boolean replaying() {
        return replay != null;
    }

    boolean canReplay() {
        return replay == null && Replay.possible(current(), onNow(), System.currentTimeMillis() / 1000);
    }

    void fromStart() {
        if (canReplay()) replay(new Replay(onNow()));
    }

    /** The channel about to play starts from the beginning of its programme, once the guide says which one is on. */
    void fromStartNext(Item c) {
        startWanted = c.id;
    }

    private void replay(Replay r) {
        if (player == null || channels.isEmpty()) return;
        replay = r;
        relaunch.reset();
        player.play();
        start(channels.get(index));
        showInfo();
    }

    /** Back to what is broadcast now. */
    void toLive() {
        replay = null;
        relaunch.reset();
        if (player == null || channels.isEmpty()) return;
        player.play();
        start(channels.get(index));
        showInfo();
    }

    /** Left and Right in a recording: a minute back or on; several presses make one jump. */
    private void jump(long ms) {
        jump += ms;
        infoSub.setText(activity.getString(jump < 0 ? R.string.replay_back : R.string.replay_on,
                Math.abs(jump) / 60_000));
        layer.removeCallbacks(jumped);
        layer.postDelayed(jumped, JUMP_DELAY_MS);
        reveal();
    }

    private final Runnable jumped = this::jumped;

    private void jumped() {
        long by = jump;
        jump = 0;
        if (replay == null || player == null) return;
        if (replay.moveTo(replay.at(player.getCurrentPosition()) + by, System.currentTimeMillis() / 1000)) {
            start(channels.get(index));
            showInfo();
        } else {
            toLive();
        }
    }

    /** Before the player goes or starts again: the recording is asked for again from where it was. */
    private void keepPlace() {
        if (replay != null && player != null && !placeKept) {
            placeKept = true;   // the player still says the same position once stopped: counted once
            replay.moveTo(replay.at(player.getCurrentPosition()), System.currentTimeMillis() / 1000);
        }
    }

    /**
     * How far the stream has played, whatever it does with its window: a live HLS list slides, so the position in it
     * can stand still while the picture moves.
     */
    private long place() {
        long at = player.getCurrentPosition();
        Timeline t = player.getCurrentTimeline();
        return t.isEmpty() ? at : at - t.getPeriod(player.getCurrentPeriodIndex(), new Timeline.Period())
                .getPositionInWindowMs();
    }

    private static boolean handles(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_LAST_CHANNEL:
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_STOP:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_INFO:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_BACK:
                return true;
            default:
                return false;
        }
    }

    // ---- playback ----

    private void ensurePlayer() {
        if (player != null) return;
        player = Players.build(activity);
        video.setPlayer(player);
        Players.picture(video, activity);
        session = new Session(activity, player, true, this::go, () -> step(true), () -> step(false));
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException e) {
                failed(e);
            }

            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) {
                    // The tries left come back only after a while of steady playback, so a stream that keeps
                    // failing a few seconds in ends on a message instead of trying forever.
                    layer.removeCallbacks(steady);
                    layer.postDelayed(steady, STEADY_MS);
                    // This format plays on this account: the next channel asks for it first.
                    if (api != null && replay == null) Options.setLiveHls(activity, api.accountKey(), hls);
                    subtitle();
                    error.setVisibility(View.GONE);
                    caption();
                }
                // A live channel has no end: a stream that says so was cut, like one that fails.
                if (state == Player.STATE_ENDED) {
                    if (replay != null) toLive();
                    else failed(null);
                }
            }

            @Override
            public void onPlayWhenReadyChanged(boolean wanted, int reason) {
                // Paused by a key, by another app's sound or by a headset taken off: the screen says how to go on.
                subtitle();
                if (!wanted && mode == Mode.FULL && player != null) reveal();
            }

            @Override
            public void onIsPlayingChanged(boolean playing) {
                if (playing) {
                    if (playingSince == 0) playingSince = System.currentTimeMillis();
                } else {
                    countViewing();
                }
            }
        });
        layer.removeCallbacks(flush);
        layer.postDelayed(flush, FLUSH_MS);
        freeze.reset();
        layer.removeCallbacks(watch);
        layer.postDelayed(watch, WATCH_MS);
    }

    private void release() {
        for (Runnable r : new Runnable[]{flush, steady, again, watch, jumped, dialled}) layer.removeCallbacks(r);
        dial.clear();
        jump = 0;
        held = -1;
        bigNumber.setVisibility(View.GONE);
        bigName.setVisibility(View.GONE);
        if (session != null) session.release();
        session = null;
        if (player != null) {
            video.setPlayer(null);
            player.release();
            player = null;
        }
        playingSince = 0;
    }

    private static final long STEADY_MS = 10_000;

    private void playChannel(int i) {
        if (player == null || channels.isEmpty()) return;
        countViewing();
        index = i;
        replay = null;
        relaunch.reset();
        hls = Options.liveHls(activity, api.accountKey());
        Item c = channels.get(i);
        last.playing(c, SleepTimer.now(), askedBefore);
        player.play();
        start(c);
        infoTitle.setText(LivePage.display(activity, c));
        subtitle();
        session.title(LivePage.display(activity, c), group);
        infoInitials.setText(Ui.initials(c.title));
        Images.load(infoLogo, c.image, Ui.dp(activity, 120), infoInitials);
        if (!c.id.equals(guideFor)) {
            guide = null;
            guideFor = c.id;
        }
        caption();
        if (mode == Mode.FULL) showInfo();
        Epg.get(api, c.id, listing -> {
            if (!c.id.equals(guideFor) || activity.isDestroyed()) return;
            guide = listing;
            showGuide();
            caption();
            if (c.id.equals(startWanted) && player != null) fromStart();
            startWanted = null;
        });
        host.channelChanged(c);
    }

    /** Asks for the channel in the current format (hls or MPEG-TS). */
    private void start(Item c) {
        // Whatever was planned for the channel before this one no longer applies.
        layer.removeCallbacks(again);
        layer.removeCallbacks(steady);
        error.setVisibility(View.GONE);
        layer.removeCallbacks(jumped);
        jump = 0;
        placeKept = false;
        freeze.reset();
        String from = replay == null ? null
                : Xtream.replayStart(replay.programme.panelStart, replay.programme.start - Epg.shiftSeconds(c.id),
                replay.startMinute());
        MediaItem.Builder b = new MediaItem.Builder()
                .setUri(Uri.parse(from == null ? api.liveUrl(c, hls) : api.replayUrl(c, from, replay.minutes(), hls)))
                .setMimeType(hls ? MimeTypes.APPLICATION_M3U8 : MimeTypes.VIDEO_MP2T);
        if (from == null) b.setLiveConfiguration(new MediaItem.LiveConfiguration.Builder().build());
        player.setMediaItem(b.build());
        player.prepare();
    }

    private final Runnable steady = relaunch::steady;

    /** Asks again for the channel on now, from the live edge. */
    private final Runnable again = () -> {
        if (player != null && !channels.isEmpty()) start(channels.get(index));
    };

    /** e is null when the stream ended without an error. */
    private void failed(PlaybackException e) {
        layer.removeCallbacks(steady);
        if (player == null || channels.isEmpty()) return;
        keepPlace();
        // The connection is closed before the wait: most accounts allow one, and it must be free to be asked again.
        player.stop();
        Relaunch.Step next = relaunch.next();
        if (!next.givesUp()) {
            if (next.otherFormat) hls = !hls;
            infoSub.setText(!next.otherFormat ? R.string.retrying : hls ? R.string.retrying_hls : R.string.retrying_ts);
            if (mode == Mode.FULL) reveal();
            layer.removeCallbacks(again);
            layer.postDelayed(again, next.waitMs);
            return;
        }
        if (replay != null) {
            // The recording cannot be had: the channel itself goes on.
            Notice.show(activity, activity.getString(R.string.replay_failed), false);
            toLive();
            return;
        }
        errorText.setText(e == null ? activity.getString(R.string.play_err_ended) : Players.describe(activity, e));
        error.setVisibility(mode == Mode.FULL ? View.VISIBLE : View.GONE);
        caption.setText(activity.getString(R.string.play_failed));
    }

    private void countViewing() {
        if (playingSince <= 0 || channels.isEmpty()) return;
        long ms = System.currentTimeMillis() - playingSince;
        playingSince = player != null && player.isPlaying() ? System.currentTimeMillis() : 0;
        History h = History.get(activity);
        if (h != null && ms > 0 && ms < 6 * 60 * 60 * 1000L) h.watched(channels.get(index), ms);
    }

    // ---- overlays ----

    /** Under the title: the list the channel is in, how late a recording is, or how to go on after a pause. */
    private void subtitle() {
        boolean paused = player != null && !player.getPlayWhenReady();
        badge.setText(replay == null ? R.string.live : R.string.replay_badge);
        infoSub.setText(paused ? activity.getString(R.string.live_paused) : replay != null
                ? activity.getString(R.string.replay_sub) : group);
    }

    private void showInfo() {
        subtitle();
        reveal();
    }

    /** Shows the panel with the line it has now, for a while. */
    private void reveal() {
        showGuide();
        Item c = current();
        int number = c == null ? 0 : LivePage.number(activity, c);
        if (dial.number() == 0) {
            bigNumber.setText(number > 0 ? String.valueOf(number) : "");
            bigNumber.setVisibility(number > 0 && mode == Mode.FULL ? View.VISIBLE : View.GONE);
            bigName.setVisibility(View.GONE);
        }
        infoKeys.setText(Options.miniPlayer(activity) ? R.string.live_keys : R.string.live_keys_no_pip);
        info.removeCallbacks(hideInfo);
        info.animate().cancel();
        info.setAlpha(1f);
        info.setVisibility(View.VISIBLE);
        info.postDelayed(hideInfo, INFO_MS);
    }

    private void showGuide() {
        long sec = System.currentTimeMillis() / 1000;
        Epg.Programme now = replay != null ? replay.programme : guide == null ? null : guide.now(sec);
        Epg.Programme next = guide == null ? null : guide.next(sec);
        if (now == null && next == null) {
            infoGuide.setVisibility(View.GONE);
            return;
        }
        infoGuide.setVisibility(View.VISIBLE);
        infoNow.setVisibility(now == null ? View.GONE : View.VISIBLE);
        infoTrack.setVisibility(now == null ? View.GONE : View.VISIBLE);
        if (now != null) {
            infoNow.setText(activity.getString(R.string.guide_now, Players.clock(now.start), Players.clock(now.end), now.title));
            infoBar.setPivotX(0);
            infoBar.setScaleX(now.progress(replay == null || player == null ? sec
                    : now.start + replay.at(player.getCurrentPosition()) / 1000));
        }
        infoNext.setVisibility(next == null ? View.GONE : View.VISIBLE);
        if (next != null) infoNext.setText(activity.getString(R.string.guide_next, Players.clock(next.start), next.title));
    }

    /** The line at the bottom of the small window: the channel and what is on. */
    private void caption() {
        Item c = channels.isEmpty() ? null : channels.get(index);
        if (c == null) return;
        Epg.Programme now = guide == null ? null : guide.now(System.currentTimeMillis() / 1000);
        caption.setText(now == null ? LivePage.display(activity, c) : LivePage.display(activity, c) + "  ·  " + now.title);
    }

    // ---- size and place ----

    private void setMode(Mode m, boolean animate) {
        Mode old = mode;
        mode = m;
        if (m == Mode.FULL && old != m) fullSince = android.os.SystemClock.uptimeMillis();
        if (m != Mode.FULL) {
            bigNumber.setVisibility(View.GONE);
            bigName.setVisibility(View.GONE);
        }
        if (m == Mode.HIDDEN) {
            replay = null;
            if (move != null) move.cancel();
            layer.setVisibility(View.GONE);
            info.setVisibility(View.GONE);
            host.modeChanged(m);
            return;
        }
        boolean mini = m == Mode.MINI;
        Rect target = mini ? host.miniBounds() : new Rect(0, 0, ((View) layer.getParent()).getWidth(),
                ((View) layer.getParent()).getHeight());
        if (target == null) {
            stop();
            return;
        }
        info.setVisibility(View.GONE);
        if (mini) error.setVisibility(View.GONE);
        caption.setVisibility(mini ? View.VISIBLE : View.GONE);
        frame.setVisibility(mini ? View.VISIBLE : View.GONE);
        layer.setFocusable(mini);
        layer.setVisibility(View.VISIBLE);
        Rect from = current(layer);
        if (!animate || old == Mode.HIDDEN || from.isEmpty()) {
            if (old == Mode.HIDDEN) {
                layer.setAlpha(0f);
                layer.animate().alpha(1f).setDuration(220).start();
            }
            place(target);
        } else {
            if (move != null) move.cancel();
            move = ValueAnimator.ofFloat(0f, 1f);
            move.setDuration(260);
            move.setInterpolator(new DecelerateInterpolator(1.6f));
            move.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                place(new Rect(lerp(from.left, target.left, f), lerp(from.top, target.top, f),
                        lerp(from.right, target.right, f), lerp(from.bottom, target.bottom, f)));
            });
            move.start();
        }
        host.modeChanged(m);
        if (m == Mode.FULL) layer.requestFocus();
    }

    /** The window's slot moved (the panel above it changed height): the window follows it, without a mode change. */
    void followWindow() {
        if (mode != Mode.MINI || (move != null && move.isRunning())) return;
        Rect target = host.miniBounds();
        if (target != null && !target.equals(current(layer))) place(target);
    }

    private static int lerp(int a, int b, float f) {
        return Math.round(a + (b - a) * f);
    }

    private static Rect current(View v) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
        int w = v.getWidth(), h = v.getHeight();
        return w <= 0 ? new Rect() : new Rect(lp.leftMargin, lp.topMargin, lp.leftMargin + w, lp.topMargin + h);
    }

    private void place(Rect r) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) layer.getLayoutParams();
        lp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
        lp.width = r.width();
        lp.height = r.height();
        lp.leftMargin = r.left;
        lp.topMargin = r.top;
        layer.setLayoutParams(lp);
    }
}
