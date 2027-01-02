package com.source.hub;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Free local text tools for Source Hub chat, modeled on the free copy/export/find/plan
 * commands in Grok Build. No network or paid service is used.
 */
public final class ChatTextTools {

    private ChatTextTools() {}

    public static final class LocalCommand {
        public final String name;
        public final String arg;

        public LocalCommand(String name, String arg) {
            this.name = name == null ? "" : name;
            this.arg = arg == null ? "" : arg;
        }
    }

    /** Returns a supported slash command, or null when the line should go to the model. */
    public static LocalCommand parseSlash(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (!s.startsWith("/") || s.length() < 2) return null;
        String body = s.substring(1).trim();
        if (body.isEmpty()) return null;
        int split = -1;
        for (int i = 0; i < body.length(); i++) {
            if (Character.isWhitespace(body.charAt(i))) {
                split = i;
                break;
            }
        }
        String name = (split < 0 ? body : body.substring(0, split)).toLowerCase(Locale.US);
        String arg = split < 0 ? "" : body.substring(split).trim();
        switch (name) {
            case "copy":
            case "export":
            case "find":
            case "plan":
            case "help":
                return new LocalCommand(name, arg);
            default:
                return null;
        }
    }

    /** Plain-text version of the conversation that can be copied or shared. */
    public static String formatTranscript(List<ChatTranscriptStore.ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (ChatTranscriptStore.ChatMessage m : messages) {
            if (m == null) continue;
            if (m.isCallDivider) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("--- ").append(m.text.replace("|||", "").trim()).append(" ---\n\n");
                continue;
            }
            String who = m.senderLabel.trim();
            if (who.isEmpty()) who = m.fromUser ? "Kate" : "Assistant";
            sb.append(who).append(":\n").append(m.text.trim()).append("\n\n");
        }
        return sb.toString().trim();
    }

    public static List<ChatTranscriptStore.ChatMessage> search(
            List<ChatTranscriptStore.ChatMessage> messages, String query) {
        if (messages == null || messages.isEmpty()) return Collections.emptyList();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        if (q.isEmpty()) return Collections.emptyList();
        List<ChatTranscriptStore.ChatMessage> out = new ArrayList<>();
        for (ChatTranscriptStore.ChatMessage m : messages) {
            if (m == null || m.isCallDivider) continue;
            String text = m.text == null ? "" : m.text.toLowerCase(Locale.US);
            String who = m.senderLabel == null ? "" : m.senderLabel.toLowerCase(Locale.US);
            if (text.contains(q) || who.contains(q)) out.add(m);
        }
        return out;
    }

    public static ChatTranscriptStore.ChatMessage nthLatestReply(
            List<ChatTranscriptStore.ChatMessage> messages, int n) {
        if (messages == null || messages.isEmpty() || n < 1) return null;
        int count = 0;
        for (int i = messages.size() - 1; i >= 0; i--) {
            ChatTranscriptStore.ChatMessage m = messages.get(i);
            if (m == null || m.fromUser || m.isCallDivider) continue;
            count++;
            if (count == n) return m;
        }
        return null;
    }

    public static String planModeOnNotice() {
        return "Plan Mode is ON. I will research and write a plan only. No tools, edits, messages, or settings changes run until you turn Plan Mode off.";
    }

    public static String planModeOffNotice() {
        return "Plan Mode is OFF. Normal tools and changes are available again.";
    }

    public static String helpText() {
        return "Free local chat commands:\n"
                + "/copy  - copy the last reply\n"
                + "/copy 2  - copy the second-last reply\n"
                + "/export  - copy the full conversation\n"
                + "/find words  - find matching messages\n"
                + "/plan  - turn Plan Mode on or off\n"
                + "/plan task  - plan a task without running tools\n"
                + "/help  - show this list\n\n"
                + "You can also tap Copy on any message, or long-press text to select it.";
    }
}
