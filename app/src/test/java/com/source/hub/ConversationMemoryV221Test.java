package com.source.hub;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * SourceHub v2.2.1: 30-message Live Call window, persistent transcript hydration,
 * barge-in turn preservation, MemoryStore sync, post-call recap, and verified APK chat posts.
 */
public class ConversationMemoryV221Test {

    @Test
    public void liveCallWindowIsThirtyMessages() {
        List<String> items = new ArrayList<>();
        for (int i = 0; i < 45; i++) items.add("m" + i);
        ConversationMemory.trimToLiveCallWindow(items);
        assertEquals(ConversationMemory.LIVE_CALL_MESSAGE_WINDOW, items.size());
        assertEquals("m15", items.get(0));
        assertEquals("m44", items.get(items.size() - 1));
        assertEquals(30, ConversationMemory.LIVE_CALL_MESSAGE_WINDOW);
    }

    @Test
    public void hydratesPersistentTranscriptAndSkipsDividers() throws Exception {
        File dir = Files.createTempDirectory("sh-v221-tx").toFile();
        ChatTranscriptStore store = new ChatTranscriptStore(dir);
        store.append("eve", true, "Kate", "Earlier plan", "", Collections.emptyList(), "");
        store.appendCallDivider("eve", 90_000L);
        store.append("eve", false, "Eve", "Still on it", "", Collections.emptyList(), "");
        for (int i = 0; i < 40; i++) {
            store.append("eve", i % 2 == 0, "Kate", "line " + i, "", Collections.emptyList(), "");
        }
        List<ConversationMemory.Line> lines = ConversationMemory.hydrate(store.list("eve"));
        assertEquals(30, lines.size());
        assertFalse(lines.get(0).text.contains("Voice call"));
        assertEquals("assistant", lines.get(lines.size() - 1).role);
    }

    @Test
    public void bargeInPreservesTheSpokenTurn() {
        List<ConversationMemory.Line> prior = new ArrayList<>();
        prior.add(new ConversationMemory.Line("user", "start"));
        prior.add(new ConversationMemory.Line("assistant", "ok"));
        List<ConversationMemory.Line> kept = ConversationMemory.preserveBargeIn(prior, "Upgrade the app", "I'm opening the repo");
        assertEquals(4, kept.size());
        assertEquals("Upgrade the app", kept.get(2).text);
        assertTrue(kept.get(3).text.contains("[interrupted]"));
        assertTrue(kept.get(3).text.contains("I'm opening the repo"));

        List<ConversationMemory.Line> emptyReply = ConversationMemory.preserveBargeIn(prior, "Wait, change the icon", "");
        assertEquals("[interrupted before a reply]", emptyReply.get(emptyReply.size() - 1).text);
        assertEquals("Wait, change the icon", emptyReply.get(emptyReply.size() - 2).text);
    }

    @Test
    public void memoryStoreSyncsIntoFullDuplexBlockAndExplicitFacts() throws Exception {
        File dir = Files.createTempDirectory("sh-v221-mem").toFile();
        MemoryStore store = new MemoryStore(dir);
        store.add("Kate wants bronze accents");
        store.add("Ship APK links only after CI is green");
        String block = ConversationMemory.memorySyncBlock(store.list());
        assertTrue(block.contains("MemoryStore"));
        assertTrue(block.contains("bronze accents"));
        assertTrue(block.contains("CI is green"));
        assertEquals("the tab stays on night mode", ConversationMemory.explicitMemoryFact("Please remember that the tab stays on night mode"));
        assertTrue(ConversationMemory.wantsShutdownWhenDone("And shutdown when your done"));
        assertTrue(ConversationMemory.isDurableAppTask("ecosystem_app_pipeline", "do it"));
        assertTrue(ConversationMemory.isDurableAppTask("", "Eve upgrade the SourceHub app"));
        assertFalse(ConversationMemory.isDurableAppTask("memory_search", "what did I say"));
    }

    @Test
    public void endPressWritesRecapImmediately() throws Exception {
        File dir = Files.createTempDirectory("sh-v221-recap").toFile();
        ChatTranscriptStore store = new ChatTranscriptStore(dir);
        long start = System.currentTimeMillis();
        store.append("eve", true, "Kate", "Upgrade SourceHub and post the apk link", "", Collections.emptyList(), "");
        store.append("eve", false, "Eve", "I'll wait for CI, then post the verified install link.", "", Collections.emptyList(), "");
        List<ChatTranscriptStore.ChatMessage> thread = store.list("eve");
        String topic = ConversationMemory.recapTopic(thread, start - 1000L);
        String marker = ConversationMemory.postCallMarker(3 * 60_000L + 44_000L, topic);
        String body = ConversationMemory.postCallRecapBody(thread, start - 1000L, 224_000L);
        assertTrue(marker.startsWith("|||  "));
        assertTrue(marker.contains("03:44"));
        assertTrue(marker.toLowerCase().contains("upgrade"));
        assertTrue(body.startsWith("Post-call recap"));
        assertTrue(body.contains("Kate:"));
        assertTrue(body.contains("Eve:"));
        store.appendCallRecapMarker("eve", marker);
        store.append("eve", false, "Eve", body, "", Collections.emptyList(), "post-call-recap");
        ChatTranscriptStore.ChatMessage last = store.lastMessage("eve");
        assertNotNull(last);
        assertTrue(last.text.contains("Post-call recap"));
        assertTrue(store.list("eve").get(store.list("eve").size() - 2).isCallDivider);
    }

    @Test
    public void verifiedApkLinkPostsOnlyAfterGreenCiAndLiveAsset() throws Exception {
        Instant start = Instant.parse("2026-12-20T22:00:00Z");
        String oldUrl = "https://github.com/toniruffin27-wq/Source-Hub/releases/download/v2.2.0/SourceHub-v2.2.0.apk";
        VerifiedReleaseGate.Asset stale = new VerifiedReleaseGate.Asset(
                "SourceHub-v2.2.0.apk", oldUrl, 40_000_000L, "v2.2.0",
                "https://github.com/toniruffin27-wq/Source-Hub/releases/tag/v2.2.0",
                "uploaded", "2026-12-20T21:42:04Z");
        VerifiedReleaseGate.CiRun green = VerifiedReleaseGate.CiRun.parse("completed:success");
        VerifiedReleaseGate.Verdict tooOld = VerifiedReleaseGate.evaluate(green, stale, start, oldUrl);
        assertFalse(tooOld.verified);
        assertFalse(tooOld.chatMessage.contains("Direct APK install:"));

        String freshUrl = "https://github.com/toniruffin27-wq/Source-Hub/releases/download/v2.2.1/SourceHub-v2.2.1.apk";
        VerifiedReleaseGate.Asset fresh = new VerifiedReleaseGate.Asset(
                "SourceHub-v2.2.1.apk", freshUrl, 41_000_000L, "v2.2.1",
                "", "uploaded", "2026-12-20T22:10:00Z");
        VerifiedReleaseGate.Verdict ok = VerifiedReleaseGate.evaluate(green, fresh, start, oldUrl);
        assertTrue(ok.verified);
        assertTrue(ok.chatMessage.contains("Release: https://github.com/toniruffin27-wq/Source-Hub/releases/tag/v2.2.1"));
        assertTrue(ok.chatMessage.contains(VerifiedReleaseGate.INSTALL_LINK_LABEL + freshUrl));

        VerifiedReleaseGate.Verdict red = VerifiedReleaseGate.evaluate(
                VerifiedReleaseGate.CiRun.parse("completed:failure"), fresh, start, oldUrl);
        assertFalse(red.verified);
        assertTrue(red.reason.contains("Not posting an install link"));

        String json = new JSONObject()
                .put("tag_name", "v2.2.1")
                .put("html_url", "https://github.com/toniruffin27-wq/Source-Hub/releases/tag/v2.2.1")
                .put("assets", new org.json.JSONArray()
                        .put(new JSONObject()
                                .put("name", "SourceHub-v2.2.1.apk")
                                .put("browser_download_url", freshUrl)
                                .put("size", 41000000)
                                .put("state", "uploaded")
                                .put("updated_at", "2026-12-20T22:10:00Z")))
                .toString();
        VerifiedReleaseGate.Asset parsed = VerifiedReleaseGate.parseReleaseAsset(json);
        assertNotNull(parsed);
        assertEquals(41_000_000L, parsed.sizeBytes);
        assertEquals(freshUrl, parsed.downloadUrl);
    }

    @Test
    public void watcherWaitsForNewGreenRunAndDoesNotPostThePreviousApk() {
        Instant start = Instant.parse("2026-12-20T22:00:00Z");
        String oldUrl = "https://github.com/toniruffin27-wq/Source-Hub/releases/download/v2.2.0/SourceHub-v2.2.0.apk";
        String freshUrl = "https://github.com/toniruffin27-wq/Source-Hub/releases/download/v2.2.1/SourceHub-v2.2.1.apk";
        AtomicInteger polls = new AtomicInteger();
        VerifiedReleaseGate.Verdict verdict = VerifiedReleaseGate.awaitVerified(new VerifiedReleaseGate.ReleaseProbes() {
            @Override public String workflowStatus(long runId) {
                return polls.get() < 2 ? "in_progress" : "completed:success";
            }
            @Override public long latestRunId() {
                return polls.get() == 0 ? 10L : 11L;
            }
            @Override public VerifiedReleaseGate.Asset latestAsset() {
                if (polls.get() < 3) {
                    return new VerifiedReleaseGate.Asset("SourceHub-v2.2.0.apk", oldUrl, 40_000_000L, "v2.2.0",
                            "", "uploaded", "2026-12-20T21:00:00Z");
                }
                return new VerifiedReleaseGate.Asset("SourceHub-v2.2.1.apk", freshUrl, 41_000_000L, "v2.2.1",
                        "", "uploaded", "2026-12-20T22:20:00Z");
            }
            @Override public Instant startedAt() { return start; }
            @Override public void sleepMillis(long ms) { polls.incrementAndGet(); }
        }, 6, 0L);
        assertTrue(verdict.verified);
        assertTrue(verdict.chatMessage.contains(freshUrl));
        assertFalse(verdict.chatMessage.contains(oldUrl));
    }

    @Test
    public void durableFollowThroughSurvivesBargeIn() throws Exception {
        FullDuplexVoiceEngine engine = new FullDuplexVoiceEngine();
        java.util.concurrent.atomic.AtomicBoolean finished = new java.util.concurrent.atomic.AtomicBoolean(false);
        java.util.concurrent.Future<?> job = engine.submitDurableFollowThrough("follow-through", () -> {
            Thread.sleep(250);
            finished.set(true);
            return "Verified. Direct APK install: https://github.com/toniruffin27-wq/Source-Hub/releases/download/v2.2.1/SourceHub-v2.2.1.apk";
        });
        engine.bargeIn();
        engine.stop();
        job.get(3, java.util.concurrent.TimeUnit.SECONDS);
        assertTrue(finished.get());
        assertFalse(job.isCancelled());
    }

    @Test
    public void versionIsV221() throws Exception {
        File appGradle = new File("build.gradle");
        if (!appGradle.isFile()) appGradle = new File("app/build.gradle");
        String gradle = new String(Files.readAllBytes(appGradle.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(gradle.contains("versionCode 28"));
        assertTrue(gradle.contains("versionName \"2.2.1\""));
        File srcRoot = new File("src/main");
        if (!srcRoot.isDirectory()) srcRoot = new File("app/src/main");
        String na = new String(Files.readAllBytes(new File(srcRoot, "java/com/source/hub/NativeActivity.java").toPath()),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(na.contains("SourceHub v2.2.1 (vc28)"));
        assertTrue(na.contains("hydrateFromTranscript"));
        assertTrue(na.contains("submitDurableFollowThrough"));
        assertTrue(na.contains("appendCallRecapMarker"));
    }
}
