package com.refind.app.util;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.refind.app.R;
import com.refind.app.data.model.AppNotification;
import com.refind.app.ui.MainActivity;
import com.refind.app.ui.report.ReportDetailActivity;

public class NotificationHelper {

    public static final String CHANNEL_ID = "refind_alerts";
    private static final String PREF_NOTIF = "refind_notif_prefs";
    private static final String KEY_SHOWN_PREFIX = "shown_";

    public static void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription(context.getString(R.string.notification_channel_desc));
            channel.enableLights(true);
            channel.enableVibration(true);
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static boolean isAlreadyShown(Context context, String notifId) {
        if (context == null || notifId == null) {
            return true;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREF_NOTIF, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_SHOWN_PREFIX + notifId, false);
    }

    public static void markAsShown(Context context, String notifId) {
        if (context == null || notifId == null) {
            return;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREF_NOTIF, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_SHOWN_PREFIX + notifId, true).apply();
    }

    @SuppressWarnings("MissingPermission")
    public static void showSystemNotification(Context context, AppNotification notification) {
        if (context == null || notification == null) {
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        Intent intent;
        if (notification.getRefId() != null && !notification.getRefId().isEmpty()) {
            intent = new Intent(context, ReportDetailActivity.class);
            intent.putExtra(Constants.EXTRA_REPORT_ID, notification.getRefId());
        } else {
            intent = new Intent(context, MainActivity.class);
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        int notificationId = notification.getId() != null
                ? Math.abs(notification.getId().hashCode())
                : (int) System.currentTimeMillis();

        PendingIntent pendingIntent = PendingIntent.getActivity(context, notificationId, intent, flags);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(notification.getTitle())
                .setContentText(notification.getBody())
                .setStyle(new NotificationCompat.BigTextStyle().bigText(notification.getBody()))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        try {
            manager.notify(notificationId, builder.build());
        } catch (SecurityException ignored) {
        }
    }
}
