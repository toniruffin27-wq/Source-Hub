package com.source.hub;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/**
 * Background / Cross-App Live Voice Call Foreground Service:
 * Keeps Android 16 microphone capture (OfflineAsr), LiveReasoningEngine streaming,
 * and VoiceEngine TTS running seamlessly when Kate switches to any other app on her Tab S11.
 * Provides an ongoing notification with Mute/Unmute and End Call actions synced with NativeActivity.
 */
public final class LiveCallService extends Service {
    public static final String CHANNEL_ID = "sourcehub-live-call";
    public static final int NOTIFICATION_ID = 77;
    public static final String ACTION_START = "com.source.hub.LIVE_CALL_START";
    public static final String ACTION_UPDATE = "com.source.hub.LIVE_CALL_UPDATE";
    public static final String ACTION_TOGGLE_MUTE = "com.source.hub.LIVE_CALL_TOGGLE_MUTE";
    public static final String ACTION_END_CALL = "com.source.hub.LIVE_CALL_END";
    public static final String EXTRA_BOT_NAME = "bot_name";
    public static final String EXTRA_MUTED = "muted";

    public interface CallControlCallback {
        void onNotificationToggleMute();
        void onNotificationEndCall();
    }

    private static volatile CallControlCallback activeCallback;
    private static volatile boolean serviceRunning = false;
    private static volatile boolean currentMuted = false;
    private static volatile String currentBotName = "Eve";

    public static void setCallback(CallControlCallback cb) {
        activeCallback = cb;
    }

    public static boolean isCallServiceRunning() {
        return serviceRunning;
    }

    public static boolean isCurrentlyMuted() {
        return currentMuted;
    }

    public static void startCallForeground(Context ctx, String botName, boolean muted) {
        if (ctx == null) return;
        Intent i = new Intent(ctx, LiveCallService.class);
        i.setAction(ACTION_START);
        i.putExtra(EXTRA_BOT_NAME, botName == null ? "Eve" : botName);
        i.putExtra(EXTRA_MUTED, muted);
        try {
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Throwable ignored) {}
    }

    public static void updateCallState(Context ctx, String botName, boolean muted) {
        if (ctx == null || !serviceRunning) return;
        Intent i = new Intent(ctx, LiveCallService.class);
        i.setAction(ACTION_UPDATE);
        i.putExtra(EXTRA_BOT_NAME, botName == null ? "Eve" : botName);
        i.putExtra(EXTRA_MUTED, muted);
        try { ctx.startService(i); } catch (Throwable ignored) {}
    }

    public static void stopCallForeground(Context ctx) {
        serviceRunning = false;
        currentMuted = false;
        if (ctx == null) return;
        try { ctx.stopService(new Intent(ctx, LiveCallService.class)); } catch (Throwable ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;
        if (ACTION_TOGGLE_MUTE.equals(action)) {
            currentMuted = !currentMuted;
            CallControlCallback cb = activeCallback;
            if (cb != null) cb.onNotificationToggleMute();
            postForegroundNotification();
            return START_STICKY;
        }
        if (ACTION_END_CALL.equals(action)) {
            CallControlCallback cb = activeCallback;
            if (cb != null) cb.onNotificationEndCall();
            serviceRunning = false;
            currentMuted = false;
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (intent != null) {
            String bn = intent.getStringExtra(EXTRA_BOT_NAME);
            if (bn != null && !bn.trim().isEmpty()) currentBotName = bn.trim();
            currentMuted = intent.getBooleanExtra(EXTRA_MUTED, false);
        }
        serviceRunning = true;
        postForegroundNotification();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        serviceRunning = false;
        super.onDestroy();
    }

    private void postForegroundNotification() {
        Notification note = buildNotification();
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(NOTIFICATION_ID, note,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE | ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIFICATION_ID, note);
        }
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "SourceHub Live Voice Call", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Keeps live voice calls running seamlessly while you use other apps.");
            nm.createNotificationChannel(ch);
        }

        int piFlags = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_UPDATE_CURRENT;
        Intent openIntent = new Intent(this, NativeActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(this, 1, openIntent, piFlags);

        Intent muteIntent = new Intent(this, LiveCallService.class).setAction(ACTION_TOGGLE_MUTE);
        PendingIntent mutePi = PendingIntent.getService(this, 2, muteIntent, piFlags);

        Intent endIntent = new Intent(this, LiveCallService.class).setAction(ACTION_END_CALL);
        PendingIntent endPi = PendingIntent.getService(this, 3, endIntent, piFlags);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("Live Call with " + currentBotName)
                .setContentText(currentMuted ? "Microphone muted — tap Unmute or return to SourceHub" : "Listening in background — transcript syncing to chat")
                .setContentIntent(openPi)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_lock_silent_mode, currentMuted ? "Unmute" : "Mute", mutePi)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "End Call", endPi)
                .build();
    }
}
