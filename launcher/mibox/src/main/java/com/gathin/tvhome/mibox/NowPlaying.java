package com.gathin.tvhome.mibox;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * What is playing, in LaunchOS's own music player or, once the owner has allowed it in Android's "notification access",
 * in any app. That permission is the only way Android tells one app what another plays. Nothing of the notifications
 * is read or kept: they are counted, for the dot on the home screen.
 */
public final class NowPlaying extends NotificationListenerService {
    private static NowPlaying running;

    static final class Track {
        String title, artist;
        Bitmap art;
        boolean playing, own;
        MediaController other;

        void toggle(Context c) {
            if (own) MusicPlayer.get(c).toggle();
            else if (other != null) {
                if (playing) other.getTransportControls().pause();
                else other.getTransportControls().play();
            }
        }

        void next(Context c) {
            if (own) MusicPlayer.get(c).next();
            else if (other != null) other.getTransportControls().skipToNext();
        }
    }

    @Override
    public void onListenerConnected() {
        running = this;
    }

    @Override
    public void onListenerDisconnected() {
        running = null;
    }

    static boolean allowed(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(c.getPackageName() + "/");
    }

    /** How many notifications wait that can be dismissed; the permanent ones of the system do not count. */
    static int waiting() {
        NowPlaying s = running;
        if (s == null) return 0;
        int n = 0;
        try {
            StatusBarNotification[] all = s.getActiveNotifications();
            if (all != null) for (StatusBarNotification x : all) if (x.isClearable() && !x.getPackageName().equals(s.getPackageName())) n++;
        } catch (RuntimeException e) {
            Logs.failed("NowPlaying.waiting", e);
        }
        return n;
    }

    /** The track to show, or null when nothing has played lately. */
    static Track read(Context c) {
        MusicPlayer p = MusicPlayer.peek();
        if (p != null && p.track() != null) {
            Track t = new Track();
            t.own = true;
            t.title = p.track().title;
            t.artist = p.track().artist;
            t.playing = p.isPlaying();
            t.art = MusicCovers.get(c).peek(p.track());
            return t;
        }
        if (!allowed(c)) return null;
        try {
            MediaSessionManager m = c.getSystemService(MediaSessionManager.class);
            if (m == null) return null;
            for (MediaController k : m.getActiveSessions(new ComponentName(c, NowPlaying.class))) {
                MediaMetadata d = k.getMetadata();
                PlaybackState s = k.getPlaybackState();
                if (d == null || s == null) continue;
                CharSequence title = d.getDescription().getTitle();
                if (title == null || title.length() == 0) continue;
                Track t = new Track();
                t.title = title.toString();
                CharSequence artist = d.getDescription().getSubtitle();
                t.artist = artist == null ? "" : artist.toString();
                t.art = d.getDescription().getIconBitmap();
                t.playing = s.getState() == PlaybackState.STATE_PLAYING;
                t.other = k;
                return t;
            }
        } catch (RuntimeException e) {
            Logs.failed("NowPlaying.read", e);
        }
        return null;
    }
}
