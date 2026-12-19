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
 * Cross-Bot Thread Holding:
 * Maintains unified, persistent conversation threads and active work state across
 * SEVZ, SourceBots, Great Source AI, and SourceHub so context is never lost across switches.
 */
public final class CrossBotThreadStore {
    private final File file;

    public static final class Entry {
        public final String botId;
        public final String role;
        public final String text;
        public final long ts;

        public Entry(String botId, String role, String text, long ts) {
            this.botId = botId;
            this.role = role;
            this.text = text;
            this.ts = ts;
        }
    }

    public CrossBotThreadStore(File baseDir) {
        baseDir.mkdirs();
        this.file = new File(baseDir, "cross-bot-threads.json");
    }

    public synchronized void appendMessage(String botId, String role, String text) {
        if (botId == null || botId.isEmpty() || text == null || text.isEmpty()) return;
        JSONObject root = loadRoot();
        JSONArray arr = root.optJSONArray(botId);
        if (arr == null) arr = new JSONArray();
        try {
            arr.put(new JSONObject()
                    .put("role", role == null ? "event" : role)
                    .put("text", text)
                    .put("ts", System.currentTimeMillis()));
            while (arr.length() > 150) {
                arr.remove(0);
            }
            root.put(botId, arr);
            saveRoot(root);
        } catch (Exception ignored) {}
    }

    public synchronized void setActiveWorkState(String botId, String state) {
        JSONObject root = loadRoot();
        try {
            JSONObject states = root.optJSONObject("_states");
            if (states == null) states = new JSONObject();
            states.put(botId, state == null ? "" : state);
            root.put("_states", states);
            saveRoot(root);
        } catch (Exception ignored) {}
    }

    public synchronized String getActiveWorkState(String botId) {
        JSONObject states = loadRoot().optJSONObject("_states");
        return states == null ? "Idle" : states.optString(botId, "Idle");
    }

    public synchronized List<Entry> getThread(String botId) {
        List<Entry> out = new ArrayList<>();
        JSONArray arr = loadRoot().optJSONArray(botId);
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) {
                out.add(new Entry(botId, o.optString("role", ""), o.optString("text", ""), o.optLong("ts", 0)));
            }
        }
        return out;
    }

    public synchronized List<Entry> getAllRecent(int limit) {
        List<Entry> all = new ArrayList<>();
        JSONObject root = loadRoot();
        JSONArray names = root.names();
        if (names != null) {
            for (int i = 0; i < names.length(); i++) {
                String k = names.optString(i);
                if ("_states".equals(k)) continue;
                all.addAll(getThread(k));
            }
        }
        all.sort((a, b) -> Long.compare(b.ts, a.ts));
        if (all.size() > limit) return new ArrayList<>(all.subList(0, limit));
        return all;
    }

    private JSONObject loadRoot() {
        if (!file.isFile()) return new JSONObject();
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[(int) Math.min(file.length(), 400_000)];
            int n = in.read(buf);
            if (n <= 0) return new JSONObject();
            return new JSONObject(new String(buf, 0, n, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private void saveRoot(JSONObject root) {
        try (FileOutputStream out = new FileOutputStream(file, false)) {
            out.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }
}
