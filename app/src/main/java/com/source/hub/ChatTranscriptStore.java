package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persistent Per-Bot Rich Chat Transcript Store:
 * Shared between LiveCallService (background voice continuity) and NativeActivity (foreground chat UI)
 * so every spoken turn, streaming reply, inline image, link, and attachment stays 100% synced when
 * Kate switches between apps without re-prompting for the 0110 PIN.
 */
public final class ChatTranscriptStore {

    public static final class ChatMessage {
        public final String id;
        public final String botId;
        public final boolean fromUser;
        public final String senderLabel;
        public final String text;
        public final String imageUrlOrUri;
        public final List<String> attachmentLabels;
        public final String trace;
        public final long timestampMs;

        public ChatMessage(String id, String botId, boolean fromUser, String senderLabel, String text,
                           String imageUrlOrUri, List<String> attachmentLabels, String trace, long timestampMs) {
            this.id = id;
            this.botId = botId;
            this.fromUser = fromUser;
            this.senderLabel = senderLabel == null ? "" : senderLabel;
            this.text = text == null ? "" : text;
            this.imageUrlOrUri = imageUrlOrUri == null ? "" : imageUrlOrUri;
            this.attachmentLabels = attachmentLabels == null ? Collections.emptyList() : Collections.unmodifiableList(attachmentLabels);
            this.trace = trace == null ? "" : trace;
            this.timestampMs = timestampMs;
        }
    }

    private final File dir;

    public ChatTranscriptStore(File baseDir) {
        this.dir = new File(baseDir, "chat-transcripts");
        this.dir.mkdirs();
    }

    public synchronized ChatMessage append(String botId, boolean fromUser, String senderLabel, String text,
                                           String imageUrlOrUri, List<String> attachmentLabels, String trace) {
        String key = normalize(botId);
        List<ChatMessage> list = load(key);
        ChatMessage msg = new ChatMessage(
                "m-" + System.currentTimeMillis() + "-" + list.size(),
                key, fromUser, senderLabel, text, imageUrlOrUri, attachmentLabels, trace, System.currentTimeMillis());
        list.add(msg);
        while (list.size() > 150) list.remove(0);
        save(key, list);
        return msg;
    }

    public synchronized List<ChatMessage> list(String botId) {
        return load(normalize(botId));
    }

    public synchronized void clear(String botId) {
        save(normalize(botId), new ArrayList<>());
    }

    private static String normalize(String botId) {
        return (botId == null || botId.trim().isEmpty()) ? "eve" : botId.trim().toLowerCase().replaceAll("[^a-z0-9_-]", "");
    }

    private File fileFor(String key) {
        return new File(dir, key + ".json");
    }

    private List<ChatMessage> load(String key) {
        List<ChatMessage> out = new ArrayList<>();
        File f = fileFor(key);
        if (!f.isFile()) return out;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) Math.min(f.length(), 600_000)];
            int n = in.read(b);
            if (n <= 0) return out;
            JSONArray arr = new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                List<String> atts = new ArrayList<>();
                JSONArray aa = o.optJSONArray("attachments");
                if (aa != null) {
                    for (int j = 0; j < aa.length(); j++) atts.add(aa.optString(j, ""));
                }
                out.add(new ChatMessage(
                        o.optString("id"), key, o.optBoolean("fromUser", false),
                        o.optString("sender"), o.optString("text"),
                        o.optString("image", ""), atts,
                        o.optString("trace", ""), o.optLong("ts", 0L)));
            }
        } catch (Exception ignored) {}
        return out;
    }

    private void save(String key, List<ChatMessage> items) {
        try {
            JSONArray arr = new JSONArray();
            for (ChatMessage m : items) {
                JSONArray aa = new JSONArray();
                for (String a : m.attachmentLabels) aa.put(a);
                arr.put(new JSONObject()
                        .put("id", m.id)
                        .put("fromUser", m.fromUser)
                        .put("sender", m.senderLabel)
                        .put("text", m.text)
                        .put("image", m.imageUrlOrUri)
                        .put("attachments", aa)
                        .put("trace", m.trace)
                        .put("ts", m.timestampMs));
            }
            try (FileOutputStream out = new FileOutputStream(fileFor(key), false)) {
                out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
}
