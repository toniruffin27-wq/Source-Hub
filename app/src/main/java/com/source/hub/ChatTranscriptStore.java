package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Persistent Per-Bot Rich Chat Transcript Store:
 * Shared between LiveCallService (background voice continuity) and NativeActivity (foreground chat UI).
 * Supports regular chat messages, inline images, attachments, reasoning traces, and voice-call log dividers.
 */
public final class ChatTranscriptStore {

    public static final class ChatMessage {
        public final String id;
        public final String botId;
        public final boolean fromUser;
        public final boolean isCallDivider;
        public final String senderLabel;
        public final String text;
        public final String imageUrlOrUri;
        public final List<String> attachmentLabels;
        public final String trace;
        public final long timestampMs;

        public ChatMessage(String id, String botId, boolean fromUser, boolean isCallDivider,
                           String senderLabel, String text, String imageUrlOrUri,
                           List<String> attachmentLabels, String trace, long timestampMs) {
            this.id = id;
            this.botId = botId;
            this.fromUser = fromUser;
            this.isCallDivider = isCallDivider;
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

    public static String formatCallDurationDivider(long durationMs) {
        long totalSec = Math.max(1L, durationMs / 1000L);
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        return String.format(Locale.US, "|||  Voice call · %02d:%02d", mins, secs);
    }

    public static String formatShortTimestamp(long tsMs) {
        if (tsMs <= 0L) return "Today";
        Date d = new Date(tsMs);
        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyyMMdd", Locale.US);
        if (dayFmt.format(d).equals(dayFmt.format(new Date()))) {
            return "Today " + new SimpleDateFormat("h:mm a", Locale.US).format(d);
        }
        return new SimpleDateFormat("MMM d", Locale.US).format(d);
    }

    public synchronized ChatMessage append(String botId, boolean fromUser, String senderLabel, String text,
                                           String imageUrlOrUri, List<String> attachmentLabels, String trace) {
        return appendInternal(botId, fromUser, false, senderLabel, text, imageUrlOrUri, attachmentLabels, trace);
    }

    public synchronized ChatMessage appendCallRecapMarker(String botId, String marker) {
        String text = marker == null || marker.trim().isEmpty()
                ? formatCallDurationDivider(0L)
                : marker.trim();
        return appendInternal(botId, false, true, "Voice Call", text, "", Collections.emptyList(), "post-call-recap");
    }

    public synchronized ChatMessage appendCallDivider(String botId, long durationMs) {
        return appendInternal(botId, false, true, "Voice Call", formatCallDurationDivider(durationMs),
                "", Collections.emptyList(), "");
    }

    private ChatMessage appendInternal(String botId, boolean fromUser, boolean isCallDivider, String senderLabel,
                                       String text, String imageUrlOrUri, List<String> attachmentLabels, String trace) {
        String key = normalize(botId);
        List<ChatMessage> list = load(key);
        ChatMessage msg = new ChatMessage(
                "m-" + System.currentTimeMillis() + "-" + list.size(),
                key, fromUser, isCallDivider, senderLabel, text, imageUrlOrUri,
                attachmentLabels, trace, System.currentTimeMillis());
        list.add(msg);
        while (list.size() > 150) list.remove(0);
        save(key, list);
        return msg;
    }

    public synchronized ChatMessage lastMessage(String botId) {
        List<ChatMessage> all = load(normalize(botId));
        return all.isEmpty() ? null : all.get(all.size() - 1);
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
                        o.optBoolean("isCallDivider", false),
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
                        .put("isCallDivider", m.isCallDivider)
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

    public static final class ChatSession {
        public final String sessionId;
        public final String title;
        public final String botId;
        public final boolean isProject;
        public final long updatedAtMs;

        public ChatSession(String sessionId, String title, String botId, boolean isProject, long updatedAtMs) {
            this.sessionId = sessionId;
            this.title = title == null || title.trim().isEmpty() ? "Untitled Chat" : title.trim();
            this.botId = botId == null || botId.trim().isEmpty() ? "eve" : botId.trim().toLowerCase();
            this.isProject = isProject;
            this.updatedAtMs = updatedAtMs;
        }
    }

    public synchronized List<ChatSession> listSessions() {
        List<ChatSession> out = new ArrayList<>();
        File f = new File(dir, "_sessions.json");
        if (f.isFile()) {
            try (FileInputStream in = new FileInputStream(f)) {
                byte[] b = new byte[(int) Math.min(f.length(), 200_000)];
                int n = in.read(b);
                if (n > 0) {
                    JSONArray arr = new JSONArray(new String(b, 0, n, StandardCharsets.UTF_8));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        out.add(new ChatSession(
                                o.optString("id"),
                                o.optString("title"),
                                o.optString("botId", "eve"),
                                o.optBoolean("isProject", false),
                                o.optLong("updatedAt", 0L)));
                    }
                }
            } catch (Exception ignored) {}
        }
        return out;
    }

    public synchronized ChatSession createSession(String title, String botId, boolean isProject) {
        String cleanBot = normalize(botId);
        String prefix = isProject ? "proj_" : "chat_";
        String id = prefix + cleanBot + "_" + System.currentTimeMillis();
        String safeTitle = (title == null || title.trim().isEmpty())
                ? (isProject ? "New Project" : "New Chat")
                : title.trim();
        ChatSession s = new ChatSession(id, safeTitle, cleanBot, isProject, System.currentTimeMillis());
        List<ChatSession> all = listSessions();
        all.add(0, s);
        saveSessions(all);
        return s;
    }

    public synchronized void renameSession(String sessionId, String newTitle) {
        if (sessionId == null || newTitle == null || newTitle.trim().isEmpty()) return;
        List<ChatSession> all = listSessions();
        List<ChatSession> updated = new ArrayList<>();
        for (ChatSession s : all) {
            if (s.sessionId.equals(sessionId)) {
                updated.add(new ChatSession(s.sessionId, newTitle.trim(), s.botId, s.isProject, System.currentTimeMillis()));
            } else {
                updated.add(s);
            }
        }
        saveSessions(updated);
    }

    public synchronized ChatSession getSession(String sessionId) {
        if (sessionId == null) return null;
        for (ChatSession s : listSessions()) {
            if (s.sessionId.equals(sessionId)) return s;
        }
        return null;
    }

    public synchronized ChatMessage appendDownloadedFile(String threadId, String senderLabel, String summaryText,
                                                         BridgeWebClient.DownloadResult dl) {
        List<String> tags = new ArrayList<>();
        if (dl != null && dl.ok) tags.add(dl.toAttachmentTag());
        String body = (summaryText == null || summaryText.trim().isEmpty())
                ? ("Downloaded " + (dl != null ? dl.filename : "file") + " (" + (dl != null ? BridgeWebClient.formatFileSize(dl.bytes) : "") + "). Tap below to open or install.")
                : summaryText.trim();
        return append(threadId, false, senderLabel, body, "", tags, "");
    }

    private void saveSessions(List<ChatSession> sessions) {
        try {
            JSONArray arr = new JSONArray();
            for (ChatSession s : sessions) {
                arr.put(new JSONObject()
                        .put("id", s.sessionId)
                        .put("title", s.title)
                        .put("botId", s.botId)
                        .put("isProject", s.isProject)
                        .put("updatedAt", s.updatedAtMs));
            }
            try (FileOutputStream out = new FileOutputStream(new File(dir, "_sessions.json"), false)) {
                out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

}
