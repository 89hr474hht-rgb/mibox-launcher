package com.gathin.launchos.tv;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The programmes to be reminded of, two minutes before they start: kept on the box for this account, one alarm each
 * ({@link ReminderReceiver} rings, and sets the alarms again after a restart). Kept with a title and a channel id,
 * never an address. Main thread only.
 */
final class Reminders {
    static final long BEFORE_SEC = 120;
    private static final int MAX = 50;
    private static final String PREFS = "reminders";
    private static final String TITLE = "title", CHANNEL = "channel", NAME = "name", START = "start", END = "end",
            CATEGORY = "cat", ADULT = "adult";

    /** One reminder: enough to judge, name and play the channel before any list is read. */
    static final class Reminder {
        final Item channel;
        final String title;
        final long start, end;

        Reminder(Item channel, String title, long start, long end) {
            this.channel = channel;
            this.title = title;
            this.start = start;
            this.end = end;
        }

        long ringsAt() {
            return start - BEFORE_SEC;
        }

        String id() {
            return channel.id + "|" + start;
        }

        JSONObject json() throws JSONException {
            return new JSONObject().put(TITLE, title).put(CHANNEL, channel.id).put(NAME, channel.name)
                    .put(START, start).put(END, end).put(CATEGORY, channel.categoryId).put(ADULT, channel.adult);
        }

        /** Null when it cannot be read. Pure. */
        static Reminder of(String json) {
            try {
                JSONObject o = new JSONObject(json);
                String id = o.optString(CHANNEL);
                if (id.isEmpty() || o.optLong(START) <= 0) return null;
                return new Reminder(Item.live(id, o.optString(NAME), "", 0, o.optString(CATEGORY), o.optBoolean(ADULT)),
                        o.optString(TITLE), o.optLong(START), o.optLong(END));
            } catch (JSONException e) {
                return null;
            }
        }
    }

    private final Context c;
    private final SharedPreferences prefs;
    private final String account;

    private Reminders(Context c, String account) {
        this.c = c.getApplicationContext();
        this.account = account;
        prefs = this.c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Null when no account is saved. */
    static Reminders get(Context c) {
        Account a = AccountStore.load(c);
        return a == null ? null : new Reminders(c, AccountStore.key(a));
    }

    /** Every reminder, for every account, with its alarm (the account was deleted). */
    static void forgetAll(Context c) {
        Reminders r = new Reminders(c, "");
        for (Map.Entry<String, ?> e : r.prefs.getAll().entrySet()) {
            int bar = e.getKey().indexOf('|');
            if (bar >= 0) r.cancel(e.getKey().substring(bar + 1));
        }
        r.prefs.edit().clear().apply();
    }

    boolean has(String channelId, long start) {
        return prefs.contains(account + "|" + channelId + "|" + start);
    }

    /** False when it is too late to be reminded, or there are too many already. */
    boolean add(Item channel, Epg.Programme p, long nowSec) {
        if (!worth(p.start, nowSec) || all().size() >= MAX) return false;
        Reminder r = new Reminder(channel, p.title, p.start, p.end);
        try {
            prefs.edit().putString(account + "|" + r.id(), r.json().toString()).apply();
        } catch (JSONException e) {
            return false;
        }
        alarm(r);
        return true;
    }

    /** A programme that has not started: one about to start is reminded of at once. Pure. */
    static boolean worth(long start, long nowSec) {
        return start > nowSec;
    }

    void remove(String channelId, long start) {
        String id = channelId + "|" + start;
        prefs.edit().remove(account + "|" + id).apply();
        cancel(id);
    }

    /** This account's reminders, the next one first. */
    List<Reminder> all() {
        List<Reminder> out = new ArrayList<>();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            if (!e.getKey().startsWith(account + "|") || !(e.getValue() instanceof String)) continue;
            Reminder r = Reminder.of((String) e.getValue());
            if (r != null) out.add(r);
        }
        out.sort((x, y) -> Long.compare(x.start, y.start));
        return out;
    }

    /** After the box restarted or the app was updated: the alarms are set again, and what is over is forgotten. */
    void arm(long nowSec) {
        for (Reminder r : all()) {
            if (r.start <= nowSec) remove(r.channel.id, r.start);
            else alarm(r);
        }
    }

    /** The reminder an alarm rings for, taken off the list; null when it is gone, or the programme long started. */
    Reminder take(String id, long nowSec) {
        Reminder r = Reminder.of(prefs.getString(account + "|" + id, ""));
        prefs.edit().remove(account + "|" + id).apply();
        return r == null || late(r, nowSec) ? null : r;
    }

    /** The box was off, or asleep: ten minutes into the programme a reminder is no use any more. Pure. */
    static boolean late(Reminder r, long nowSec) {
        return nowSec > Math.min(r.end, r.start + 600);
    }

    // ---- alarms ----

    private AlarmManager alarms() {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    /** The id goes in the address of the intent, which tells one alarm from another. */
    private PendingIntent ring(String id) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(ReminderReceiver.ACTION_RING)
                .setData(new Uri.Builder().scheme("rappel").opaquePart(id).build());
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @SuppressLint("ScheduleExactAlarm") // asked first; without it the alarm may ring a little late
    private void alarm(Reminder r) {
        AlarmManager am = alarms();
        long at = r.ringsAt() * 1000;
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring(r.id()));
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring(r.id()));
        }
    }

    private void cancel(String id) {
        alarms().cancel(ring(id));
    }
}
