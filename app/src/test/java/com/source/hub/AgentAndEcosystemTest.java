package com.source.hub;

import org.junit.Test;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import static org.junit.Assert.*;

public class AgentAndEcosystemTest {

    @Test
    public void agentPlannerRoutesVoiceSelfHealAndAppUpgradeWithZeroConfirm() {
        AgentEngine ae = new AgentEngine();
        AgentEngine.Plan p = ae.plan("Fix the CI line 11 error and upgrade Great Source AI", true);
        assertEquals(JudgmentEngine.Decision.EXECUTE, p.judgment.decision);
        assertFalse(p.judgment.requiresConfirmationUi);
        assertTrue(p.steps.size() >= 2);
        assertEquals("self_heal_repo", p.steps.get(0).tool);
        assertEquals("ecosystem_app_pipeline", p.steps.get(1).tool);
    }

    @Test
    public void agentParsesStructuredModelToolJson() {
        List<AgentEngine.ToolCall> calls = AgentEngine.parseModelToolJson(
                "Sure! {\"tool_calls\":[{\"tool\":\"termux_run\",\"args\":{\"cmd\":\"ls\"},\"rationale\":\"list\"}]}");
        assertEquals(1, calls.size());
        assertEquals("termux_run", calls.get(0).tool);
    }

    @Test
    public void multiAgentRunnerExecutesParallelAndHandoffChain() {
        MultiAgentRunner mar = new MultiAgentRunner();
        try {
            Map<String, Callable<String>> tasks = new LinkedHashMap<>();
            tasks.put("A", () -> "data-A");
            tasks.put("B", () -> "data-B");
            Map<String, String> res = mar.runParallel(tasks);
            assertEquals("data-A", res.get("A"));
            assertEquals("data-B", res.get("B"));

            List<MultiAgentRunner.AgentStatus> chain = mar.runHandoffPipeline(
                    Arrays.asList("Gather", "Draft", "Review"), "metrics",
                    (agent, input, shared) -> agent + "(" + input + ")");
            assertEquals(3, chain.size());
            assertEquals("Review(Draft(Gather(metrics)))", chain.get(2).output);
        } finally {
            mar.shutdown();
        }
    }

    @Test
    public void ecosystemPinsAndEventsValidateSharedCert() {
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEHUB, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SEVZ, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.GSAI, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEBOTS, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEBOTS, EcosystemPins.CERT_SOURCEBOTS));
        assertFalse(EcosystemPins.pinned(EcosystemPins.SEVZ, "deadbeef"));

        long now = System.currentTimeMillis();
        EcosystemEvents.Event ev = EcosystemEvents.make(EcosystemPins.SOURCEHUB, EcosystemEvents.Type.MEMORY_FACT, now, "text", "Kate likes matte gold");
        EcosystemEvents.Event decoded = EcosystemEvents.decode(ev.encode(), EcosystemPins.SOURCEHUB, now + 500);
        assertNotNull(decoded);
        assertEquals("Kate likes matte gold", decoded.data.optString("text"));
    }

    @Test
    public void pinSessionUnlocksOnceForProcessLifetime() {
        PinSession.resetForTests();
        assertFalse(PinSession.isUnlocked());
        assertFalse(PinSession.verifyAndUnlock("9999"));
        assertTrue(PinSession.verifyAndUnlock("0110"));
        assertTrue(PinSession.isUnlocked());
        PinSession.lockManually();
        assertFalse(PinSession.isUnlocked());
    }

    @Test
    public void ollamaModelSelectionAndTermuxBridgeScript() {
        OllamaClient oc = new OllamaClient(null, "", "");
        assertEquals("llama3.2:latest", oc.pickBestModel(Arrays.asList("mistral", "llama3.2:latest"), ""));
        assertTrue(TermuxBridge.helperScript().contains("allow-external-apps=true"));
        assertTrue(SafetyFilter.isBlocked("explicit porn request"));
        assertFalse(SafetyFilter.isBlocked("build my Android app"));
    }
}
