package com.source.hub;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Native Android Background Routine Scheduler (AlarmManager + BOOT_COMPLETED persistence).
 */
public final class RoutineScheduler {

    public static final String ACTION_RUN_ROUTINE = "com.source.hub.ACTION_RUN_ROUTINE";

    public static final class Routine {
        public final String id;
        public final String name;
        public final int intervalMinutes;
        public final String command;
        public final boolean enabled;

        public Routine(String id, String name, int intervalMinutes, String command, boolean enabled) {
            this.id = id;
            this.name = name;
            this.intervalMinutes = Math.max(5, intervalMinutes);
            this.command = command;
            this.enabled = enabled;
        }
    }

    private final File file;

    public RoutineScheduler(File baseDir) {
        baseDir.mkdirs();
        this.file = new File(baseDir, "routines.json");
    }

    public synchronized Routine addRoutine(String name, int intervalMinutes, String command) {
        List<Routine> all = list();
        Routine r = new Routine("rtn-" + System.currentTimeMillis(), name, intervalMinutes, command, true);
        all.add(0, r);
        save(all);
        return r;
    }

    public synchronized boolean deleteRoutine(String id) {
        List<Routine> all = list();
        boolean removed = all.removeIf(r -> r.id.equals(id));
        if (removed) save(all);
        return removed;
    }

    public synchronized List<Routine> list() {
        List<Routine> out = new ArrayList<>();
        if (!file.isFile()) return out;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[(int) Math.min(file.length(), 150_000)];
            int n = in.read(buf);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(buf, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Routine(o.optString("id"), o.optString("name"),
                        o.optInt("intervalMinutes", 60), o.optString("command"), o.optBoolean("enabled", true)));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public void scheduleAll(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (Routine r : list()) {
            if (!r.enabled) continue;
            Intent i = new Intent(ctx, RoutineAlarmReceiver.class)
                    .setAction(ACTION_RUN_ROUTINE)
                    .putExtra("routine_id", r.id)
                    .putExtra("routine_name", r.name)
                    .putExtra("routine_cmd", r.command);
            PendingIntent pi = PendingIntent.getBroadcast(
                    ctx, r.id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            long intervalMs = r.intervalMinutes * 60_000L;
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + intervalMs, intervalMs, pi);
        }
    }

    private void save(List<Routine> all) {
        try {
            JSONArray arr = new JSONArray();
            for (Routine r : all) {
                arr.put(new JSONObject().put("id", r.id).put("name", r.name)
                        .put("intervalMinutes", r.intervalMinutes).put("command", r.command).put("enabled", r.enabled));
            }
            try (FileOutputStream out = new FileOutputStream(file, false)) {
                out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
}
