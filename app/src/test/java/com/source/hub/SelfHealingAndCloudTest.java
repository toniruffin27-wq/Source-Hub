package com.source.hub;

import org.json.JSONObject;
import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import java.util.Map;
import static org.junit.Assert.*;

public class SelfHealingAndCloudTest {

    @Test
    public void selfHealingResolvesAllFourEcosystemReposAndDiagnosesLine11() {
        assertEquals("toniruffin27-wq/sevz", SelfHealingEngine.resolveRepo("Fix crash in SEVZ"));
        assertEquals("toniruffin27-wq/sourcebots", SelfHealingEngine.resolveRepo("Fix GitHub error in SourceBots"));
        assertEquals("toniruffin27-wq/great-source-ai", SelfHealingEngine.resolveRepo("Upgrade Great Source AI"));
        assertEquals("toniruffin27-wq/Source-Hub", SelfHealingEngine.resolveRepo("Self-fix SourceHub"));

        SelfHealingEngine he = new SelfHealingEngine();
        SelfHealingEngine.Diagnosis d = he.diagnoseLog("toniruffin27-wq/Source-Hub", "Error at line 11: Process completed with exit code 1");
        assertTrue(d.autoPatchable);
        assertTrue(d.rootCause.contains("line 11"));

        String patched = he.patchWorkflowYaml("name: CI\njobs:\n  build:\n    steps:\n      - run: ./gradlew test\n");
        assertTrue(patched.contains("shell: bash"));
        assertTrue(patched.contains("chmod +x ./gradlew"));
    }

    @Test
    public void cloudServicesShowsHonestStatusAndEnforcesDncOnTelephony() throws Exception {
        File dir = Files.createTempDirectory("sh-cloud").toFile();
        CloudServices cs = new CloudServices(dir);
        Map<String, String> st = cs.getHonestStatuses(true);
        assertEquals(6, st.size());
        assertTrue(st.get("5. Cloud-Hosted Public URLs (Pages/Apps)").contains("GitHub Pages"));
        assertTrue(st.get("3. Cloud AI Telephony Bridge").contains("Configure"));

        cs.setEndpoint(CloudServices.KEY_VOICE_WS_URL, "wss://voice.example.com/rt", "tok");
        JSONObject hs = cs.buildVoiceBridgeHandshake("Eve", 16000);
        assertEquals("wss://voice.example.com/rt", hs.getString("wsUrl"));
        assertTrue(hs.getBoolean("bargeIn"));

        CallManager cm = new CallManager(dir);
        cm.addDnc("+15551234567");
        String blocked = cs.placeCloudAiCall("+15551234567", "Book table", "+15550000000", cm, "tok");
        assertTrue(blocked.startsWith("BLOCKED"));
    }
}
