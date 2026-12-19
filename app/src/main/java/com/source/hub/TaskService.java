package com.source.hub;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

public class TaskService extends Service {
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, final int startId) {
        new Thread(() -> {
            try {
                String status = HubJobs.runNext(TaskService.this);
                while ("done".equals(status) || "stuck".equals(status)) {
                    if (HubJobs.load(TaskService.this).length() == 0) break;
                    boolean more = false;
                    org.json.JSONArray tasks = HubJobs.load(TaskService.this);
                    for (int i = 0; i < tasks.length(); i++) {
                        org.json.JSONObject task = tasks.optJSONObject(i);
                        if (task != null && "queued".equals(task.optString("status"))) more = true;
                    }
                    if (!more) break;
                    status = HubJobs.runNext(TaskService.this);
                }
            } catch (Exception ignored) {
            }
            stopSelf(startId);
        }).start();
        return START_NOT_STICKY;
    }
}
