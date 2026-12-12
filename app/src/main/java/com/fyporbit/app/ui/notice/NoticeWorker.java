package com.fyporbit.app.ui.notice;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.data.model.Notice;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Free background notifications (no server, no paid plan): every 15 minutes Android wakes this
 * worker, it reads new unread notices for the signed-in user and shows them as phone notifications.
 */
public class NoticeWorker extends Worker {

    static final String CHANNEL = "updates";
    private static final String WORK = "orbit-notices";

    public NoticeWorker(@NonNull Context c, @NonNull WorkerParameters p) {
        super(c, p);
    }

    /** Call after sign-in; safe to call repeatedly. */
    public static void schedule(Context c) {
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP,
                new PeriodicWorkRequest.Builder(NoticeWorker.class, 15, TimeUnit.MINUTES).build());
    }

    public static void cancel(Context c) {
        WorkManager.getInstance(c).cancelUniqueWork(WORK);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context c = getApplicationContext();
        String uid = ServiceLocator.get(c).authRepository().currentUid();
        if (uid == null) return Result.success();
        SharedPreferences prefs = c.getSharedPreferences("notices", Context.MODE_PRIVATE);
        long after = prefs.getLong("shown_" + uid, System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1));
        CountDownLatch latch = new CountDownLatch(1);
        final List<Notice>[] found = new List[1];
        ServiceLocator.get(c).noticeRepository().fetchUnread(uid, after, new Callback<List<Notice>>() {
            @Override
            public void onSuccess(List<Notice> value) {
                found[0] = value;
                latch.countDown();
            }

            @Override
            public void onError(AppError error) {
                latch.countDown();
            }
        });
        try {
            if (!latch.await(30, TimeUnit.SECONDS)) return Result.retry();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.retry();
        }
        if (found[0] == null) return Result.retry();
        long newest = after;
        for (Notice n : found[0]) {
            show(c, n);
            newest = Math.max(newest, n.createdAtMillis);
        }
        prefs.edit().putLong("shown_" + uid, newest).apply();
        return Result.success();
    }

    static void show(Context c, Notice n) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,
                    c.getString(R.string.notice_channel), NotificationManager.IMPORTANCE_DEFAULT));
        }
        Intent open = new Intent(c, NoticesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(c, n.id.hashCode(), open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            NotificationManagerCompat.from(c).notify(n.id.hashCode(), new NotificationCompat.Builder(c, CHANNEL)
                    .setSmallIcon(R.drawable.ic_logo)
                    .setContentTitle(n.title)
                    .setContentText(n.body)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(n.body))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build());
        } catch (SecurityException ignored) {
            // notifications switched off for the app: the Updates screen still lists it
        }
    }
}
