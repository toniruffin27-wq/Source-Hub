package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class ZeroPasteBridgeAndStudioVoiceTest {

    @Test
    public void liveReasoningRoutesAutomaticallyToCloudBridgeWithZeroPasting() throws Exception {
        File dir = Files.createTempDirectory("sh-zeropaste").toFile();
        MemoryStore mem = new MemoryStore(dir);
        ExecutiveJudgmentEngine eje = new ExecutiveJudgmentEngine(new AutoReviewEngine(dir), mem);

        AtomicBoolean sawBridgeConfig = new AtomicBoolean(false);
        LiveReasoningEngine.Transport mockBridgeTransport = new LiveReasoningEngine.Transport() {
            @Override
            public String streamCloud(LiveReasoningEngine.Config cfg, String sys, List<LiveReasoningEngine.Turn> h, String u,
                                      List<LiveReasoningEngine.ChatAttachment> atts, AtomicBoolean cancelled,
                                      LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) {
                assertTrue("Must use zero-paste Cloud Bridge when cloudApiKey is empty", cfg.usesCloudBridge());
                assertEquals(CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL, cfg.bridgeUrl);
                assertFalse(cfg.bridgeClientSecret.isEmpty());
                sawBridgeConfig.set(true);
                if (cb != null) cb.onSentence("Cloud Bridge answered without pasting any key.");
                return "Cloud Bridge answered without pasting any key.";
            }

            @Override
            public List<String> discoverOllamaModels(String ollamaBaseUrl) {
                return Collections.emptyList();
            }

            @Override
            public String streamOllama(String base, String model, String sys, List<LiveReasoningEngine.Turn> h, String u,
                                       AtomicBoolean cancelled, LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) {
                return "";
            }
        };

        LiveReasoningEngine engine = new LiveReasoningEngine(eje, mem, new CrossBotThreadStore(dir), mockBridgeTransport);
        LiveReasoningEngine.Config cfg = new LiveReasoningEngine.Config(
                LiveReasoningEngine.ProviderMode.AUTO, LiveReasoningEngine.CloudProvider.OPENROUTER,
                "", "", "", OllamaClient.DEFAULT_BASE_URL, "", "Eve", "Assistant", "en-US");
        assertTrue(cfg.usesCloudBridge());
        assertTrue(cfg.hasAnyCloudAccess());

        LiveReasoningEngine.ReasoningResult res = engine.reasonAndRespond(
                "Give me a quick morning briefing", false, cfg, ExecutiveJudgmentEngine.ContextSnapshot.defaults(),
                Collections.emptyList(), null, null);
        assertTrue(sawBridgeConfig.get());
        assertEquals("CLOUD_BRIDGE", res.providerUsed);
        assertEquals(LiveReasoningEngine.DEFAULT_FRONTIER_MODEL, res.modelUsed);
        assertTrue(res.finalReply.contains("Cloud Bridge"));
    }

    @Test
    public void imaginePayloadAndResponseParsingWorkCleanly() throws Exception {
        JSONObject req = LiveReasoningEngine.buildImaginePayload("Golden lotus emblem");
        assertEquals("Golden lotus emblem", req.getString("prompt"));

        String parsedUrl = LiveReasoningEngine.parseImagineResponse(
                "{\"ok\":true,\"imageUrl\":\"data:image/jpeg;base64,AAAA\",\"imageBase64\":\"AAAA\"}");
        assertEquals("data:image/jpeg;base64,AAAA", parsedUrl);

        String parsedB64Only = LiveReasoningEngine.parseImagineResponse(
                "{\"ok\":true,\"imageBase64\":\"BBBB\"}");
        assertEquals("data:image/jpeg;base64,BBBB", parsedB64Only);

        assertEquals("", LiveReasoningEngine.parseImagineResponse("{\"ok\":false,\"error\":\"err\"}"));
    }

    @Test
    public void githubCodingClientUsesZeroPasteProxyByDefaultAndSupportsCustomTokenOverride() throws Exception {
        GitHubCodingClient zeroPaste = new GitHubCodingClient("");
        assertTrue(zeroPaste.usesCloudBridge());
        assertTrue(zeroPaste.hasToken());

        JSONObject getProxy = GitHubCodingClient.buildProxyPayload("GET", "https://api.github.com/user", null);
        assertEquals("GET", getProxy.getString("method"));
        assertEquals("/user", getProxy.getString("path"));
        assertFalse(getProxy.has("body"));

        JSONObject postProxy = GitHubCodingClient.buildProxyPayload(
                "POST",
                "https://api.github.com/repos/toniruffin27-wq/Source-Hub/actions/workflows/cloud.yml/dispatches",
                "{\"ref\":\"main\"}");
        assertEquals("POST", postProxy.getString("method"));
        assertEquals("/repos/toniruffin27-wq/Source-Hub/actions/workflows/cloud.yml/dispatches", postProxy.getString("path"));
        assertEquals("main", postProxy.getJSONObject("body").getString("ref"));

        GitHubCodingClient custom = new GitHubCodingClient("ghp_custom_override");
        assertFalse(custom.usesCloudBridge());
        assertTrue(custom.hasToken());
    }

    @Test
    public void studioVoiceMappingAndVoiceTurnPayloadAndParsingMatchSpec() throws Exception {
        assertEquals("coral", VoiceEngine.mapToStudioVoice("Eve"));
        assertEquals("shimmer", VoiceEngine.mapToStudioVoice("Ara"));
        assertEquals("ash", VoiceEngine.mapToStudioVoice("Rex"));
        assertEquals("sage", VoiceEngine.mapToStudioVoice("Sal"));
        assertEquals("ballad", VoiceEngine.mapToStudioVoice("Leo"));
        assertEquals("verse", VoiceEngine.mapToStudioVoice("Una"));

        JSONObject payload = LiveReasoningEngine.buildVoiceTurnPayload(
                "Ara", "es-ES", "Be warm and concise.",
                Collections.singletonList(new LiveReasoningEngine.Turn("user", "Hola")),
                "Como estas?");
        assertEquals("openai/gpt-audio", payload.getString("model"));
        assertEquals("shimmer", payload.getString("voice"));
        assertEquals("Spanish", payload.getString("language"));
        JSONArray msgs = payload.getJSONArray("messages");
        assertEquals(2, msgs.length());
        assertEquals("Como estas?", msgs.getJSONObject(1).getString("content"));

        LiveReasoningEngine.VoiceTurnResult parsed = LiveReasoningEngine.parseVoiceTurnResponse(
                "{\"ok\":true,\"model\":\"openai/gpt-audio\",\"voice\":\"coral\",\"format\":\"mp3\",\"transcript\":\"Hello Kate!\",\"audioBase64\":\"SUQzAw==\"}");
        assertTrue(parsed.ok);
        assertEquals("openai/gpt-audio", parsed.model);
        assertEquals("coral", parsed.voice);
        assertEquals("mp3", parsed.format);
        assertEquals("Hello Kate!", parsed.transcript);
        assertEquals("SUQzAw==", parsed.audioBase64);
    }

    @Test
    public void generateVideoIntentRoutingAndCloudDispatchPayloadWorkEndToEnd() throws Exception {
        assertEquals("a golden sunrise over calm ocean waves",
                LiveReasoningEngine.extractVideoPrompt("Make me a video of a golden sunrise over calm ocean waves"));
        assertEquals("cybernetic lotus blooming",
                LiveReasoningEngine.extractVideoPrompt("create a short video with sound about cybernetic lotus blooming"));
        assertEquals("", LiveReasoningEngine.extractVideoPrompt("Tell me a bedtime story"));

        assertEquals("https://github.com/toniruffin27-wq/Source-Hub/releases/download/cloud-video-sh-1/sh-1.mp4",
                LiveReasoningEngine.extractVideoUrl("Video ready: https://github.com/toniruffin27-wq/Source-Hub/releases/download/cloud-video-sh-1/sh-1.mp4"));

        JSONObject videoInputs = CloudServices.buildCloudDispatchInputs("sh-vid-1", "golden sunrise over ocean", "video");
        assertEquals("sh-vid-1", videoInputs.getString("job_id"));
        assertEquals("golden sunrise over ocean", videoInputs.getString("task"));
        assertEquals("video", videoInputs.getString("mode"));

        File dir = Files.createTempDirectory("sh-vid-intent").toFile();
        MemoryStore mem = new MemoryStore(dir);
        ExecutiveJudgmentEngine eje = new ExecutiveJudgmentEngine(new AutoReviewEngine(dir), mem);
        LiveReasoningEngine.Transport stub = new LiveReasoningEngine.Transport() {
            @Override
            public String streamCloud(LiveReasoningEngine.Config cfg, String sys, List<LiveReasoningEngine.Turn> h, String u,
                                      List<LiveReasoningEngine.ChatAttachment> atts, AtomicBoolean cancelled,
                                      LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) {
                return "Your studio video with sound is rendering in the cloud now.";
            }
            @Override public List<String> discoverOllamaModels(String b) { return Collections.emptyList(); }
            @Override public String streamOllama(String b, String m, String s, List<LiveReasoningEngine.Turn> h, String u, AtomicBoolean c, LiveReasoningEngine.SentenceChunker ch, LiveReasoningEngine.ReasoningCallback cb) { return ""; }
        };

        AtomicReference<String> toolCalled = new AtomicReference<>("");
        AtomicReference<String> promptPassed = new AtomicReference<>("");
        LiveReasoningEngine engine = new LiveReasoningEngine(eje, mem, new CrossBotThreadStore(dir), stub);
        LiveReasoningEngine.Config cfg = new LiveReasoningEngine.Config(
                LiveReasoningEngine.ProviderMode.AUTO, LiveReasoningEngine.CloudProvider.OPENROUTER,
                "", "", "", OllamaClient.DEFAULT_BASE_URL, "", "Eve", "Assistant", "en-US");

        LiveReasoningEngine.ReasoningResult res = engine.reasonAndRespond(
                "Make me a video of golden eagles soaring at sunset",
                false, cfg, ExecutiveJudgmentEngine.ContextSnapshot.defaults(), Collections.emptyList(),
                (name, args) -> {
                    toolCalled.set(name);
                    promptPassed.set(args.optString("prompt", ""));
                    return "Video job sh-vid-99 dispatched to Ubuntu cloud runner.";
                },
                null);
        assertEquals("generate_video", toolCalled.get());
        assertEquals("golden eagles soaring at sunset", promptPassed.get());
        assertTrue(res.toolObservations.get(0).contains("generate_video"));
    }
}
