package com.yourname.birdnear.background;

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
import androidx.core.content.ContextCompat;

import com.yourname.birdnear.R;
import com.yourname.birdnear.ui.MainActivity;

/** Notifications. Android sorts them into "channels", which the user can turn off one by one. */
public final class Alerts {

    public static final String NEARBY_CHANNEL = "nearby";
    public static final String LISTENING_CHANNEL = "listening";

    /** The same bird is announced once a day at most. */
    private static final long QUIET = 24L * 60 * 60 * 1000;

    private Alerts() {
    }

    public static void createChannels(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(NEARBY_CHANNEL,
                context.getString(R.string.channel_nearby), NotificationManager.IMPORTANCE_DEFAULT));
        manager.createNotificationChannel(new NotificationChannel(LISTENING_CHANNEL,
                context.getString(R.string.channel_listening), NotificationManager.IMPORTANCE_LOW));
    }

    /** Tells the user about a bird, unless it was told a short while ago. */
    public static void birdNearby(Context context, String speciesCode, String name, String text) {
        SharedPreferences told = context.getSharedPreferences("alerts_told", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (now - told.getLong(speciesCode, 0) < QUIET) {
            return;
        }
        told.edit().putLong(speciesCode, now).apply();
        show(context, NEARBY_CHANNEL, speciesCode.hashCode(),
                context.getString(R.string.alert_title, name), text, speciesCode);
    }

    /** Shows a notification that opens the bird's page when tapped. */
    public static void show(Context context, String channel, int id, String title, String text,
            String speciesCode) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        Intent open = new Intent(context, MainActivity.class)
                .putExtra(MainActivity.EXTRA_SPECIES_CODE, speciesCode)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        context.getSystemService(NotificationManager.class).notify(id,
                new NotificationCompat.Builder(context, channel)
                        .setSmallIcon(R.drawable.ic_mic)
                        .setContentTitle(title)
                        .setContentText(text)
                        .setContentIntent(PendingIntent.getActivity(context, id, open,
                                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                        .setAutoCancel(true)
                        .build());
    }
}
