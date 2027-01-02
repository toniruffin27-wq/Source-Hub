package com.source.hub;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * Single notification helper for the Source ecosystem.
 * Channels: source_status (default), ecosystem_issues (high), playback (low).
 */
public final class EcoNotify {
    private EcoNotify() {}

    public static final String CHANNEL_STATUS = "source_status";
    public static final String CHANNEL_ISSUES = "ecosystem_issues";
    public static final String CHANNEL_PLAYBACK = "playback";

    public static final int KIND_STATUS = 0;
    public static final int KIND_ISSUE = 1;
    public static final int KIND_PLAYBACK = 2;

    public static final int ID_STATUS = 8100;
    public static final int ID_ISSUE = 8200;
    public static final int ID_PLAYBACK = 8300;

    public static String channelForKind(int kind) {
        if (kind == KIND_ISSUE) return CHANNEL_ISSUES;
        if (kind == KIND_PLAYBACK) return CHANNEL_PLAYBACK;
        return CHANNEL_STATUS;
    }

    public static String channelNameForKind(int kind) {
        if (kind == KIND_ISSUE) return "Ecosystem issues";
        if (kind == KIND_PLAYBACK) return "Playback";
        return "Source status";
    }

    public static int importanceForKind(int kind) {
        if (kind == KIND_ISSUE) return NotificationManager.IMPORTANCE_HIGH;
        if (kind == KIND_PLAYBACK) return NotificationManager.IMPORTANCE_LOW;
        return NotificationManager.IMPORTANCE_DEFAULT;
    }

    public static void ensureChannels(Context context) {
        if (context == null) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        ensure(manager, CHANNEL_STATUS, "Source status", "Status, start, and completion messages.",
                NotificationManager.IMPORTANCE_DEFAULT, Notification.VISIBILITY_PRIVATE);
        ensure(manager, CHANNEL_ISSUES, "Ecosystem issues", "New warnings, errors, and triaged issues.",
                NotificationManager.IMPORTANCE_HIGH, Notification.VISIBILITY_PUBLIC);
        ensure(manager, CHANNEL_PLAYBACK, "Playback", "Ongoing media playback controls.",
                NotificationManager.IMPORTANCE_LOW, Notification.VISIBILITY_PUBLIC);
    }

    private static void ensure(NotificationManager manager, String id, String name, String description,
                               int importance, int lockscreenVisibility) {
        NotificationChannel channel = new NotificationChannel(id, name, importance);
        channel.setDescription(description);
        channel.setLockscreenVisibility(lockscreenVisibility);
        manager.createNotificationChannel(channel);
    }

    public static boolean canPost(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= 33) {
            return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public static boolean notifyStatus(Context context, int id, String title, String text) {
        return post(context, KIND_STATUS, id, title, text, false);
    }

    public static boolean notifyIssue(Context context, int id, String title, String text) {
        return post(context, KIND_ISSUE, id, title, text, false);
    }

    public static boolean notifyPlayback(Context context, int id, String title, String text) {
        return post(context, KIND_PLAYBACK, id, title, text, true);
    }

    private static boolean post(Context context, int kind, int id, String title, String text, boolean ongoing) {
        if (context == null || !canPost(context)) return false;
        ensureChannels(context);
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return false;
        String channelId = channelForKind(kind);
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        Intent open = new Intent(context, NativeActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (kind == KIND_ISSUE) open.putExtra("openPage", 13);
        PendingIntent openPi = PendingIntent.getActivity(context, 0, open, flags);
        Notification.Builder builder = new Notification.Builder(context, channelId)
                .setSmallIcon(kind == KIND_ISSUE ? android.R.drawable.stat_notify_error : android.R.drawable.stat_notify_sync)
                .setContentTitle(sanitize(title, 80))
                .setContentText(sanitize(text, 180))
                .setStyle(new Notification.BigTextStyle().bigText(sanitize(text, 600)))
                .setContentIntent(openPi)
                .setAutoCancel(!ongoing)
                .setOngoing(ongoing)
                .setOnlyAlertOnce(ongoing)
                .setCategory(kind == KIND_ISSUE ? Notification.CATEGORY_ERROR : Notification.CATEGORY_STATUS);
        try {
            manager.notify(id, builder.build());
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    private static String sanitize(String value, int max) {
        String clean = EcosystemProtocol.redact(value == null ? "" : value).replaceAll("\\s+", " ").trim();
        if (clean.length() <= max) return clean;
        return clean.substring(0, Math.max(0, max - 3)) + "...";
    }
}
