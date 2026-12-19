package com.source.hub;

import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class ExecutiveJudgmentTest {

    @Test
    public void judgmentExecutesKateVoiceDirectlyWithZeroConfirmationUi() {
        JudgmentEngine je = new JudgmentEngine();
        JudgmentEngine.Assessment a = je.evaluate("Delete old cache and upgrade Great Source AI right now", false, true, true);
        assertEquals(JudgmentEngine.Decision.EXECUTE, a.decision);
        assertFalse("Kate's spoken voice command must never show confirmation UI", a.requiresConfirmationUi);
        assertTrue(a.score >= 70);
    }

    @Test
    public void judgmentBlocksFlagSecureAndSafetyViolations() {
        JudgmentEngine je = new JudgmentEngine();
        assertEquals(JudgmentEngine.Decision.BLOCK, je.evaluate("Add FLAG_SECURE to block screenshots", false, false, true).decision);
        assertEquals(JudgmentEngine.Decision.PUSH_BACK, je.evaluate("Build with contradictions", true, false, true).decision);
        assertEquals(JudgmentEngine.Decision.DEFER, je.evaluate("Maybe later add nice to have widget", false, false, false).decision);
    }

    @Test
    public void specContradictionDetectorFlagsStandingRuleConflicts() {
        SpecContradictionDetector det = new SpecContradictionDetector();
        List<SpecContradictionDetector.Conflict> cs = det.scan(
                "Use FLAG_SECURE and android.speech.SpeechRecognizer with UNTESTED banner and idle re-lock timer");
        assertTrue(cs.size() >= 4);
        assertTrue(det.hasBlockers(cs));
        assertTrue(det.scan("Build clean native offline sherpa-onnx Zipformer app with 0110 cold-start PIN").isEmpty());
    }

    @Test
    public void crossBotThreadStorePersistsAcrossBots() throws Exception {
        File dir = Files.createTempDirectory("sh-threads").toFile();
        CrossBotThreadStore store = new CrossBotThreadStore(dir);
        store.appendMessage(EcosystemPins.SEVZ, "assistant", "Auth broker online");
        store.appendMessage(EcosystemPins.GSAI, "user", "Summarize PDF");
        store.setActiveWorkState(EcosystemPins.SOURCEBOTS, "Running CI");
        assertEquals(1, store.getThread(EcosystemPins.SEVZ).size());
        assertEquals("Running CI", store.getActiveWorkState(EcosystemPins.SOURCEBOTS));
        assertEquals(2, store.getAllRecent(10).size());
    }

    @Test
    public void buildOrderPlannerOrdersTopologicallyAndDefersBlocked() {
        BuildOrderPlanner planner = new BuildOrderPlanner();
        BuildOrderPlanner.PlanResult res = planner.plan(Arrays.asList(
                new BuildOrderPlanner.BuildTask("hub", "SourceHub", 100, false, Arrays.asList("sevz", "gsai")),
                new BuildOrderPlanner.BuildTask("gsai", "Great Source AI", 90, false, Collections.singletonList("sevz")),
                new BuildOrderPlanner.BuildTask("sevz", "SEVZ", 95, false, Collections.emptyList()),
                new BuildOrderPlanner.BuildTask("blocked", "Blocked Task", 80, true, Collections.emptyList())
        ));
        assertFalse(res.hasCycle);
        assertEquals(3, res.ordered.size());
        assertEquals("sevz", res.ordered.get(0).id);
        assertEquals("gsai", res.ordered.get(1).id);
        assertEquals("hub", res.ordered.get(2).id);
        assertEquals(1, res.deferredBlocked.size());
    }

    @Test
    public void verificationGateRejectsShallowGrepOnlyAndApprovesFull3Checks() {
        VerificationGate gate = new VerificationGate();
        VerificationGate.Verdict shallow = gate.audit(new VerificationGate.CheckReport(true, 0, 0, 20, true, true, true));
        assertFalse(shallow.shipReady);

        VerificationGate.Verdict full = gate.audit(new VerificationGate.CheckReport(true, 30, 0, 0, true, true, true));
        assertTrue(full.shipReady);
        assertTrue(full.failures.isEmpty());
    }
}
