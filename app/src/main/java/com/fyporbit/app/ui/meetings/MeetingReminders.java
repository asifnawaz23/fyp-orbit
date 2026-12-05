package com.fyporbit.app.ui.meetings;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.fyporbit.app.R;
import com.fyporbit.app.data.model.Meeting;

/**
 * Local meeting reminders: an alarm 15 minutes before the start shows a notification on this phone.
 * (Push notifications for everyone need a hosted server / FCM: pending.)
 */
public final class MeetingReminders {

    static final String CHANNEL = "meetings";
    static final long LEAD_MILLIS = 15 * 60_000L;
    private static final String EXTRA_TITLE = "title";
    private static final String EXTRA_ID = "id";

    private MeetingReminders() {
    }

    /** @return the reminder time, or 0 when the meeting is too close or already started. */
    public static long schedule(Context c, Meeting m) {
        long at = m.getStartsAtMillis() - LEAD_MILLIS;
        if (at <= System.currentTimeMillis()) return 0L;
        Intent i = new Intent(c, Receiver.class)
                .putExtra(EXTRA_TITLE, m.getTitle())
                .putExtra(EXTRA_ID, m.getId().hashCode());
        PendingIntent pi = PendingIntent.getBroadcast(c, m.getId().hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return 0L;
        am.set(AlarmManager.RTC_WAKEUP, at, pi);   // inexact is fine for a 15-minute heads-up
        return at;
    }

    static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm != null && nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(new NotificationChannel(CHANNEL,
                        c.getString(R.string.channel_meetings), NotificationManager.IMPORTANCE_DEFAULT));
            }
        }
    }

    /** Fires at reminder time and shows the notification. */
    public static class Receiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            ensureChannel(context);
            NotificationManagerCompat nm = NotificationManagerCompat.from(context);
            if (!nm.areNotificationsEnabled()) return;
            String title = intent.getStringExtra(EXTRA_TITLE);
            try {
                nm.notify(intent.getIntExtra(EXTRA_ID, 1), new NotificationCompat.Builder(context, CHANNEL)
                        .setSmallIcon(R.drawable.ic_tile_meeting)
                        .setContentTitle(context.getString(R.string.reminder_title))
                        .setContentText(context.getString(R.string.reminder_text, title))
                        .setAutoCancel(true)
                        .build());
            } catch (SecurityException ignored) {
                // notification permission was revoked
            }
        }
    }
}
