package com.source.hub;

import org.junit.Test;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class VisualAndIntegrityTest {

    @Test
    public void staticIntegrityZeroFlagSecureZeroGoogleAsrZeroUntestedZeroForbiddenBrand() throws Exception {
        File mainDir = new File("src/main");
        if (!mainDir.isDirectory()) mainDir = new File("app/src/main");
        assertTrue("app/src/main must exist", mainDir.isDirectory());

        List<File> files = new ArrayList<>();
        collect(mainDir, files);
        assertTrue(files.size() > 15);

        for (File f : files) {
            String name = f.getName();
            if (!(name.endsWith(".java") || name.endsWith(".xml"))) continue;
            String txt = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            assertFalse("FLAG_SECURE found in " + f, txt.contains("FLAG_SECURE"));
            assertFalse("Google SpeechRecognizer found in " + f, txt.contains("android.speech.SpeechRecognizer"));
            assertFalse("UNTESTED marker found in " + f, txt.contains("UNTESTED"));
            String low = txt.toLowerCase();
            assertFalse("Forbidden brand token found in " + f, low.contains("grok") || low.contains("x.ai") || low.contains("spacex"));
        }
    }

    @Test
    public void themeUsesApprovedV7ZeroBlueMatteGoldToDarkPeachAndStaticEngravedGeometry() {
        assertTrue(Theme.ZERO_BLUE_V7);
        assertTrue(Backdrop.HAS_STATIC_ENGRAVED_GEOMETRY);
        assertEquals(6, Theme.V7_STOPS_HEX.length);
        assertEquals("#D6B874", Theme.V7_STOPS_HEX[0]);
        assertEquals("#AE5B35", Theme.V7_STOPS_HEX[5]);
        assertEquals("#7D5512", Theme.GOLD_DEEP_HEX);
        assertEquals("#A47620", Theme.GOLD_MAIN_HEX);
        assertEquals("#E2BE62", Theme.GOLD_HIGHLIGHT_HEX);
    }

    private static void collect(File dir, List<File> out) {
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) collect(f, out);
            else out.add(f);
        }
    }
}
