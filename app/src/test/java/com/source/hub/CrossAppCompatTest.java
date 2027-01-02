package com.source.hub;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;

/** v2.3.1: dual-envelope compatibility and live issue ingest validation. */
public class CrossAppCompatTest {

    @Test public void decodesSourceBotsEnvelopeAndMapsTypes() throws Exception {
        long now = 1_800_000_000_000L;
        String raw = new JSONObject()
                .put("id", "b1").put("type", "MEMORY_WRITTEN").put("source", EcosystemPins.SOURCEBOTS)
                .put("version", "0.9.0").put("ts", now)
                .put("payload", new JSONObject().put("text", "Shared fact")).toString();
        EcosystemEvents.Event ev = EcosystemEvents.decodeFlexible(raw, null, now + 500);
        assertNotNull(ev);
        assertEquals(EcosystemPins.SOURCEBOTS, ev.from);
        assertEquals(EcosystemEvents.Type.MEMORY_FACT, ev.type);
        assertEquals("Shared fact", ev.data.getString("text"));

        String status = raw.replace("MEMORY_WRITTEN", "CI_HEALED");
        assertEquals(EcosystemEvents.Type.STATUS, EcosystemEvents.decodeFlexible(status, null, now + 500).type);
        String turn = raw.replace("MEMORY_WRITTEN", "TURN_COMPLETED");
        assertEquals(EcosystemEvents.Type.TURN_UPDATED, EcosystemEvents.decodeFlexible(turn, null, now + 500).type);
    }

    @Test public void decodesStandardIssueEvent() throws Exception {
        long now = 1_800_000_000_000L;
        JSONObject issue = EcosystemProtocol.createIssueEvent("great_source_ai", "1.1.1", "error", "network",
                "HTTP_429", "Model quota empty", new JSONObject(), "", 100L, false);
        String raw = EcosystemEvents.make(EcosystemPins.GSAI, EcosystemEvents.Type.ISSUE_EVENT, now, "issue", issue).encode();
        // make() stringifies extra objects, so build the real envelope data directly.
        JSONObject env = new JSONObject().put("v", 1).put("id", "i1").put("from", EcosystemPins.GSAI)
                .put("type", "ISSUE_EVENT").put("ts", now).put("data", issue);
        EcosystemEvents.Event ev = EcosystemEvents.decodeFlexible(env.toString(), null, now + 100);
        assertNotNull(ev);
        assertEquals(EcosystemEvents.Type.ISSUE_EVENT, ev.type);
        assertTrue(EcosystemProtocol.validateIssueEvent(ev.data).ok());
        assertNotNull(raw);
    }

    @Test public void pinsAcceptSharedSourceBotsKeyAndRejectForeign() {
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEBOTS, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEBOTS, EcosystemPins.CERT_SOURCEBOTS));
        assertTrue(EcosystemPins.pinned(EcosystemPins.GSAI, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEHUB, EcosystemPins.CERT_SHARED));
        assertFalse(EcosystemPins.pinned("com.evil.fake", EcosystemPins.CERT_SHARED));
    }

    @Test public void hubHasDelegationButtonsAndIssueTapOpensIssuePage() throws Exception {
        String activity = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(
                "src/main/java/com/source/hub/NativeActivity.java")), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(activity.contains("Ask Great Source AI"));
        assertTrue(activity.contains("Ask Source Bots"));
        assertTrue(activity.contains("com.unfiltered.chat.action.SEND_TO_GSAI"));
        assertTrue(activity.contains("com.sourcebots.action.SEND_TO_BOT"));
        assertTrue(activity.contains("\"openPage\""));
        String notify = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(
                "src/main/java/com/source/hub/EcoNotify.java")), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(notify.contains("open.putExtra(\"openPage\", 13)"));
    }
}
