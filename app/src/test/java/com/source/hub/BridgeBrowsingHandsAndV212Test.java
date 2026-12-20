package com.source.hub;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.*;

public class BridgeBrowsingHandsAndV212Test {

    @Test
    public void bridgeWebClientValidatesPublicUrlsAndBlocksSsrf() {
        assertTrue(BridgeWebClient.isValidPublicUrl("https://example.com"));
        assertTrue(BridgeWebClient.isValidPublicUrl("https://api.github.com/search/repositories?q=android"));
        assertTrue(BridgeWebClient.isValidPublicUrl("http://iana.org/domains"));

        assertFalse(BridgeWebClient.isValidPublicUrl("http://127.0.0.1/admin"));
        assertFalse(BridgeWebClient.isValidPublicUrl("http://localhost:8080/secret"));
        assertFalse(BridgeWebClient.isValidPublicUrl("http://10.0.0.5/internal"));
        assertFalse(BridgeWebClient.isValidPublicUrl("http://192.168.1.1/router"));
        assertFalse(BridgeWebClient.isValidPublicUrl("http://172.16.0.1/meta"));
        assertFalse(BridgeWebClient.isValidPublicUrl("http://169.254.169.254/latest/meta-data"));
        assertFalse(BridgeWebClient.isValidPublicUrl("file:///etc/passwd"));
        assertFalse(BridgeWebClient.isValidPublicUrl("ftp://example.com/file.zip"));
        assertFalse(BridgeWebClient.isValidPublicUrl(""));
    }

    @Test
    public void downloadedFileAttachmentTagsParseAndFormatCleanly() throws Exception {
        File dir = Files.createTempDirectory("sh-dl-test").toFile();
        File apk = new File(dir, "SourceHub-v2.1.2.apk");
        Files.write(apk.toPath(), new byte[]{1, 2, 3, 4});

        BridgeWebClient.DownloadResult dl = new BridgeWebClient.DownloadResult(
                true, apk, "SourceHub-v2.1.2.apk", "application/vnd.android.package-archive",
                24_500_000L, "https://github.com/toniruffin27-wq/Source-Hub/releases/download/v2.1.2/SourceHub-v2.1.2.apk", "");
        String tag = dl.toAttachmentTag();
        assertTrue(tag.startsWith("FILE|SourceHub-v2.1.2.apk|24500000|"));

        BridgeWebClient.FileAttachmentMeta meta = BridgeWebClient.parseFileAttachmentTag(tag);
        assertNotNull(meta);
        assertEquals("SourceHub-v2.1.2.apk", meta.filename);
        assertEquals(24_500_000L, meta.bytes);
        assertTrue(meta.isApk());
        assertEquals("23.37 MB", BridgeWebClient.formatFileSize(meta.bytes));
        assertEquals("512 B", BridgeWebClient.formatFileSize(512));
        assertEquals("2.0 KB", BridgeWebClient.formatFileSize(2048));
    }

    @Test
    public void multiProjectAndMultiChatSessionsPreserveIndependentHistories() throws Exception {
        File dir = Files.createTempDirectory("sh-sessions-test").toFile();
        ChatTranscriptStore store = new ChatTranscriptStore(dir);

        ChatTranscriptStore.ChatSession chat1 = store.createSession("Morning Ideas", "eve", false);
        ChatTranscriptStore.ChatSession proj1 = store.createSession("SourceHub Launch", "eve", true);
        assertEquals(2, store.listSessions().size());
        assertTrue(proj1.isProject);
        assertFalse(chat1.isProject);

        store.append(chat1.sessionId, true, "Kate", "Let's brainstorm names", "", null, "");
        store.append(proj1.sessionId, true, "Kate", "Check the release APK", "", null, "");

        List<ChatTranscriptStore.ChatMessage> chat1Msgs = store.list(chat1.sessionId);
        List<ChatTranscriptStore.ChatMessage> proj1Msgs = store.list(proj1.sessionId);
        assertEquals(1, chat1Msgs.size());
        assertEquals(1, proj1Msgs.size());
        assertEquals("Let's brainstorm names", chat1Msgs.get(0).text);
        assertEquals("Check the release APK", proj1Msgs.get(0).text);

        store.renameSession(chat1.sessionId, "Renamed Ideas");
        assertEquals("Renamed Ideas", store.getSession(chat1.sessionId).title);
    }

    @Test
    public void liveReasoningSystemPromptIncludesNaturalFlowAndNewBridgeTools() throws Exception {
        File dir = Files.createTempDirectory("sh-prompt-test").toFile();
        LiveReasoningEngine engine = new LiveReasoningEngine(
                new ExecutiveJudgmentEngine(new AutoReviewEngine(dir), new MemoryStore(dir)), new MemoryStore(dir), new CrossBotThreadStore(dir));
        LiveReasoningEngine.Config cfg = new LiveReasoningEngine.Config(
                LiveReasoningEngine.ProviderMode.AUTO, LiveReasoningEngine.CloudProvider.OPENROUTER,
                "", "", "", OllamaClient.DEFAULT_BASE_URL, "", "Eve", "Assistant", "en-US");
        assertEquals(LiveReasoningEngine.DEFAULT_FRONTIER_MODEL, cfg.effectiveCloudModel());

        String prompt = engine.buildSystemPrompt(cfg, null);
        assertTrue(prompt.contains("web_fetch"));
        assertTrue(prompt.contains("browser_hands"));
        assertTrue(prompt.contains("web_download"));
        assertTrue(prompt.contains("github_research"));
        assertTrue(prompt.contains("Warm, direct, real-time back-and-forth tone"));
        assertTrue(prompt.contains("Continuous multi-turn memory"));
    }

    @Test
    public void appManagerTargetsIncludeAllFourEcosystemApps() {
        assertEquals(4, AppManagerPipeline.TARGETS.length);
        assertEquals("SEVZ", AppManagerPipeline.findByNameOrRepo("sevz").displayName);
        assertEquals("SourceBots", AppManagerPipeline.findByNameOrRepo("sourcebots").displayName);
        assertEquals("Great Source AI", AppManagerPipeline.findByNameOrRepo("great source ai").displayName);
        assertEquals("SourceHub", AppManagerPipeline.findByNameOrRepo("sourcehub").displayName);
    }

    @Test
    public void v213HasZeroRetiredModelIdsAndMigratesSavedOverrides() throws Exception {
        String retiredClaude = "anthropic/" + "claude-sonnet" + "-4";
        String retiredGemini = "google/" + "gemini-2.5" + "-flash";
        File root = new File("src/main");
        if (!root.isDirectory()) root = new File("app/src/main");
        assertTrue("app/src/main must be locatable", root.isDirectory());
        List<File> files = new java.util.ArrayList<>();
        collect(root, files);
        assertTrue(files.size() > 5);
        for (File f : files) {
            String txt = new String(Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8);
            assertFalse(f + " references retired " + retiredClaude, containsExactModelId(txt, retiredClaude));
            assertFalse(f + " references retired " + retiredGemini, containsExactModelId(txt, retiredGemini));
        }
        String brain = new String(Files.readAllBytes(new File(root, "java/com/source/hub/NativeActivity.java").toPath()), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(brain.contains("anthropic/claude-haiku-4.5"));
        assertTrue(brain.contains("google/gemini-2.5-flash-lite"));
        assertTrue(brain.contains("openai/gpt-4o"));
        assertEquals("anthropic/claude-haiku-4.5", LiveReasoningEngine.Config.migrateRetiredModel(retiredClaude));
        assertEquals("google/gemini-2.5-flash-lite", LiveReasoningEngine.Config.migrateRetiredModel(retiredGemini));
        assertEquals("source-frontier", LiveReasoningEngine.Config.migrateRetiredModel("source-frontier"));
        assertEquals("anthropic/claude-haiku-4.5", LiveReasoningEngine.CloudProvider.OPENROUTER.defaultModel);
        assertEquals("source-frontier", LiveReasoningEngine.DEFAULT_FRONTIER_MODEL);
    }

    /** True if id appears as a whole model ID (not as a prefix of e.g. ...-flash-lite). */
    private static boolean containsExactModelId(String txt, String id) {
        int i = txt.indexOf(id);
        while (i >= 0) {
            int end = i + id.length();
            char c = end < txt.length() ? txt.charAt(end) : '"';
            if (!(Character.isLetterOrDigit(c) || c == '-' || c == '.' || c == '_' || c == ':')) return true;
            i = txt.indexOf(id, i + 1);
        }
        return false;
    }

    private static void collect(File dir, List<File> out) {
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            if (k.isDirectory()) collect(k, out);
            else out.add(k);
        }
    }
}
