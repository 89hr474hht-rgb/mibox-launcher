package com.gathin.launchos.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.Toast;

/**
 * The way in for the home screen (Reprendre, search) and for a reminder: {@link #ACTION} with a kind and an id, as
 * {@link VisionProvider} gives them. Any app can send it, so it opens nothing by itself: it finds the item in the
 * lists, asks {@link Access} like every screen, and hands it to the screen that checks again before it plays. It
 * shows only the app's black screen while the lists are read from the box.
 */
public final class OpenActivity extends Activity {
    static final String ACTION = "com.gathin.launchos.tv.OPEN";
    static final String EXTRA_KIND = "kind", EXTRA_ID = "id";
    static final String LIVE = "live", MOVIE = "movie", SERIES = "series", EPISODE = "episode", RESUME = "resume";

    static Intent live(Context c, String channelId) {
        return new Intent(c, OpenActivity.class).setAction(ACTION).putExtra(EXTRA_KIND, LIVE).putExtra(EXTRA_ID, channelId);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Account a = AccountStore.load(this);
        String kind = extra(EXTRA_KIND), id = extra(EXTRA_ID);
        if (a == null) {
            // No account yet: the app's own first screen.
            leave(new Intent(this, MainActivity.class));
            return;
        }
        Library.forAccount(AccountStore.version());
        Xtream api = new Xtream(a);
        switch (kind) {
            case LIVE:
                // The main screen waits for the list by itself, and plays the channel in it.
                leave(id.isEmpty() ? null : MainActivity.play(this, id));
                break;
            case MOVIE:
            case EPISODE:
            case RESUME:
                History h = History.get(this);
                History.Entry e = h == null ? null : kind.equals(RESUME) ? h.lastStopped()
                        : h.resumeEntry(kind.equals(MOVIE) ? Item.Kind.MOVIE : Item.Kind.EPISODE, id);
                if (e != null) resume(api, e);
                else if (kind.equals(MOVIE)) film(api, id);
                else leave(null);
                break;
            case SERIES:
                series(api, id, false);
                break;
            default:
                leave(null);
        }
    }

    private String extra(String name) {
        try {
            String s = getIntent().getStringExtra(name);
            return s == null || s.length() > 64 ? "" : s;
        } catch (RuntimeException e) {
            return "";   // extras another app made badly
        }
    }

    /** Straight to the player, where it was stopped. */
    private void resume(Xtream api, History.Entry e) {
        if (e.extra.isEmpty()) {
            Library.of(Xtream.Section.MOVIES).load(api, () -> {
                Item film = Access.of(this).remembered(e.film());
                leave(film == null ? null : PlayerActivity.film(this, film, e.position));
            });
        } else {
            series(api, e.extra, true);
        }
    }

    private void film(Xtream api, String id) {
        Library.of(Xtream.Section.MOVIES).load(api, () -> {
            Item film = Access.of(this).find(Xtream.Section.MOVIES, id);
            leave(film == null ? null : MovieActivity.intent(this, film));
        });
    }

    /** play: the episode it was left at starts (the series' sheet knows its seasons). */
    private void series(Xtream api, String id, boolean play) {
        Library.of(Xtream.Section.SERIES).load(api, () -> {
            Item s = Access.of(this).find(Xtream.Section.SERIES, id);
            leave(s == null ? null : SeriesActivity.intent(this, s, play));
        });
    }

    /**
     * This screen has a task of its own, gone with it, and what it opens joins the app's. Android compares neither
     * extras nor anything else we use to tell two titles apart: without an address of its own, a second title asked
     * for would only bring back the first.
     */
    private static Intent own(Intent to) {
        return to.setData(Uri.fromParts("launchos-tv", Long.toString(SystemClock.elapsedRealtimeNanos()), null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private void leave(Intent to) {
        if (isFinishing() || isDestroyed()) return;
        if (to == null) Toast.makeText(this, R.string.open_none, Toast.LENGTH_LONG).show();
        else startActivity(own(to));
        finish();
        overridePendingTransition(0, 0);
    }
}
