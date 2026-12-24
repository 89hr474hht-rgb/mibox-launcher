package com.gathin.launchos.tv;

import android.app.Activity;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Two minutes before a programme (see {@link Reminders}). In this app, a card at the top of the screen with Regarder
 * and Plus tard, gone after a while; over another app, one line of text and a notification. Nothing is ever opened by
 * itself. A channel the parental code guards is not named: its reminder is dropped in silence.
 */
public final class ReminderReceiver extends BroadcastReceiver {
    static final String ACTION_RING = "com.gathin.launchos.tv.RING";
    private static final String CHANNEL = "reminders";
    private static final long CARD_MS = 20_000;

    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        long now = System.currentTimeMillis() / 1000;
        Reminders all = Reminders.get(c);
        if (all == null) return;
        if (!ACTION_RING.equals(action)) {
            // The box restarted, the app was updated or the clock was set: alarms do not outlive that.
            all.arm(now);
            return;
        }
        Uri data = intent.getData();
        Reminders.Reminder r = data == null ? null : all.take(data.getSchemeSpecificPart(), now);
        if (r == null || Access.of(c).guarded(r.channel) || Access.of(c).remembered(r.channel) == null) return;
        Activity front = App.front();
        if (front != null) card(front, r);
        else outside(c, r);
    }

    private static String text(Context c, Reminders.Reminder r) {
        return c.getString(R.string.reminder_text, LivePage.display(c, r.channel), Players.clock(r.start));
    }

    private static void card(Activity a, Reminders.Reminder r) {
        Dialog d = GroupOptions.dialog(a, R.layout.dialog_reminder);
        ((TextView) d.findViewById(R.id.reminder_title)).setText(r.title);
        ((TextView) d.findViewById(R.id.reminder_text)).setText(text(a, r));
        d.findViewById(R.id.reminder_watch).setOnClickListener(v -> {
            d.dismiss();
            a.startActivity(open(a, r));
        });
        View later = d.findViewById(R.id.reminder_later);
        later.setOnClickListener(v -> d.dismiss());
        WindowManager.LayoutParams lp = d.getWindow().getAttributes();
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = a.getResources().getDimensionPixelSize(R.dimen.lo_page_y);
        lp.dimAmount = 0f;
        d.getWindow().setAttributes(lp);
        d.show();
        // Plus tard has the focus: an OK meant for the film under the card changes nothing.
        later.requestFocus();
        Runnable away = () -> {
            if (d.isShowing() && !a.isDestroyed()) d.dismiss();
        };
        View root = d.getWindow().getDecorView();
        root.postDelayed(away, CARD_MS);
        d.setOnDismissListener(x -> root.removeCallbacks(away));
    }

    private static Intent open(Context c, Reminders.Reminder r) {
        return OpenActivity.live(c, r.channel.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private static void outside(Context c, Reminders.Reminder r) {
        Toast.makeText(c, r.title + "\n" + text(c, r), Toast.LENGTH_LONG).show();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, c.getString(R.string.reminder_channel),
                NotificationManager.IMPORTANCE_DEFAULT));
        int id = r.id().hashCode();
        PendingIntent watch = PendingIntent.getActivity(c, id, open(c, r),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        nm.notify(id, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_bell)
                .setContentTitle(r.title).setContentText(text(c, r)).setContentIntent(watch).setAutoCancel(true)
                .setTimeoutAfter(Math.max(60_000, (r.start + 600) * 1000 - System.currentTimeMillis())).build());
    }
}
