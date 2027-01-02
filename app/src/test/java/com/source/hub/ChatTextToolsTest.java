package com.source.hub;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Free local copy/export/find/plan helpers. */
public class ChatTextToolsTest {

    private static ChatTranscriptStore.ChatMessage msg(boolean user, String sender, String text) {
        return new ChatTranscriptStore.ChatMessage("id", "eve", user, false, sender, text,
                "", Collections.emptyList(), "", 1L);
    }

    @Test public void parsesSupportedSlashCommandsOnly() {
        ChatTextTools.LocalCommand copy = ChatTextTools.parseSlash("/COPY 2");
        assertNotNull(copy);
        assertEquals("copy", copy.name);
        assertEquals("2", copy.arg);

        ChatTextTools.LocalCommand plan = ChatTextTools.parseSlash("/plan add dark mode");
        assertNotNull(plan);
        assertEquals("plan", plan.name);
        assertEquals("add dark mode", plan.arg);

        ChatTextTools.LocalCommand find = ChatTextTools.parseSlash("  /find invoice  ");
        assertNotNull(find);
        assertEquals("find", find.name);
        assertEquals("invoice", find.arg);

        assertNull(ChatTextTools.parseSlash("hello"));
        assertNull(ChatTextTools.parseSlash("/unknown thing"));
        assertNull(ChatTextTools.parseSlash("/"));
    }

    @Test public void formatsTranscriptForCopyAndExport() {
        List<ChatTranscriptStore.ChatMessage> list = Arrays.asList(
                msg(true, "Kate", "Hello"),
                msg(false, "Eve", "Hi Kate"),
                new ChatTranscriptStore.ChatMessage("div", "eve", false, true, "Voice Call",
                        "|||  Voice call · 00:05", "", Collections.emptyList(), "", 2L));
        String text = ChatTextTools.formatTranscript(list);
        assertTrue(text.contains("Kate:\nHello"));
        assertTrue(text.contains("Eve:\nHi Kate"));
        assertTrue(text.contains("--- Voice call · 00:05 ---"));
        assertEquals("", ChatTextTools.formatTranscript(Collections.emptyList()));
        assertEquals("", ChatTextTools.formatTranscript(null));
    }

    @Test public void findsNthLatestReplyAndSearchMatches() {
        List<ChatTranscriptStore.ChatMessage> list = new ArrayList<>();
        list.add(msg(true, "Kate", "First question"));
        list.add(msg(false, "Eve", "First answer about invoices"));
        list.add(msg(true, "Kate", "Second question"));
        list.add(msg(false, "Eve", "Second answer"));

        assertEquals("Second answer", ChatTextTools.nthLatestReply(list, 1).text);
        assertEquals("First answer about invoices", ChatTextTools.nthLatestReply(list, 2).text);
        assertNull(ChatTextTools.nthLatestReply(list, 3));
        assertNull(ChatTextTools.nthLatestReply(list, 0));

        assertEquals(1, ChatTextTools.search(list, "INVOICE").size());
        assertEquals(0, ChatTextTools.search(list, "missing").size());
        assertEquals(0, ChatTextTools.search(list, " ").size());
    }
}
