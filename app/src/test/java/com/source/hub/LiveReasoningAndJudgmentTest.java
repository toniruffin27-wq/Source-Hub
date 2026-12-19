package com.source.hub;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class LiveReasoningAndJudgmentTest {

    @Test
    public void sentenceChunkerSplitsStreamingTokensIntoSentencesAndFlushes() {
        LiveReasoningEngine.SentenceChunker chunker = new LiveReasoningEngine.SentenceChunker();
        List<String> emitted = new ArrayList<>();
        String[] tokens = {"Good morning Kate. ", "Your Cloudflare bridge is live and healthy! ", "Ready for the next step?"};
        for (String t : tokens) {
            emitted.addAll(chunker.feed(t));
        }
        String rem = chunker.flush();
        if (!rem.isEmpty()) emitted.add(rem);

        assertEquals(3, emitted.size());
        assertEquals("Good morning Kate.", emitted.get(0));
        assertEquals("Your Cloudflare bridge is live and healthy!", emitted.get(1));
        assertEquals("Ready for the next step?", emitted.get(2));
    }

    @Test
    public void providerFallbackOrderCloudToOllamaToOnDevice() throws Exception {
        File dir = Files.createTempDirectory("sh-reason-fb").toFile();
        MemoryStore mem = new MemoryStore(dir);
        mem.add("Kate prefers crisp executive formatting");
        ExecutiveJudgmentEngine eje = new ExecutiveJudgmentEngine(new AutoReviewEngine(dir), mem);

        // 1. Cloud fails -> falls back to Local Ollama
        LiveReasoningEngine.Transport cloudFailsOllamaWorks = new LiveReasoningEngine.Transport() {
            @Override
            public String streamCloud(LiveReasoningEngine.Config cfg, String sys, List<LiveReasoningEngine.Turn> h, String u,
                                      List<LiveReasoningEngine.ChatAttachment> atts, AtomicBoolean cancelled,
                                      LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) {
                throw new RuntimeException("Simulated cloud offline");
            }
            @Override
            public List<String> discoverOllamaModels(String ollamaBaseUrl) {
                return Arrays.asList("mistral:7b", "deepseek-r1:8b");
            }
            @Override
            public String streamOllama(String base, String model, String sys, List<LiveReasoningEngine.Turn> h, String u,
                                       AtomicBoolean cancelled, LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) {
                assertEquals("deepseek-r1:8b", model);
                assertTrue("System prompt must inject relevant memory", sys.contains("crisp executive formatting"));
                if (cb != null) cb.onSentence("Running locally on DeepSeek.");
                return "Running locally on DeepSeek.";
            }
        };

        LiveReasoningEngine engine = new LiveReasoningEngine(eje, mem, new CrossBotThreadStore(dir), cloudFailsOllamaWorks);
        LiveReasoningEngine.Config cfg = new LiveReasoningEngine.Config(
                LiveReasoningEngine.ProviderMode.AUTO, LiveReasoningEngine.CloudProvider.OPENROUTER,
                "test-key", "", "", OllamaClient.DEFAULT_BASE_URL, "", "Eve", "Assistant", "en-US");
        LiveReasoningEngine.ReasoningResult r1 = engine.reasonAndRespond(
                "Explain executive formatting", true, cfg, ExecutiveJudgmentEngine.ContextSnapshot.defaults(),
                Collections.emptyList(), null, null);
        assertEquals("LOCAL_OLLAMA", r1.providerUsed);
        assertEquals("deepseek-r1:8b", r1.modelUsed);
        assertEquals(2, engine.getHistorySnapshot().size());

        // 2. Both Cloud and Ollama fail -> falls back cleanly to On-Device Structured Reasoner
        LiveReasoningEngine.Transport bothFail = new LiveReasoningEngine.Transport() {
            @Override public String streamCloud(LiveReasoningEngine.Config c, String s, List<LiveReasoningEngine.Turn> h, String u, List<LiveReasoningEngine.ChatAttachment> a, AtomicBoolean x, LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) { throw new RuntimeException("offline"); }
            @Override public List<String> discoverOllamaModels(String b) { return Collections.emptyList(); }
            @Override public String streamOllama(String b, String m, String s, List<LiveReasoningEngine.Turn> h, String u, AtomicBoolean x, LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) { throw new RuntimeException("offline"); }
        };
        LiveReasoningEngine engine2 = new LiveReasoningEngine(eje, mem, new CrossBotThreadStore(dir), bothFail);
        LiveReasoningEngine.ReasoningResult r2 = engine2.reasonAndRespond(
                "Check status and organize notes", true, cfg, ExecutiveJudgmentEngine.ContextSnapshot.defaults(),
                Collections.emptyList(), null, null);
        assertEquals("ON_DEVICE_FALLBACK", r2.providerUsed);
        assertFalse(r2.finalReply.isEmpty());
    }

    @Test
    public void reactToolLoopExecutesToolAndContinuesReasoning() throws Exception {
        File dir = Files.createTempDirectory("sh-react").toFile();
        ExecutiveJudgmentEngine eje = new ExecutiveJudgmentEngine(new AutoReviewEngine(dir), new MemoryStore(dir));
        AtomicInteger callCount = new AtomicInteger(0);

        LiveReasoningEngine.Transport reactTransport = new LiveReasoningEngine.Transport() {
            @Override
            public String streamCloud(LiveReasoningEngine.Config cfg, String sys, List<LiveReasoningEngine.Turn> h, String u,
                                      List<LiveReasoningEngine.ChatAttachment> atts, AtomicBoolean cancelled,
                                      LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) {
                if (callCount.getAndIncrement() == 0) {
                    return "{\"tool_call\":{\"tool\":\"cloud_status\",\"args\":{}}}";
                }
                assertTrue("Second reasoning pass must receive tool observation", u.contains("HTTP 200"));
                return "Your Cloudflare bridge is live and returned HTTP 200.";
            }
            @Override public List<String> discoverOllamaModels(String b) { return Collections.emptyList(); }
            @Override public String streamOllama(String b, String m, String s, List<LiveReasoningEngine.Turn> h, String u, AtomicBoolean x, LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) { return ""; }
        };

        LiveReasoningEngine engine = new LiveReasoningEngine(eje, new MemoryStore(dir), new CrossBotThreadStore(dir), reactTransport);
        LiveReasoningEngine.Config cfg = new LiveReasoningEngine.Config(
                LiveReasoningEngine.ProviderMode.CLOUD_FRONTIER, LiveReasoningEngine.CloudProvider.OPENROUTER,
                "key-123", "", "", OllamaClient.DEFAULT_BASE_URL, "", "Eve", "Assistant", "en-US");

        LiveReasoningEngine.ReasoningResult res = engine.reasonAndRespond(
                "Check if my Cloudflare bridge is healthy", true, cfg,
                ExecutiveJudgmentEngine.ContextSnapshot.defaults(), Collections.emptyList(),
                (tool, args) -> "cloud_status".equals(tool) ? "HTTP 200 OK" : "", null);

        assertEquals(1, res.toolObservations.size());
        assertTrue(res.finalReply.contains("HTTP 200"));
    }

    @Test
    public void bargeInCancelsActiveReasoningStream() throws Exception {
        File dir = Files.createTempDirectory("sh-barge").toFile();
        ExecutiveJudgmentEngine eje = new ExecutiveJudgmentEngine(new AutoReviewEngine(dir), new MemoryStore(dir));
        LiveReasoningEngine[] ref = new LiveReasoningEngine[1];

        LiveReasoningEngine.Transport bargeTransport = new LiveReasoningEngine.Transport() {
            @Override
            public String streamCloud(LiveReasoningEngine.Config cfg, String sys, List<LiveReasoningEngine.Turn> h, String u,
                                      List<LiveReasoningEngine.ChatAttachment> atts, AtomicBoolean cancelled,
                                      LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) {
                ref[0].cancelActiveStream();
                assertTrue(cancelled.get());
                return "";
            }
            @Override public List<String> discoverOllamaModels(String b) { return Collections.emptyList(); }
            @Override public String streamOllama(String b, String m, String s, List<LiveReasoningEngine.Turn> h, String u, AtomicBoolean x, LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) { return ""; }
        };

        ref[0] = new LiveReasoningEngine(eje, new MemoryStore(dir), new CrossBotThreadStore(dir), bargeTransport);
        LiveReasoningEngine.Config cfg = new LiveReasoningEngine.Config(
                LiveReasoningEngine.ProviderMode.CLOUD_FRONTIER, LiveReasoningEngine.CloudProvider.OPENROUTER,
                "key", "", "", OllamaClient.DEFAULT_BASE_URL, "", "Eve", "Assistant", "en-US");
        LiveReasoningEngine.ReasoningResult r = ref[0].reasonAndRespond("Tell me a long story", true, cfg,
                ExecutiveJudgmentEngine.ContextSnapshot.defaults(), Collections.emptyList(), null, null);
        assertTrue(r.cancelled);
    }

    @Test
    public void executiveJudgmentDecomposesGatesConsequentialLearnsMemoryAndReportsHonestBlockers() throws Exception {
        File dir = Files.createTempDirectory("sh-eje").toFile();
        MemoryStore mem = new MemoryStore(dir);
        ExecutiveJudgmentEngine eje = new ExecutiveJudgmentEngine(new AutoReviewEngine(dir), mem);

        // Multi-step reversible project -> autonomous execute + preference learned into memory
        ExecutiveJudgmentEngine.Analysis multi = eje.analyze(
                "Always use dark bronze accents, then check my cloud bridge and then summarize my notes",
                true, ExecutiveJudgmentEngine.ContextSnapshot.defaults());
        assertEquals(ExecutiveJudgmentEngine.Reversibility.REVERSIBLE_AUTONOMOUS, multi.reversibility);
        assertEquals(ExecutiveJudgmentEngine.ActionPosture.AUTONOMOUS_EXECUTE, multi.posture);
        assertFalse(multi.requiresSpokenConfirmation);
        assertTrue(multi.subSteps.size() >= 2);
        assertFalse(multi.learnedPreferences.isEmpty());
        assertFalse(mem.list().isEmpty());

        // Consequential external send -> pauses for one crisp spoken confirmation
        ExecutiveJudgmentEngine.Analysis ext = eje.analyze(
                "Send email to kingdomofkate@gmail.com saying the build is ready",
                true, ExecutiveJudgmentEngine.ContextSnapshot.defaults());
        assertEquals(ExecutiveJudgmentEngine.Reversibility.CONSEQUENTIAL_CONFIRM, ext.reversibility);
        assertEquals(ExecutiveJudgmentEngine.ActionPosture.CONFIRM_SPOKEN_ONCE, ext.posture);
        assertTrue(ext.requiresSpokenConfirmation);
        assertFalse(ext.spokenConfirmationPrompt.isEmpty());

        // Honest blocker when GitHub token is missing for new app creation
        ExecutiveJudgmentEngine.Analysis blockedCred = eje.analyze(
                "Build me a new app called Source Finance",
                true, new ExecutiveJudgmentEngine.ContextSnapshot(false, false, false, true, false, "Eve"));
        assertFalse(blockedCred.honestBlockers.isEmpty());
        assertTrue(blockedCred.honestBlockers.get(0).contains("GitHub"));
    }

    @Test
    public void cloudServicesPreWiresKatesLiveCloudflareBridgeUrl() throws Exception {
        File dir = Files.createTempDirectory("sh-cf-bridge").toFile();
        CloudServices cs = new CloudServices(dir);
        assertEquals("https://sourcehub-bridge.sourcehub-kate.workers.dev",
                cs.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL));
        assertTrue(cs.getHonestStatuses(true).get("4. Hosted Agent Email & Public Webhook")
                .contains("https://sourcehub-bridge.sourcehub-kate.workers.dev"));

        // Remains editable by Kate
        cs.setEndpoint(CloudServices.KEY_EMAIL_WEBHOOK_URL, "https://custom.workers.dev", "tok");
        assertEquals("https://custom.workers.dev", cs.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL));
    }
}
