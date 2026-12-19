package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Single-item Long-Term Memory CRUD (search, add, edit individual items, delete individual items, clear).
 */
public final class MemoryStore {

    public static final class MemoryItem {
        public final String id;
        public String text;
        public long updatedAt;

        public MemoryItem(String id, String text, long updatedAt) {
            this.id = id;
            this.text = text;
            this.updatedAt = updatedAt;
        }
    }

    private final File file;

    public MemoryStore(File baseDir) {
        baseDir.mkdirs();
        this.file = new File(baseDir, "memory-items.json");
    }

    public synchronized MemoryItem add(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        List<MemoryItem> all = list();
        MemoryItem item = new MemoryItem("mem-" + System.currentTimeMillis() + "-" + all.size(), text.trim(), System.currentTimeMillis());
        all.add(0, item);
        save(all);
        return item;
    }

    public synchronized boolean edit(String id, String newText) {
        if (id == null || newText == null || newText.trim().isEmpty()) return false;
        List<MemoryItem> all = list();
        for (MemoryItem m : all) {
            if (m.id.equals(id)) {
                m.text = newText.trim();
                m.updatedAt = System.currentTimeMillis();
                save(all);
                return true;
            }
        }
        return false;
    }

    public synchronized boolean delete(String id) {
        List<MemoryItem> all = list();
        boolean rem = all.removeIf(m -> m.id.equals(id));
        if (rem) save(all);
        return rem;
    }

    public synchronized void clear() {
        save(new ArrayList<>());
    }

    public synchronized List<MemoryItem> search(String query) {
        List<MemoryItem> all = list();
        if (query == null || query.trim().isEmpty()) return all;
        String q = query.toLowerCase(Locale.US);
        List<MemoryItem> out = new ArrayList<>();
        for (MemoryItem m : all) {
            if (m.text.toLowerCase(Locale.US).contains(q)) out.add(m);
        }
        return out;
    }

    public synchronized List<MemoryItem> list() {
        List<MemoryItem> out = new ArrayList<>();
        if (!file.isFile()) return out;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] b = new byte[(int) Math.min(file.length(), 300_000)];
            int n = in.read(b);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new MemoryItem(o.optString("id"), o.optString("text"), o.optLong("updatedAt", 0)));
            }
        } catch (Exception ignored) {}
        return out;
    }

    private void save(List<MemoryItem> items) {
        try {
            JSONArray arr = new JSONArray();
            for (MemoryItem m : items) {
                arr.put(new JSONObject().put("id", m.id).put("text", m.text).put("updatedAt", m.updatedAt));
            }
            try (FileOutputStream out = new FileOutputStream(file, false)) {
                out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
}
