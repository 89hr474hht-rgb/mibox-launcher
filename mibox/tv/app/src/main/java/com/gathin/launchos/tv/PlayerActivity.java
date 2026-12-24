package com.gathin.launchos.tv;

import android.app.PictureInPictureParams;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.util.Rational;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.OptIn;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Films and episodes, full screen, with the app's own display ({@link Osd}): OK is play/pause, Left and Right seek
 * 10 s back or 30 s on. The position is saved every {@link #SAVE_MS} and on stop (History, for Reprendre); at the
 * end of an episode the next one of the season starts (Réglages). What to play comes in the Intent, the season's
 * episodes included, so it survives the process being killed; the stream's address never does, as it holds the
 * account: it is made here, from the saved account, when the player starts. The player lives from onStart to onStop.
 * Live channels play in the main screen instead ({@link LivePlayer}).
 */
public final class PlayerActivity extends GuardedActivity {
    private static final String EXTRA_START = "start_ms";
    private static final String EXTRA_KIND = "kind";
    private static final String EXTRA_ID = "id";
    private static final String EXTRA_NAME = "name";
    private static final String EXTRA_IMAGE = "image";
    private static final String EXTRA_EXT = "ext";
    /** The film's group, or the episode's series', and whether the panel marks it for adults: for the parental code. */
    private static final String EXTRA_CATEGORY = "category", EXTRA_ADULT = "adult";
    private static final String EXTRA_SERIES = "series_id";
    private static final String EXTRA_SERIES_NAME = "series_name";
    private static final String EXTRA_COVER = "cover";
    private static final String EXTRA_SEASON = "season";
    private static final String EXTRA_EPISODE_INDEX = "episode_index";
    /** The season's episodes, as parallel arrays (ids, names, pictures, extensions, numbers). */
    private static final String EXTRA_EP_IDS = "ep_ids", EXTRA_EP_NAMES = "ep_names", EXTRA_EP_IMAGES = "ep_images",
            EXTRA_EP_EXTS = "ep_exts", EXTRA_EP_NUMS = "ep_nums";
    private static final long SAVE_MS = 15_000;

    /** The season the episode was started from, so the next one can follow; empty for a film. */
    private final List<Item> episodes = new ArrayList<>();
    private ExoPlayer player;
    private PlayerView view;
    private View error;
    private TextView errorText, toast;
    private Xtream api;
    private Osd osd;
    private Item item;
    /** The series of the episode, null for a film. */
    private Item series;
    private int season, episodeIndex = -1;
    private long startAt;
    private Session session;
    /** The timer is looked at every second while a film plays. */
    private final Runnable watch = new Runnable() {
        @Override
        public void run() {
            if (SleepTimer.due(SleepTimer.now())) {
                asleep();
                return;
            }
            view.postDelayed(this, 1000);
        }
    };
    private final Runnable save = new Runnable() {
        @Override
        public void run() {
            savePosition();
            view.postDelayed(this, SAVE_MS);
        }
    };

    static Intent film(Context c, Item film, long startMs) {
        return base(c, film, film, startMs);
    }

    static Intent episode(Context c, Item series, int season, List<Item> episodes, int index, long startMs) {
        Item e = episodes.get(index);
        int n = episodes.size();
        String[] ids = new String[n], names = new String[n], images = new String[n], exts = new String[n];
        int[] nums = new int[n];
        for (int i = 0; i < n; i++) {
            Item x = episodes.get(i);
            ids[i] = x.id;
            names[i] = x.name;
            images[i] = x.image;
            exts[i] = x.ext;
            nums[i] = x.num;
        }
        return base(c, e, series, startMs)
                .putExtra(EXTRA_SERIES, series.id).putExtra(EXTRA_SERIES_NAME, series.name)
                .putExtra(EXTRA_COVER, series.image)
                .putExtra(EXTRA_SEASON, season).putExtra(EXTRA_EPISODE_INDEX, index)
                .putExtra(EXTRA_EP_IDS, ids).putExtra(EXTRA_EP_NAMES, names).putExtra(EXTRA_EP_IMAGES, images)
                .putExtra(EXTRA_EP_EXTS, exts).putExtra(EXTRA_EP_NUMS, nums);
    }

    /** judged: what the parental code goes by, the film itself or the episode's series. */
    private static Intent base(Context c, Item i, Item judged, long startMs) {
        return new Intent(c, PlayerActivity.class)
                .putExtra(EXTRA_CATEGORY, judged.categoryId).putExtra(EXTRA_ADULT, judged.adult)
                .putExtra(EXTRA_START, startMs).putExtra(EXTRA_KIND, i.kind.name()).putExtra(EXTRA_ID, i.id)
                .putExtra(EXTRA_NAME, i.name).putExtra(EXTRA_IMAGE, i.image).putExtra(EXTRA_EXT, i.ext);
    }

    /** The season's episodes from the Intent (empty for a film). */
    private static List<Item> episodes(Intent in) {
        List<Item> out = new ArrayList<>();
        String[] ids = in.getStringArrayExtra(EXTRA_EP_IDS), names = in.getStringArrayExtra(EXTRA_EP_NAMES),
                images = in.getStringArrayExtra(EXTRA_EP_IMAGES), exts = in.getStringArrayExtra(EXTRA_EP_EXTS);
        int[] nums = in.getIntArrayExtra(EXTRA_EP_NUMS);
        if (ids == null || names == null || images == null || exts == null || nums == null) return out;
        int n = Math.min(Math.min(ids.length, names.length), Math.min(Math.min(images.length, exts.length), nums.length));
        for (int i = 0; i < n; i++) out.add(Item.episode(ids[i], names[i], images[i], exts[i], nums[i], "", 0));
        return out;
    }

    @Override
    @OptIn(markerClass = UnstableApi.class)
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_player);
        view = findViewById(R.id.player);
        error = findViewById(R.id.error);
        errorText = findViewById(R.id.error_text);
        toast = findViewById(R.id.toast);
        Account a = AccountStore.load(this);
        Intent in = getIntent();
        if (a == null || in.getStringExtra(EXTRA_ID) == null || in.getStringExtra(EXTRA_KIND) == null) {
            finish();
            return;
        }
        api = new Xtream(a);
        String category = in.getStringExtra(EXTRA_CATEGORY);
        boolean adult = in.getBooleanExtra(EXTRA_ADULT, false);
        String seriesId = in.getStringExtra(EXTRA_SERIES);
        if (seriesId != null) {
            series = Item.series(seriesId, text(in, EXTRA_SERIES_NAME), text(in, EXTRA_COVER), 0, category, adult);
        }
        season = in.getIntExtra(EXTRA_SEASON, 0);
        episodes.addAll(episodes(in));
        episodeIndex = state != null ? state.getInt(EXTRA_EPISODE_INDEX, -1) : in.getIntExtra(EXTRA_EPISODE_INDEX, -1);
        if (series != null && episodeIndex >= 0 && episodeIndex < episodes.size()) {
            // An episode: the one the season list says (after the next one started, the saved index).
            item = episodes.get(episodeIndex);
        } else {
            Item.Kind kind = Item.Kind.valueOf(in.getStringExtra(EXTRA_KIND));
            item = kind == Item.Kind.EPISODE
                    ? Item.episode(in.getStringExtra(EXTRA_ID), in.getStringExtra(EXTRA_NAME), in.getStringExtra(EXTRA_IMAGE),
                    in.getStringExtra(EXTRA_EXT), 0, "", 0)
                    : Item.movie(in.getStringExtra(EXTRA_ID), in.getStringExtra(EXTRA_NAME), in.getStringExtra(EXTRA_IMAGE),
                    in.getStringExtra(EXTRA_EXT), category, adult);
        }
        startAt = state != null ? state.getLong(EXTRA_START) : in.getLongExtra(EXTRA_START, 0);
        osd = new Osd(this, new Osd.Host() {
            @Override
            public boolean hasNext() {
                return series != null && episodeIndex >= 0 && episodeIndex + 1 < episodes.size();
            }

            @Override
            public void next() {
                if (hasNext()) nextEpisode();
            }

            @Override
            public String endLabel() {
                return getString(series == null ? R.string.sleep_end_film : R.string.sleep_end_episode);
            }

            @Override
            public boolean canPip() {
                return getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
            }

            @Override
            public void pip() {
                try {
                    enterPictureInPictureMode(new PictureInPictureParams.Builder()
                            .setAspectRatio(new Rational(16, 9)).build());
                } catch (IllegalStateException | IllegalArgumentException e) {
                    Notice.show(PlayerActivity.this, getString(R.string.osd_pip_none), false);
                }
            }
        });
        titles();
    }

    private static String text(Intent in, String extra) {
        String s = in.getStringExtra(extra);
        return s == null ? "" : s;
    }

    @Override
    Item subject() {
        return api == null ? null : series != null ? series : item;
    }

    /** The display's title: the film, or the series with the episode under it. */
    private void titles() {
        if (series == null) {
            osd.setTitle(item.title, "");
        } else {
            osd.setTitle(series.name, getString(R.string.osd_episode, season, Ui.episodeTitle(this, item)));
        }
        if (session != null) {
            session.title(series == null ? item.title : series.name, series == null ? "" : Ui.episodeTitle(this, item));
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, Configuration newConfig) {
        super.onPictureInPictureModeChanged(inPip, newConfig);
        if (inPip) osd.hide();
        else osd.show(true);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong(EXTRA_START, player != null ? player.getCurrentPosition() : startAt);
        out.putInt(EXTRA_EPISODE_INDEX, episodeIndex);
    }

    @Override
    void allowed() {
        if (series != null) remember();
        player = Players.build(this);
        view.setPlayer(player);
        Players.picture(view, this);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException e) {
                errorText.setText(Players.describe(PlayerActivity.this, e));
                error.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) error.setVisibility(View.GONE);
                if (state == Player.STATE_ENDED) ended();
            }

            @OptIn(markerClass = UnstableApi.class)
            @Override
            public void onTracksChanged(Tracks tracks) {
                Format f = player == null ? null : player.getVideoFormat();
                if (f != null) FrameRate.apply(PlayerActivity.this, f.frameRate);
            }

            @OptIn(markerClass = UnstableApi.class)
            @Override
            public void onRenderedFirstFrame() {
                Format f = player == null ? null : player.getVideoFormat();
                if (f != null) FrameRate.apply(PlayerActivity.this, f.frameRate);
            }
        });
        session = new Session(this, player, false, player::play, () -> {
            if (series != null && episodeIndex >= 0 && episodeIndex + 1 < episodes.size()) nextEpisode();
        }, null);
        titles();
        play(startAt);
        osd.attach(player);
        view.postDelayed(save, SAVE_MS);
        view.postDelayed(watch, 1000);
    }

    @Override
    protected void onStop() {
        super.onStop();
        view.removeCallbacks(save);
        view.removeCallbacks(watch);
        if (session != null) session.release();
        session = null;
        if (osd != null) osd.detach();
        if (player != null) {
            savePosition();
            startAt = player.getCurrentPosition();
            view.setPlayer(null);
            player.release();
            player = null;
        }
    }

    private void play(long at) {
        error.setVisibility(View.GONE);
        String url = series != null || item.kind == Item.Kind.EPISODE ? api.episodeUrl(item) : api.movieUrl(item);
        player.setMediaItem(new MediaItem.Builder().setUri(Uri.parse(url)).build(), Math.max(0, at));
        player.prepare();
    }

    private void savePosition() {
        if (player == null || item == null) return;
        long pos = player.getCurrentPosition(), dur = player.getDuration();
        if (pos <= 0) return;
        History h = History.get(this);
        if (h == null) return;
        h.position(item, pos, dur > 0 ? dur : 0, series == null ? null : series.id);
        if (series != null && dur > 0 && pos >= History.RESUME_MIN_MS && !History.worthResuming(pos, dur)) {
            h.episodeDone(series.id, item.id);
        }
    }

    /** The series remembers this episode, for Reprendre. */
    private void remember() {
        History h = History.get(this);
        if (h != null) h.episode(series, item, season);
    }

    private void ended() {
        History h = History.get(this);
        if (h != null) {
            h.finished(item);   // no Reprendre for it
            if (series != null) h.episodeDone(series.id, item.id);
        }
        if (SleepTimer.endReached()) {
            finish();
            return;
        }
        if (series == null || !Options.nextEpisode(this) || episodeIndex < 0 || episodeIndex + 1 >= episodes.size()) {
            finish();
            return;
        }
        nextEpisode();
    }

    /** The timer is over: the place is kept (onStop), and the box is free to go to sleep. */
    private void asleep() {
        android.widget.Toast.makeText(this, R.string.sleep_done, android.widget.Toast.LENGTH_LONG).show();
        finish();
    }

    /** The next episode of the season, at the end of one or from the display's button. */
    private void nextEpisode() {
        savePosition();
        episodeIndex++;
        Item next = episodes.get(episodeIndex);
        item = next;
        remember();
        toast.setText(getString(R.string.next_episode, Ui.episodeTitle(this, next)));
        toast.setVisibility(View.VISIBLE);
        toast.setAlpha(0f);
        toast.animate().alpha(1f).setDuration(250).start();
        toast.postDelayed(() -> toast.animate().alpha(0f).setDuration(400)
                .withEndAction(() -> toast.setVisibility(View.GONE)).start(), 4000);
        startAt = 0;
        play(0);
        titles();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && error.getVisibility() == View.VISIBLE) {
            int k = event.getKeyCode();
            if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) {
                error.setVisibility(View.GONE);
                if (player != null) player.prepare();
                return true;
            }
        }
        if (osd != null && error.getVisibility() != View.VISIBLE && osd.key(event)) return true;
        return super.dispatchKeyEvent(event);
    }
}
