package com.source.hub;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

/**
 * Comprehensive verification suite for SourceHub v2.2.0 (vc27):
 *  - 84+ voice catalog (zero duplicate IDs, valid engines, Gork + Studio + Kokoro + Google)
 *  - All 11 conversational modes + all 11 languages + prompt directive injection
 *  - Full-Duplex S2S engine state machine, barge-in cancellation, Realtime/Bridge payloads
 *  - 2-Minute neural voice cloning WAV header, 120s cap, ElevenLabs/Termux payloads, persistence
 *  - Dynamic all-repo discovery (core 4 + Source Music + new repos), AppScaffolder, AI edit helper
 *  - Standing rules (zero FLAG_SECURE, zero UNTESTED, zero Google SpeechRecognizer, v2.2.0 / vc27)
 */
public class UpgradeV220Test {

    @Test
    public void testVoiceCatalogHas80PlusUniqueRealVoices() {
        assertTrue("Expected >= 80 voices, got " + VoiceCatalog.ALL_VOICES.size(),
                VoiceCatalog.ALL_VOICES.size() >= 80);
        Set<String> ids = new HashSet<>();
        boolean foundGork = false;
        boolean foundEve = false;
        for (VoiceCatalog.VoiceItem v : VoiceCatalog.ALL_VOICES) {
            assertNotNull(v.id);
            assertFalse(v.id.trim().isEmpty());
            assertTrue("Duplicate voice id: " + v.id, ids.add(v.id));
            assertNotNull(v.displayName);
            assertFalse(v.displayName.trim().isEmpty());
            assertFalse(v.backendVoice.trim().isEmpty());
            String norm = ExtraVoices.normalizeEngine(v.engine);
            assertEquals(v.engine, norm);
            if ("char:gork".equals(v.id)) foundGork = true;
            if ("studio:eve".equals(v.id)) foundEve = true;
        }
        assertTrue("Catalog must include Gork", foundGork);
        assertTrue("Catalog must include Eve", foundEve);
        assertEquals(6, VoiceCatalog.countByCategory(VoiceCatalog.CAT_STUDIO));
        assertEquals(24, VoiceCatalog.countByCategory(VoiceCatalog.CAT_CHARACTER));
        assertEquals(24, VoiceCatalog.countByCategory(VoiceCatalog.CAT_KOKORO));
        assertEquals(30, VoiceCatalog.countByCategory(VoiceCatalog.CAT_GOOGLE));
        assertFalse(VoiceCatalog.filter(VoiceCatalog.CAT_ALL, "gork").isEmpty());
        assertFalse(VoiceCatalog.filter(VoiceCatalog.CAT_GOOGLE, "chirp").isEmpty());
    }

    @Test
    public void testAll11ModesAnd11LanguagesAndDirective() {
        assertEquals(11, VoiceProsody.MODES.size());
        assertEquals(11, VoiceProsody.SUPPORTED_LANGUAGES.size());
        String[] expectedModes = {
                "Assistant", "Therapist", "Meditation", "Storyteller", "Motivation",
                "Debate", "Kids", "Romantic", "Conspiracy", "Unhinged", "Custom"
        };
        for (String m : expectedModes) {
            assertTrue("Missing mode: " + m, VoiceProsody.MODES.containsKey(m));
        }
        String directive = VoiceProsody.buildModeAndLanguageDirective("Custom", "Speak like a royal strategist", "es-ES");
        assertTrue(directive.contains("Custom"));
        assertTrue(directive.contains("Speak like a royal strategist"));
        assertTrue(directive.contains("Spanish"));
        assertTrue(directive.contains("es-ES"));
    }

    @Test
    public void testFullDuplexS2SEngineStateBargeInAndPayloads() throws Exception {
        assertEquals(FullDuplexVoiceEngine.TRANSPORT_BRIDGE_S2S, FullDuplexVoiceEngine.selectTransport(""));
        assertEquals(FullDuplexVoiceEngine.TRANSPORT_BRIDGE_S2S, FullDuplexVoiceEngine.selectTransport(null));
        assertEquals(FullDuplexVoiceEngine.TRANSPORT_OPENAI_REALTIME,
                FullDuplexVoiceEngine.selectTransport("sk-proj-1234567890abcdefghij"));

        JSONObject session = FullDuplexVoiceEngine.buildRealtimeSessionUpdateJson("Eve", "Debate", "en-US", "");
        assertEquals("session.update", session.getString("type"));
        JSONObject sessObj = session.getJSONObject("session");
        assertEquals("pcm16", sessObj.getString("input_audio_format"));
        assertEquals("pcm16", sessObj.getString("output_audio_format"));
        assertEquals("server_vad", sessObj.getJSONObject("turn_detection").getString("type"));
        assertEquals(FullDuplexVoiceEngine.LOW_LATENCY_SILENCE_MS,
                sessObj.getJSONObject("turn_detection").getInt("silence_duration_ms"));

        JSONObject cancel = FullDuplexVoiceEngine.buildRealtimeCancelJson();
        assertEquals("response.cancel", cancel.getString("type"));

        JSONObject append = FullDuplexVoiceEngine.buildRealtimeAudioAppendJson(new byte[]{1, 2, 3, 4});
        assertEquals("input_audio_buffer.append", append.getString("type"));
        assertFalse(append.getString("audio").isEmpty());

        JSONObject bridge = FullDuplexVoiceEngine.buildBridgeS2SPayload("Hello", "Eve", "Storyteller", "fr-FR", "Base prompt", "Found sunset photo");
        assertTrue(bridge.getBoolean("fullDuplex"));
        assertTrue(bridge.getBoolean("lowLatency"));
        assertTrue(bridge.getString("system").contains("Storyteller"));
        assertTrue(bridge.getString("system").contains("French"));
        assertTrue(bridge.getString("system").contains("Found sunset photo"));

        FullDuplexVoiceEngine engine = new FullDuplexVoiceEngine();
        assertEquals(FullDuplexVoiceEngine.State.IDLE, engine.getState());
        AtomicBoolean hookCalled = new AtomicBoolean(false);
        engine.setExternalBargeInHook(() -> hookCalled.set(true));
        int genBefore = engine.getTurnGeneration();
        Future<?> bg = engine.submitBackgroundReasoning("web", () -> {
            Thread.sleep(200);
            return "ok";
        });
        engine.bargeIn();
        assertTrue("Barge-in hook must fire", hookCalled.get());
        assertTrue("Turn generation must increment on barge-in", engine.getTurnGeneration() > genBefore);
        assertTrue("Background reasoning must cancel on barge-in", bg.isCancelled() || bg.isDone());
        engine.stop();
        assertEquals(FullDuplexVoiceEngine.State.IDLE, engine.getState());
    }

    @Test
    public void testVoiceCloningWavHeaderCapPayloadsAndPersistence() throws Exception {
        byte[] header = VoiceCloningEngine.buildWavHeader(32000, 16000, 1, 16);
        assertEquals(44, header.length);
        assertEquals('R', header[0]);
        assertEquals('I', header[1]);
        assertEquals('F', header[2]);
        assertEquals('F', header[3]);
        assertEquals('W', header[8]);
        assertEquals('A', header[9]);
        assertEquals('V', header[10]);
        assertEquals('E', header[11]);

        assertEquals(120, VoiceCloningEngine.MAX_SAMPLE_SECONDS);
        assertEquals(120, VoiceCloningEngine.clampDurationSeconds(180));
        assertEquals(0, VoiceCloningEngine.clampDurationSeconds(-5));
        assertEquals(45, VoiceCloningEngine.clampDurationSeconds(45));

        JSONObject elTts = VoiceCloningEngine.buildElevenLabsTtsPayload("Hello Kate");
        assertEquals("Hello Kate", elTts.getString("text"));
        assertEquals("eleven_multilingual_v2", elTts.getString("model_id"));

        JSONObject txClone = VoiceCloningEngine.buildTermuxClonePayload("Kate Sovereign", new byte[]{0, 1, 2});
        assertEquals("Kate Sovereign", txClone.getString("name"));
        assertFalse(txClone.getString("sample_wav_base64").isEmpty());

        JSONObject txTts = VoiceCloningEngine.buildTermuxTtsPayload("v1", "Test", "/tmp/a.wav");
        assertEquals("v1", txTts.getString("voice_id"));
        assertEquals("/tmp/a.wav", txTts.getString("speaker_wav"));

        File tmpDir = Files.createTempDirectory("sh_clone_test").toFile();
        VoiceCloningEngine vce = new VoiceCloningEngine(tmpDir);
        VoiceCloningEngine.ClonedVoice cv = new VoiceCloningEngine.ClonedVoice(
                "clone_kate1", "Kate Sovereign", VoiceCloningEngine.BACKEND_LOCAL_PROFILE,
                "", "/tmp/sample.wav", 95, System.currentTimeMillis());
        vce.saveClone(cv);
        assertEquals(1, vce.listClones().size());
        assertNotNull(vce.findCloneById("clone_kate1"));
        assertEquals("Kate Sovereign", vce.findCloneById("clone_kate1").name);
        assertTrue(vce.deleteClone("clone_kate1"));
        assertTrue(vce.listClones().isEmpty());
    }

    @Test
    public void testDynamicAllRepoDiscoveryAndScaffolderAndAiEditHelpers() {
        // Zero-paste Cloudflare Bridge guarantees GitHub access even with empty pasted PAT
        GitHubCodingClient gh = new GitHubCodingClient("");
        assertTrue("GitHubCodingClient must use zero-paste Cloudflare Bridge", gh.usesCloudBridge());
        assertTrue("hasToken must be true via bridge", gh.hasToken());

        // Dynamic merge includes core 4 + Source Music + any brand-new repo with zero duplicates
        List<GitHubCodingClient.RepoInfo> mockRepos = new ArrayList<>();
        GitHubCodingClient.parseRepoArray(
                "[{\"full_name\":\"toniruffin27-wq/Source-Hub\",\"name\":\"Source-Hub\",\"default_branch\":\"main\",\"private\":false},"
                        + "{\"full_name\":\"toniruffin27-wq/source-music\",\"name\":\"source-music\",\"default_branch\":\"main\",\"private\":true},"
                        + "{\"full_name\":\"toniruffin27-wq/source-finance\",\"name\":\"source-finance\",\"default_branch\":\"main\",\"private\":true}]",
                mockRepos);
        assertEquals(3, mockRepos.size());

        List<AppManagerPipeline.AppTarget> merged = AppManagerPipeline.mergeTargetsWithAccountRepos(mockRepos);
        assertEquals("Expected 4 core + 2 new repos = 6 unique targets", 6, merged.size());
        Set<String> seen = new HashSet<>();
        boolean hasMusic = false;
        boolean hasFinance = false;
        for (AppManagerPipeline.AppTarget t : merged) {
            assertTrue("Duplicate repo target: " + t.repo, seen.add(t.repo.toLowerCase()));
            if ("toniruffin27-wq/source-music".equalsIgnoreCase(t.repo)) hasMusic = true;
            if ("toniruffin27-wq/source-finance".equalsIgnoreCase(t.repo)) hasFinance = true;
        }
        assertTrue("Must dynamically include source-music", hasMusic);
        assertTrue("Must dynamically include new repos", hasFinance);

        // AppScaffolder generates complete Android Gradle + CI project for brand-new apps
        assertEquals("source-finance", AppScaffolder.repoSlugFor("Source Finance"));
        assertTrue(AppScaffolder.generateProjectFiles("Source Finance", "Budget tracker").containsKey("app/build.gradle"));
        assertEquals("code here", GitHubCodingClient.stripCodeFences("```java\ncode here\n```"));
    }

    @Test
    public void testStandingRulesAndV220Version() throws Exception {
        File root = new File(".").getAbsoluteFile();
        File appGradle = new File(root, "build.gradle");
        if (!appGradle.exists()) appGradle = new File(root, "app/build.gradle");
        String gradleText = new String(Files.readAllBytes(appGradle.toPath()), StandardCharsets.UTF_8);
        assertTrue(gradleText.contains("versionCode 27"));
        assertTrue(gradleText.contains("versionName \"2.2.0\""));

        File srcDir = new File(appGradle.getParentFile(), "src/main/java/com/source/hub");
        File[] files = srcDir.listFiles((d, name) -> name.endsWith(".java"));
        assertNotNull(files);
        for (File f : files) {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            assertFalse("FLAG_SECURE forbidden in " + f.getName(), text.contains("FLAG_SECURE"));
            assertFalse("UNTESTED forbidden in " + f.getName(), text.contains("UNTESTED"));
            assertFalse("Google SpeechRecognizer forbidden in " + f.getName(), text.contains("android.speech.SpeechRecognizer"));
        }
    }
}
