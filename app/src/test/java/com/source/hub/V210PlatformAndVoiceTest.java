package com.source.hub;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class V210PlatformAndVoiceTest {

    @Test
    public void appScaffolderGeneratesCompleteV7AndroidProjectAndRepoPayload() throws Exception {
        JSONObject payload = GitHubCodingClient.buildCreateRepoPayload("Source Finance!", "Executive budget app", true);
        assertEquals("Source-Finance", payload.getString("name"));
        assertTrue(payload.getBoolean("private"));
        assertTrue(payload.getBoolean("auto_init"));

        Map<String, String> files = AppScaffolder.generateProjectFiles("Source Finance", "Executive budget tracker");
        assertTrue(files.containsKey("settings.gradle"));
        assertTrue(files.containsKey("build.gradle"));
        assertTrue(files.containsKey("app/build.gradle"));
        assertTrue(files.containsKey("app/src/main/AndroidManifest.xml"));
        assertTrue(files.containsKey("app/src/main/res/drawable/ic_launcher.xml"));
        assertTrue(files.containsKey(".github/workflows/build.yml"));
        assertTrue(files.get("app/build.gradle").contains("arm64-v8a"));
        assertTrue(files.get(".github/workflows/build.yml").contains("gh release create"));

        String mainJava = files.get("app/src/main/java/com/source/sourcefinance/MainActivity.java");
        assertNotNull(mainJava);
        assertTrue(mainJava.contains("0xFFD6B874"));
        assertTrue(mainJava.contains("0xFFAE5B35"));
    }

    @Test
    public void botVoiceSettingsPersistsPerBotVoiceSpeedLanguageNeuralPackAndComposerHint() throws Exception {
        File dir = Files.createTempDirectory("sh-bot-settings").toFile();
        BotVoiceSettings settings = new BotVoiceSettings(dir);

        assertEquals("Ask Eve", settings.get("eve", "Eve").composerHint());
        assertEquals("Ask SEVZ", settings.get("sevz", "SEVZ").composerHint());
        assertEquals("Ask Great Source AI", settings.get("gsai", "Great Source AI").composerHint());

        settings.save(new BotVoiceSettings.BotConfig("eve", "Eve", "Una", 1.25f, "es-ES", "lessac-high"));
        settings.save(new BotVoiceSettings.BotConfig("sevz", "SEVZ", "Rex", 0.60f, "fr-FR", "ryan-high")); // clamps to 0.75

        BotVoiceSettings reloaded = new BotVoiceSettings(dir);
        BotVoiceSettings.BotConfig eve = reloaded.get("eve", "Eve");
        assertEquals("Una", eve.voiceName);
        assertEquals(1.25f, eve.speed, 0.001f);
        assertEquals("es-ES", eve.languageTag);
        assertEquals("lessac-high", eve.neuralVoiceId);

        BotVoiceSettings.BotConfig sevz = reloaded.get("sevz", "SEVZ");
        assertEquals(0.75f, sevz.speed, 0.001f);
        assertEquals("fr-FR", sevz.languageTag);
        assertEquals("ryan-high", sevz.neuralVoiceId);
    }

    @Test
    public void neuralVoiceLibraryCatalogHasVerifiedGitHubReleaseUrls() throws Exception {
        File dir = Files.createTempDirectory("sh-neural").toFile();
        NeuralVoiceLibrary lib = new NeuralVoiceLibrary(dir);
        assertTrue(NeuralVoiceLibrary.CATALOG.size() >= 6);
        for (NeuralVoiceLibrary.VoicePack pack : NeuralVoiceLibrary.CATALOG) {
            assertTrue(pack.downloadUrl().startsWith("https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/"));
            assertTrue(pack.downloadUrl().endsWith(".tar.bz2"));
            assertFalse(lib.isInstalled(pack.id));
        }
        assertNotNull(NeuralVoiceLibrary.findById("lessac-high"));
        assertNotNull(NeuralVoiceLibrary.findById("kokoro-en"));
    }

    @Test
    public void voiceMeterNormalizesAmplitudeAndZerosCleanlyWhenMuted() {
        assertEquals(0f, VoiceMeterView.normalizeRms(50.0, false), 0.0001f);
        assertEquals(0f, VoiceMeterView.normalizeRms(3000.0, true), 0.0001f);
        float live = VoiceMeterView.normalizeRms(2200.0, false);
        assertTrue("Live speech amplitude should normalize > 0.4", live > 0.4f && live <= 1.0f);

        float[] mutedBars = VoiceMeterView.computeBarHeights(0.9f, 1.0f, VoiceMeterView.BAR_COUNT, true);
        assertEquals(VoiceMeterView.BAR_COUNT, mutedBars.length);
        for (float h : mutedBars) assertEquals(0.14f, h, 0.001f);

        float[] activeBars = VoiceMeterView.computeBarHeights(0.85f, 1.2f, VoiceMeterView.BAR_COUNT, false);
        assertTrue("Center bar should vibrate taller than muted baseline", activeBars[3] > 0.5f);

        short[] loudPcm = new short[1600];
        Arrays.fill(loudPcm, (short) 2800);
        assertTrue(VoiceEngine.computeNormalizedRms(loudPcm, loudPcm.length) > 0.5f);
    }

    @Test
    public void chatTranscriptStoreSyncsBackgroundTurnsAndRichContentParsersWork() throws Exception {
        File dir = Files.createTempDirectory("sh-chat-sync").toFile();
        ChatTranscriptStore store = new ChatTranscriptStore(dir);
        store.append("eve", true, "Kate (Voice)", "Show me a picture of a golden phoenix", "", Collections.emptyList(), "");
        store.append("eve", false, "Eve", "Here is the link: https://sourcehub-bridge.sourcehub-kate.workers.dev/health", "https://example.com/phoenix.jpg", Collections.emptyList(), "trace");

        ChatTranscriptStore reloaded = new ChatTranscriptStore(dir);
        List<ChatTranscriptStore.ChatMessage> msgs = reloaded.list("eve");
        assertEquals(2, msgs.size());
        assertEquals("https://example.com/phoenix.jpg", msgs.get(1).imageUrlOrUri);

        List<String> links = LiveReasoningEngine.extractLinks(msgs.get(1).text);
        assertEquals(1, links.size());
        assertEquals("https://sourcehub-bridge.sourcehub-kate.workers.dev/health", links.get(0));
        assertEquals("a golden phoenix", LiveReasoningEngine.extractImageQuery("Show me a picture of a golden phoenix"));

        String attCtx = LiveReasoningEngine.buildAttachmentContext(Collections.singletonList(
                new LiveReasoningEngine.ChatAttachment("notes.txt", "text/plain", "content://1", "Launch checklist", "", 16)));
        assertTrue(attCtx.contains("notes.txt"));
        assertTrue(attCtx.contains("Launch checklist"));
    }

    @Test
    public void manifestDeclaresBackgroundMicrophoneAndMediaPlaybackForegroundService() throws Exception {
        File manifest = new File("src/main/AndroidManifest.xml");
        if (!manifest.isFile()) manifest = new File("app/src/main/AndroidManifest.xml");
        assertTrue(manifest.isFile());
        String xml = new String(Files.readAllBytes(manifest.toPath()), StandardCharsets.UTF_8);
        assertTrue(xml.contains("FOREGROUND_SERVICE_MICROPHONE"));
        assertTrue(xml.contains("FOREGROUND_SERVICE_MEDIA_PLAYBACK"));
        assertTrue(xml.contains(".LiveCallService"));
        assertTrue(xml.contains("microphone|mediaPlayback"));
    }

    @Test
    public void alwaysOnCloudJobQueuePersistsDispatchInputsAndSupportsCloudCancelEndpoint() throws Exception {
        File dir = Files.createTempDirectory("sh-always-on").toFile();
        CloudServices cs = new CloudServices(dir);
        assertTrue("Always-on cloud execution defaults to ON", cs.isAlwaysOnCloudEnabled());

        JSONObject inputs = CloudServices.buildCloudDispatchInputs("sh-100", "Research market trends", "research");
        assertEquals("sh-100", inputs.getString("job_id"));
        assertEquals("Research market trends", inputs.getString("task"));
        assertEquals("research", inputs.getString("mode"));

        cs.recordCloudJob("sh-100", CloudServices.DEFAULT_CLOUD_REPO, "Research market trends", "research", 998877L, "running", "Running in Ubuntu cloud");
        // Reload fresh instance to prove persistence across tablet reboot / app swipe-away
        CloudServices reloaded = new CloudServices(dir);
        assertEquals(1, reloaded.listCloudJobs().size());
        assertEquals("running", reloaded.listCloudJobs().get(0).status);
        assertEquals(998877L, reloaded.listCloudJobs().get(0).runId);

        assertEquals("https://api.github.com/repos/toniruffin27-wq/Source-Hub/actions/runs/998877/cancel",
                GitHubCodingClient.cancelRunUrl("toniruffin27-wq/Source-Hub", 998877L));

        String stopMsg = reloaded.stopAllActiveCloudJobs("");
        assertTrue(stopMsg.contains("Stopped 1"));
        assertEquals("cancelled", reloaded.listCloudJobs().get(0).status);
    }

    @Test
    public void callDurationDividerThinkModeAndDeepSearchContextWork() throws Exception {
        assertEquals("|||  Voice call · 03:26", ChatTranscriptStore.formatCallDurationDivider((3 * 60 + 26) * 1000L));

        File dir = Files.createTempDirectory("sh-think-ds").toFile();
        LiveReasoningEngine lre = new LiveReasoningEngine(
                new ExecutiveJudgmentEngine(new AutoReviewEngine(dir), new MemoryStore(dir)),
                new MemoryStore(dir), new CrossBotThreadStore(dir));
        LiveReasoningEngine.Config cfg = new LiveReasoningEngine.Config(
                LiveReasoningEngine.ProviderMode.AUTO, LiveReasoningEngine.CloudProvider.OPENROUTER,
                "", "", "", OllamaClient.DEFAULT_BASE_URL, "", "Eve", "Assistant", "en-US", true, true);
        String sys = lre.buildSystemPrompt(cfg, null);
        assertTrue(sys.contains("Think Mode is ON"));
        assertTrue(sys.contains("DeepSearch is ON"));

        String dsCtx = LiveReasoningEngine.formatDeepSearchContext(Collections.singletonList(
                new LiveReasoningEngine.SearchSource("Galaxy Tab S11", "https://example.com/tab", "11-inch OLED tablet")));
        assertTrue(dsCtx.contains("Live DeepSearch Sources (1)"));
        assertTrue(dsCtx.contains("https://example.com/tab"));
    }

}
