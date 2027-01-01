package com.source.hub;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** v2.3.0: speech model downloads on demand with a pinned SHA-256; release builds need signing secrets. */
public class AsrOnDemandTest {

    @Test
    public void modelDownloadIsPinnedToReleaseAndSha256() {
        assertTrue(AsrPhrases.MODEL_URL.startsWith("https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/"));
        assertTrue(AsrPhrases.MODEL_URL.endsWith(AsrPhrases.MODEL_ID + ".tar.bz2"));
        assertTrue(AsrPhrases.MODEL_SHA256.matches("[0-9a-f]{64}"));
        assertTrue(AsrModelDownloader.matchesPinnedSha(AsrPhrases.MODEL_SHA256));
        assertTrue(AsrModelDownloader.matchesPinnedSha(AsrPhrases.MODEL_SHA256.toUpperCase()));
        assertFalse(AsrModelDownloader.matchesPinnedSha("deadbeef"));
        assertFalse(AsrModelDownloader.matchesPinnedSha(null));
    }

    @Test
    public void hydrationChecksRequiredFilesAndVerifiedStamp() throws Exception {
        File dir = Files.createTempDirectory("hub-asr-test").toFile();
        try {
            assertFalse(HydrationManager.isHydrated(dir));
            File model = HydrationManager.modelDir(dir);
            model.mkdirs();
            for (String name : AsrPhrases.REQUIRED) {
                Files.write(new File(model, name).toPath(), new byte[]{1, 2, 3});
            }
            assertFalse("stamp is required", HydrationManager.isHydrated(dir));
            Files.write(HydrationManager.stamp(dir).toPath(), "ok".getBytes(StandardCharsets.UTF_8));
            assertTrue(HydrationManager.isHydrated(dir));
            new File(model, "tokens.txt").delete();
            assertFalse("all required files must exist", HydrationManager.isHydrated(dir));
        } finally {
            AsrModelDownloader.deleteTree(dir);
        }
    }

    @Test
    public void sha256FileMatchesKnownDigest() throws Exception {
        File f = File.createTempFile("hub-sha", ".txt");
        try {
            Files.write(f.toPath(), "abc".getBytes(StandardCharsets.UTF_8));
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", HydrationManager.sha256File(f));
        } finally {
            f.delete();
        }
    }

    @Test
    public void workflowDoesNotBundleModelAndReleaseHasNoDebugFallback() throws Exception {
        File appDir = new File("src/main").isDirectory() ? new File(".") : new File("app");
        File workflow = new File(appDir, "../.github/workflows/blank.yml");
        assertTrue("workflow exists", workflow.isFile());
        String wf = new String(Files.readAllBytes(workflow.toPath()), StandardCharsets.UTF_8);
        assertTrue("AAR-only fetch", wf.contains("--aar-only"));
        assertTrue("APK must not contain assets/asr", wf.contains("assets/asr/"));
        assertFalse("bundled model check removed", wf.contains("assets/asr/MANIFEST.sha256 \\"));
        File script = new File(appDir, "../scripts/fetch-asr-model.sh");
        String sh = new String(Files.readAllBytes(script.toPath()), StandardCharsets.UTF_8);
        assertTrue("script supports --aar-only", sh.contains("--aar-only"));
        String gradle = new String(Files.readAllBytes(new File(appDir, "build.gradle").toPath()), StandardCharsets.UTF_8);
        assertFalse("release must not fall back to debug signing", gradle.contains("signingConfigs.debug"));
        assertTrue("release fails without signing secrets", gradle.contains("Release signing secrets are missing"));
        assertFalse("model assets are not committed", new File(appDir, "src/main/assets/asr").exists());
    }
}
