package com.gathin.launchos.tv;

import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;

import androidx.media3.common.C;
import androidx.media3.common.Player;

/**
 * What is playing, told to Android (platform MediaSession): the remote's and a Bluetooth headset's play and pause
 * keys reach the player, and the box knows something plays. Holds the title only, never an address. It lives as long
 * as the player it follows. Main thread only.
 */
final class Session {
    private final MediaSession session;
    private final Player player;
    private final boolean live;
    private final Player.Listener listener = new Player.Listener() {
        @Override
        public void onEvents(Player p, Player.Events e) {
            if (e.containsAny(Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_POSITION_DISCONTINUITY, Player.EVENT_PLAY_WHEN_READY_CHANGED)) state();
            if (e.contains(Player.EVENT_TIMELINE_CHANGED)) metadata();
        }
    };
    private String title = "", sub = "";

    /** play: what "play" does (a live channel starts again from now). next, previous: null when there is none. */
    Session(Context c, Player player, boolean live, Runnable play, Runnable next, Runnable previous) {
        this.player = player;
        this.live = live;
        session = new MediaSession(c, "LaunchOS TV");
        session.setCallback(new MediaSession.Callback() {
            @Override
            public void onPlay() {
                play.run();
            }

            @Override
            public void onPause() {
                player.pause();
            }

            @Override
            public void onStop() {
                player.pause();
            }

            @Override
            public void onSeekTo(long pos) {
                if (!live) player.seekTo(pos);
            }

            @Override
            public void onFastForward() {
                if (!live) player.seekForward();
            }

            @Override
            public void onRewind() {
                if (!live) player.seekBack();
            }

            @Override
            public void onSkipToNext() {
                if (next != null) next.run();
            }

            @Override
            public void onSkipToPrevious() {
                if (previous != null) previous.run();
            }
        });
        player.addListener(listener);
        state();
        session.setActive(true);
    }

    void title(CharSequence title, CharSequence sub) {
        this.title = String.valueOf(title);
        this.sub = sub == null ? "" : String.valueOf(sub);
        metadata();
    }

    private void metadata() {
        long d = player.getDuration();
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, sub)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, live || d == C.TIME_UNSET ? -1 : d)
                .build());
    }

    private void state() {
        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                | PlaybackState.ACTION_STOP;
        if (!live) actions |= PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND;
        session.setPlaybackState(new PlaybackState.Builder().setActions(actions)
                .setState(of(player.getPlaybackState(), player.getPlayWhenReady()),
                        live ? PlaybackState.PLAYBACK_POSITION_UNKNOWN : player.getCurrentPosition(),
                        player.isPlaying() ? 1f : 0f).build());
    }

    /** The player's state as Android names it. Pure. */
    static int of(int state, boolean wanted) {
        switch (state) {
            case Player.STATE_BUFFERING:
                return wanted ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PAUSED;
            case Player.STATE_READY:
                return wanted ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED;
            default:
                return PlaybackState.STATE_STOPPED;
        }
    }

    void release() {
        player.removeListener(listener);
        session.setActive(false);
        session.release();
    }
}
