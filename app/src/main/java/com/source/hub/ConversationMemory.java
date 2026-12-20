package com.source.hub;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * SourceHub v2.2.1 conversation memory.
 * Live Call keeps a 30-message window, hydrates it from the persistent transcript,
 * preserves the turn that was spoken when Kate barges in, and syncs MemoryStore
 * facts into full-duplex turns. Pressing End writes a recap immediately.
 */
public final class ConversationMemory {
    public static final int LIVE_CALL_MESSAGE_WINDOW = 30;

    private ConversationMemory() {}

    public static final class Line {
        public final String role;
        public final String text;

        public Line(String role, String text) {
            this.role = role == null ? "user" : role;
            this.text = text == null ? "" : text;
        }
    }

    public static void trimToLiveCallWindow(List<?> items) {
        if (items == null) return;
        while (items.size() > LIVE_CALL_MESSAGE_WINDOW) items.remove(0);
    }

    public static List<Line> hydrate(List<ChatTranscriptStore.ChatMessage> messages) {
        List<Line> out = new ArrayList<>();
        if (messages == null) return out;
        for (ChatTranscriptStore.ChatMessage m : messages) {
            if (m == null || m.isCallDivider) continue;
            String text = m.text == null ? "" : m.text.trim();
            if (text.isEmpty()) continue;
            out.add(new Line(m.fromUser ? "user" : "assistant", text));
        }
        trimToLiveCallWindow(out);
        return out;
    }

    /**
     * Keep Kate's interrupted utterance (and any partial reply) so the next
     * Live Call turn still knows what she said when she barged in.
     */
    public static List<Line> preserveBargeIn(List<Line> history, String userText, String partialAssistant) {
        List<Line> next = new ArrayList<>();
        if (history != null) next.addAll(history);
        String user = userText == null ? "" : userText.trim();
        String partial = partialAssistant == null ? "" : partialAssistant.trim();
        if (!user.isEmpty()) next.add(new Line("user", user));
        if (!partial.isEmpty()) {
            String marked = partial.toLowerCase(Locale.US).contains("[interrupted]")
                    ? partial
                    : partial + " [interrupted]";
            next.add(new Line("assistant", marked));
        } else if (!user.isEmpty()) {
            next.add(new Line("assistant", "[interrupted before a reply]"));
        }
        trimToLiveCallWindow(next);
        return next;
    }

    public static String memorySyncBlock(List<MemoryStore.MemoryItem> items) {
        if (items == null || items.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("\nDurable MemoryStore facts (synced into this full-duplex turn):\n");
        int n = 0;
        for (MemoryStore.MemoryItem item : items) {
            if (item == null || item.text == null || item.text.trim().isEmpty()) continue;
            sb.append("- ").append(item.text.trim()).append("\n");
            if (++n >= 8) break;
        }
        return n == 0 ? "" : sb.toString();
    }

    public static String explicitMemoryFact(String utterance) {
        if (utterance == null) return null;
        String trimmed = utterance.trim();
        String low = trimmed.toLowerCase(Locale.US);
        int idx = low.indexOf("remember ");
        if (idx < 0) return null;
        String fact = trimmed.substring(idx + "remember ".length()).trim();
        if (fact.toLowerCase(Locale.US).startsWith("that ")) fact = fact.substring(5).trim();
        if (fact.length() < 3) return null;
        return fact;
    }

    public static boolean isDurableAppTask(String toolName, String utterance) {
        if (toolName != null) {
            switch (toolName) {
                case "ecosystem_app_pipeline":
                case "edit_repo_file":
                case "create_new_app":
                case "self_heal_repo":
                    return true;
                default:
                    break;
            }
        }
        String l = utterance == null ? "" : utterance.toLowerCase(Locale.US);
        boolean action = l.contains("edit") || l.contains("upgrade") || l.contains("update")
                || l.contains("fix") || l.contains("build") || l.contains("ship");
        boolean target = l.contains("app") || l.contains("apk") || l.contains("repo")
                || l.contains("sourcehub") || l.contains("source hub") || l.contains("source-hub");
        return action && target;
    }

    public static boolean wantsShutdownWhenDone(String utterance) {
        String l = utterance == null ? "" : utterance.toLowerCase(Locale.US);
        return l.contains("shutdown when") || l.contains("shut down when")
                || l.contains("and shutdown") || l.contains("and shut down");
    }

    public static String postCallMarker(long durationMs, String topic) {
        long totalSec = Math.max(1L, durationMs / 1000L);
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        String t = topic == null || topic.trim().isEmpty() ? "Live Call" : clip(topic.trim(), 42);
        return String.format(Locale.US, "|||  %s · %02d:%02d", t, mins, secs);
    }

    public static String recapTopic(List<ChatTranscriptStore.ChatMessage> thread, long callStartedAtMs) {
        if (thread == null) return "Live Call";
        String lastUser = "";
        for (ChatTranscriptStore.ChatMessage m : thread) {
            if (m == null || m.isCallDivider || m.timestampMs < callStartedAtMs) continue;
            if (m.fromUser && m.text != null && !m.text.trim().isEmpty()) lastUser = m.text.trim();
        }
        if (!lastUser.isEmpty()) return clip(lastUser, 42);
        for (int i = thread.size() - 1; i >= 0; i--) {
            ChatTranscriptStore.ChatMessage m = thread.get(i);
            if (m == null || m.isCallDivider || m.timestampMs < callStartedAtMs) continue;
            if (m.text != null && !m.text.trim().isEmpty()) return clip(m.text.trim(), 42);
        }
        return "Live Call";
    }

    public static String postCallRecapBody(List<ChatTranscriptStore.ChatMessage> thread, long callStartedAtMs, long durationMs) {
        List<String> lines = new ArrayList<>();
        if (thread != null) {
            for (ChatTranscriptStore.ChatMessage m : thread) {
                if (m == null || m.isCallDivider || m.timestampMs < callStartedAtMs) continue;
                String text = m.text == null ? "" : m.text.trim();
                if (text.isEmpty()) continue;
                String who = m.fromUser ? "Kate" : (m.senderLabel == null || m.senderLabel.isEmpty() ? "Eve" : m.senderLabel);
                lines.add(who + ": " + clip(text, 180));
            }
        }
        long totalSec = Math.max(1L, durationMs / 1000L);
        if (lines.isEmpty()) {
            return "Post-call recap (" + totalSec + "s). Nothing new was locked in before End.";
        }
        int from = Math.max(0, lines.size() - 8);
        StringBuilder sb = new StringBuilder();
        sb.append("Post-call recap (").append(totalSec).append("s, ")
                .append(lines.size()).append(" line").append(lines.size() == 1 ? "" : "s").append("):\n");
        for (int i = from; i < lines.size(); i++) sb.append("• ").append(lines.get(i)).append("\n");
        return sb.toString().trim();
    }

    public static String clip(String text, int max) {
        if (text == null) return "";
        String t = text.replace('\n', ' ').trim();
        if (t.length() <= max) return t;
        return t.substring(0, Math.max(0, max - 1)).trim() + "…";
    }
}
