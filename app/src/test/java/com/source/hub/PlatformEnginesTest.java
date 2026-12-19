package com.source.hub;

import org.json.JSONObject;
import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class PlatformEnginesTest {

    @Test
    public void browserTakeoverPausesAtCaptchaAndResumesCleanly() {
        BrowserTakeoverState st = new BrowserTakeoverState();
        st.startWorkflow(Arrays.asList("open checkout", "solve CAPTCHA", "confirm order"));
        assertEquals("open checkout", st.nextStep());
        assertNull(st.nextStep());
        assertEquals(BrowserTakeoverState.Mode.HUMAN_TAKEOVER, st.getMode());
        st.resumeAfterHuman();
        assertEquals("confirm order", st.nextStep());
        assertEquals(BrowserTakeoverState.Mode.COMPLETED, st.getMode());
    }

    @Test
    public void skillsEngineRecordsAndBuildsReplayJs() throws Exception {
        File dir = Files.createTempDirectory("sh-skills").toFile();
        SkillsEngine se = new SkillsEngine(dir);
        se.startRecording();
        se.recordAction("CLICK:#submit");
        se.recordAction("FILL:#email=kate@example.com");
        SkillsEngine.Skill s = se.stopAndSaveRecording("Login Flow");
        assertEquals(2, s.steps.size());
        String js = se.buildReplayJavascript(s);
        assertTrue(js.contains("#submit"));
        assertTrue(js.contains("kate@example.com"));
    }

    @Test
    public void webWatcherDetectsContentChanges() throws Exception {
        File dir = Files.createTempDirectory("sh-watch").toFile();
        WebWatcher ww = new WebWatcher(dir);
        assertFalse(ww.checkContent("https://example.com", "Price: $10").changed);
        assertTrue(ww.checkContent("https://example.com", "Price: $8").changed);
    }

    @Test
    public void triggerEngineAndRoutineSchedulerPersistAndVerifyBearer() throws Exception {
        File dir = Files.createTempDirectory("sh-trg").toFile();
        TriggerEngine te = new TriggerEngine(dir);
        te.add("GitHub", "CI fail", "self_heal");
        assertEquals(1, te.list().size());
        assertTrue(te.verifyBearerWebhook("secret123", "Bearer secret123"));
        assertFalse(te.verifyBearerWebhook("secret123", "Bearer wrong"));

        RoutineScheduler rs = new RoutineScheduler(dir);
        rs.addRoutine("Daily Check", 60, "check status");
        assertEquals(1, rs.list().size());
    }

    @Test
    public void cartManagerGroupsByStoreAndTravelRateLimits() throws Exception {
        File dir = Files.createTempDirectory("sh-cart").toFile();
        CartManager cm = new CartManager(dir);
        cm.addItem("Amazon", "Stylus Tips", 2, 10.0, "https://amazon.com");
        cm.addItem("Target", "Notebook", 1, 5.5, "https://target.com");
        assertEquals(25.5, cm.grandTotal(), 0.01);
        assertEquals(20.0, cm.storeSubtotals().get("Amazon"), 0.01);

        TravelManager tm = new TravelManager();
        assertFalse(tm.buildFlightSearch("BWI", "LAX", "2027-01-15", 10_000L).rateLimited);
        assertTrue(tm.buildFlightSearch("BWI", "LAX", "2027-01-15", 10_500L).rateLimited);
    }

    @Test
    public void memoryCrudVaultAesGcmAndAutoReview() throws Exception {
        File dir = Files.createTempDirectory("sh-mem").toFile();
        MemoryStore ms = new MemoryStore(dir);
        MemoryStore.MemoryItem m = ms.add("Kate uses Tab S11");
        assertTrue(ms.edit(m.id, "Kate uses Samsung Galaxy Tab S11"));
        assertEquals(1, ms.search("Galaxy").size());
        assertTrue(ms.delete(m.id));
        assertTrue(ms.list().isEmpty());

        VaultStore vs = new VaultStore(dir, null);
        vs.put("secret", "GitHub", "PAT", "ghp_test_value");
        assertEquals("ghp_test_value", vs.find("secret", "GitHub").secretValue);
        JSONObject card = VaultStore.parseCardFromOcrText("4111 1111 1111 1111 EXP 09/29");
        assertEquals("4111111111111111", card.getString("number"));
        assertEquals("09/29", card.getString("expiry"));

        AutoReviewEngine ar = new AutoReviewEngine(dir);
        assertEquals(AutoReviewEngine.Policy.ALLOW_AUTOMATICALLY, ar.evaluate("delete_file", true));
        ar.setRule("custom_op", AutoReviewEngine.Policy.ASK_FIRST);
        assertEquals(AutoReviewEngine.Policy.ASK_FIRST, ar.evaluate("custom_op", true));
    }

    @Test
    public void pagesEngineMcpAndOAuthPkceWork() throws Exception {
        File dir = Files.createTempDirectory("sh-pages").toFile();
        PagesEngine pe = new PagesEngine(dir);
        PagesEngine.PageItem item = pe.createOrUpdate("p1", "Status", "<html></html>", true);
        assertTrue(pe.addComment(item.id, "Update row 2"));
        assertFalse(pe.toggleLiveMode(item.id));
        String html = PagesEngine.buildInteractivePageHtml("Brief", "Summary", new String[][]{{"A", "B"}}, 39.2, -76.6);
        assertTrue(html.contains("openstreetmap.org"));

        McpClient mcp = new McpClient();
        assertEquals("2.0", mcp.buildRequest("tools/list", null).getString("jsonrpc"));

        String pkceUrl = ConnectorClient.buildOAuthPkceUrl("https://auth.example/o", "cid", "sourcehub://cb", "read", "verifier123456");
        assertTrue(pkceUrl.contains("code_challenge_method=S256"));
    }
}
