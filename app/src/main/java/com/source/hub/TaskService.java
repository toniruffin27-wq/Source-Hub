package com.source.hub;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import org.json.JSONArray;
import org.json.JSONObject;

public class TaskService extends Service {
    private static final String CHANNEL = "sourcehub-queue";
    private static int running;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, final int startId) {
        Notification note = note();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(41, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(41, note);
        }
        synchronized (TaskService.class) {
            running++;
        }
        new Thread(() -> {
            try {
                String status = HubJobs.runNext(TaskService.this);
                while ("done".equals(status) || "stuck".equals(status)) {
                    JSONArray tasks = HubJobs.load(TaskService.this);
                    boolean more = false;
                    for (int i = 0; i < tasks.length(); i++) {
                        JSONObject task = tasks.optJSONObject(i);
                        if (task != null && "queued".equals(task.optString("status"))) more = true;
                    }
                    if (!more) break;
                    status = HubJobs.runNext(TaskService.this);
                }
            } catch (Exception ignored) {
            }
            int left;
            synchronized (TaskService.class) {
                running--;
                left = running;
            }
            if (left <= 0) {
                stopForeground(true);
                stopSelf(startId);
            }
        }).start();
        return START_NOT_STICKY;
    }

    private Notification note() {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && manager != null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Source Hub queue", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Shows while a saved Source Hub task is running.");
            manager.createNotificationChannel(channel);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return builder
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("Source Hub queue")
                .setContentText("A saved task is running. Done only appears in the task list after it finishes.")
                .setOngoing(true)
                .build();
    }
}
