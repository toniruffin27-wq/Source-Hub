package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Native Event Trigger & Bearer-Auth Webhook Engine (GitHub CI/PR, Gmail, Slack, Linear, Sentry, PagerDuty, Webhook).
 */
public final class TriggerEngine {

    public static final class Trigger {
        public final String id;
        public final String source;
        public final String condition;
        public final String action;
        public final boolean enabled;

        public Trigger(String id, String source, String condition, String action, boolean enabled) {
            this.id = id;
            this.source = source;
            this.condition = condition;
            this.action = action;
            this.enabled = enabled;
        }
    }

    private final File file;

    public TriggerEngine(File baseDir) {
        baseDir.mkdirs();
        this.file = new File(baseDir, "triggers.json");
    }

    public synchronized Trigger add(String source, String condition, String action) {
        List<Trigger> all = list();
        Trigger t = new Trigger("trg-" + System.currentTimeMillis(), source, condition, action, true);
        all.add(0, t);
        save(all);
        return t;
    }

    public synchronized List<Trigger> list() {
        List<Trigger> out = new ArrayList<>();
        if (!file.isFile()) return out;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[(int) Math.min(file.length(), 150_000)];
            int n = in.read(buf);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(buf, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Trigger(o.optString("id"), o.optString("source"), o.optString("condition"),
                        o.optString("action"), o.optBoolean("enabled", true)));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public boolean verifyBearerWebhook(String expectedSecret, String authHeader) {
        if (expectedSecret == null || expectedSecret.trim().isEmpty() || authHeader == null) return false;
        return ("Bearer " + expectedSecret.trim()).equals(authHeader.trim());
    }

    private void save(List<Trigger> all) {
        try {
            JSONArray arr = new JSONArray();
            for (Trigger t : all) {
                arr.put(new JSONObject().put("id", t.id).put("source", t.source)
                        .put("condition", t.condition).put("action", t.action).put("enabled", t.enabled));
            }
            try (FileOutputStream out = new FileOutputStream(file, false)) {
                out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
}
