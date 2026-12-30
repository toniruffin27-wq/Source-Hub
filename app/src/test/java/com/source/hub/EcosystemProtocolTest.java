package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class EcosystemProtocolTest {

    private static JSONObject validIdeaBrief() throws Exception {
        return new JSONObject()
                .put("id", EcosystemProtocol.newId())
                .put("created_at", "2026-12-30T12:00:00Z")
                .put("source_app", "great_source_ai")
                .put("session_id", EcosystemProtocol.newId())
                .put("title", "Fix build status")
                .put("goal", "Show real GitHub Actions phase timing")
                .put("constraints", new JSONArray().put("zero spend"))
                .put("acceptance", new JSONArray().put("phases show real durations"))
                .put("priority", "high")
                .put("attachments", new JSONArray().put(new JSONObject().put("kind", "link").put("value", "https://example.com")));
    }

    private static JSONObject validBotPlan(String briefId) throws Exception {
        return new JSONObject()
                .put("id", EcosystemProtocol.newId())
                .put("brief_id", briefId)
                .put("created_at", "2026-12-30T12:01:00Z")
                .put("created_by", "source_bots")
                .put("summary", "Plan the timing fix")
                .put("steps", new JSONArray().put(new JSONObject()
                        .put("n", 1).put("action", "Add phase calculator")
                        .put("owner", "source_hub").put("done_when", "Tests pass").put("risk", "low")))
                .put("requires_confirmation", true)
                .put("questions", new JSONArray())
                .put("status", "draft");
    }

    private static JSONObject validBuildPacket(String planId) throws Exception {
        return new JSONObject()
                .put("id", EcosystemProtocol.newId())
                .put("plan_id", planId)
                .put("created_at", "2026-12-30T12:02:00Z")
                .put("target_repo", "Source-Hub")
                .put("base_branch", "main")
                .put("work_branch", "overhaul/abc123")
                .put("title", "Build timing fix")
                .put("files", new JSONArray().put(new JSONObject()
                        .put("path", "app/src/main/java/com/source/hub/BuildTiming.java")
                        .put("change", "update").put("summary", "Calculate real phases")))
                .put("workflow", "android-ci.yml")
                .put("inputs", new JSONObject())
                .put("needs_pat", true)
                .put("approved_by_operator", false);
    }

    private static JSONObject validGitHubRun(String packetId) throws Exception {
        return new JSONObject()
                .put("id", EcosystemProtocol.newId())
                .put("packet_id", packetId)
                .put("repo", "Source-Hub")
                .put("run_id", 123)
                .put("run_url", "https://github.com/toniruffin27-wq/Source-Hub/actions/runs/123")
                .put("branch", "overhaul/abc123")
                .put("commit_sha", "abcdef1234567890")
                .put("started_at", "2026-12-30T12:00:00Z")
                .put("completed_at", "2026-12-30T12:01:40Z")
                .put("status", "completed")
                .put("conclusion", "success")
                .put("phases", new JSONArray().put(new JSONObject()
                        .put("name", "gradle").put("started_at", "2026-12-30T12:00:20Z")
                        .put("completed_at", "2026-12-30T12:00:55Z").put("duration_ms", 35000)))
                .put("total_duration_ms", 100000);
    }

    private static JSONObject validBuildReport(String runId) throws Exception {
        return new JSONObject()
                .put("id", EcosystemProtocol.newId())
                .put("run_id", runId)
                .put("created_at", "2026-12-30T12:02:00Z")
                .put("repo", "Source-Hub")
                .put("version_name", "2.3.0")
                .put("version_code", 29)
                .put("apk_bytes", 123456)
                .put("tests_total", 10)
                .put("tests_passed", 10)
                .put("tests_failed", 0)
                .put("artifact_url", JSONObject.NULL)
                .put("summary", "Built")
                .put("issues", new JSONArray());
    }

    @Test
    public void validatesAllSixSharedSchemas() throws Exception {
        JSONObject brief = validIdeaBrief();
        assertTrue(EcosystemProtocol.validateIdeaBrief(brief).summary(),
                EcosystemProtocol.validateIdeaBrief(brief).ok());
        JSONObject plan = validBotPlan(brief.getString("id"));
        assertTrue(EcosystemProtocol.validateBotPlan(plan).summary(),
                EcosystemProtocol.validateBotPlan(plan).ok());
        JSONObject packet = validBuildPacket(plan.getString("id"));
        assertTrue(EcosystemProtocol.validateBuildPacket(packet).summary(),
                EcosystemProtocol.validateBuildPacket(packet).ok());
        JSONObject run = validGitHubRun(packet.getString("id"));
        assertTrue(EcosystemProtocol.validateGitHubRun(run).summary(),
                EcosystemProtocol.validateGitHubRun(run).ok());
        JSONObject report = validBuildReport(run.getString("id"));
        assertTrue(EcosystemProtocol.validateBuildReport(report).summary(),
                EcosystemProtocol.validateBuildReport(report).ok());
        JSONObject event = EcosystemProtocol.createIssueEvent(
                EcosystemProtocol.APP_SOURCE_HUB, "2.3.0", "error", "build", "BUILD_FAIL",
                "Gradle failed", new JSONObject().put("screen", "Build"), "stack", 55L, false);
        assertTrue(EcosystemProtocol.validateIssueEvent(event).summary(),
                EcosystemProtocol.validateIssueEvent(event).ok());
    }

    @Test
    public void rejectsInvalidSchemaValuesAndMainBranchPackets() throws Exception {
        JSONObject brief = validIdeaBrief().put("priority", "urgent");
        assertFalse(EcosystemProtocol.validateIdeaBrief(brief).ok());

        JSONObject packet = validBuildPacket(EcosystemProtocol.newId())
                .put("work_branch", "main");
        EcosystemProtocol.Validation badBranch = EcosystemProtocol.validateBuildPacket(packet);
        assertFalse(badBranch.ok());
        assertTrue(badBranch.summary().contains("work_branch"));

        JSONObject event = EcosystemProtocol.createIssueEvent(
                EcosystemProtocol.APP_SOURCE_BOTS, "0.9.0", "warning", "network", "TIMEOUT",
                "Request timed out", new JSONObject(), "", 10L, false);
        event.remove("fingerprint");
        assertFalse(EcosystemProtocol.validateIssueEvent(event).ok());
        event.put("fingerprint", EcosystemProtocol.fingerprint("source_bots", "TIMEOUT", "Request timed out"))
                .put("app", "unknown_app");
        assertFalse(EcosystemProtocol.validateIssueEvent(event).ok());
    }

    @Test
    public void issueEventRedactsSecretsAndRoundTripsThroughGitHubIssueBody() throws Exception {
        String raw = "Failed for person@example.org with Bearer abc.def.ghi and ghp_abcdefghijklmnopqrstuvwx and shb_0123456789abcdef";
        JSONObject event = EcosystemProtocol.createIssueEvent(
                EcosystemProtocol.APP_GREAT_SOURCE_AI, "1.1.0", "error", "network", "BRIDGE_FAIL",
                raw, new JSONObject().put("operation", "chat"), raw, 250L, false);
        String message = event.getString("message");
        assertFalse(message.contains("person@example.org"));
        assertFalse(message.contains("ghp_abcdefghijklmnopqrstuvwx"));
        assertFalse(message.contains("shb_0123456789abcdef"));
        assertTrue(message.contains("[redacted-email]"));
        assertTrue(message.contains("Bearer [redacted]"));
        assertTrue(message.contains("[redacted-token]"));

        assertEquals("[IssueEvent] great_source_ai BRIDGE_FAIL: " + EcosystemProtocol.shortMessage(message),
                EcosystemProtocol.issueTitle(event));
        JSONArray labels = EcosystemProtocol.issueLabels(event);
        assertEquals("issue-event", labels.getString(0));
        assertEquals("app:great_source_ai", labels.getString(1));
        assertEquals("severity:error", labels.getString(2));

        String body = EcosystemProtocol.issueBody(event, "Short human summary");
        assertTrue(body.contains("```json"));
        assertTrue(body.contains("\"fingerprint\""));
        JSONObject githubIssue = new JSONObject()
                .put("number", 42)
                .put("html_url", "https://github.com/toniruffin27-wq/Source-Hub/issues/42")
                .put("labels", new JSONArray().put(new JSONObject().put("name", "issue-event")))
                .put("body", body);
        JSONObject parsed = EcosystemProtocol.extractIssueEvent(githubIssue);
        assertNotNull(parsed);
        assertEquals(event.getString("id"), parsed.getString("id"));
        assertEquals(event.getString("fingerprint"), parsed.getString("fingerprint"));

        githubIssue.put("labels", new JSONArray().put("bug"));
        assertNull(EcosystemProtocol.extractIssueEvent(githubIssue));
    }

    @Test
    public void issueQueueDeduplicatesAndOnlyMovesTriageForward() throws Exception {
        JSONObject event = EcosystemProtocol.createIssueEvent(
                EcosystemProtocol.APP_SOURCE_MUSIC, "0.3.0", "warning", "runtime", "LOCKOUT",
                "Playback lock active", new JSONObject(), "", 0L, false);
        JSONObject issue = new JSONObject()
                .put("number", 7)
                .put("html_url", "https://github.com/toniruffin27-wq/Source-Hub/issues/7")
                .put("labels", new JSONArray().put(new JSONObject().put("name", "issue-event")))
                .put("body", "```json\n" + event + "\n```");
        EcosystemProtocol.IssueQueue queue = new EcosystemProtocol.IssueQueue();
        assertTrue(queue.ingestGithubIssue(issue).accepted);
        assertEquals("duplicate", queue.ingestGithubIssue(issue).reason);
        assertEquals(1, queue.unreadCount());
        assertEquals(1, queue.entries().size());

        String id = event.getString("id");
        assertFalse(queue.setTriageState(id, "not-a-state"));
        assertTrue(queue.setTriageState(id, "triaged"));
        assertEquals(0, queue.unreadCount());
        assertTrue(queue.setTriageState(id, "acknowledged"));
        assertTrue(queue.setTriageState(id, "resolved"));
        assertFalse("resolved must not reopen", queue.setTriageState(id, "new"));

        // Same event identity with a different dedupe_key is still accepted (dedupe is both keys).
        event.put("dedupe_key", event.getString("dedupe_key") + ":second");
        JSONObject second = new JSONObject(issue.toString()).put("number", 8)
                .put("body", "```json\n" + event + "\n```");
        assertTrue(queue.ingestGithubIssue(second).accepted);
    }

    @Test
    public void buildTimingUsesGitHubTimestampsAndMapsCanonicalPhases() throws Exception {
        assertEquals("checkout", BuildTiming.phaseForStepName("Checkout repository"));
        assertEquals("setup-java", BuildTiming.phaseForStepName("Set up JDK 17"));
        assertEquals("gradle", BuildTiming.phaseForStepName("Gradle cache and compile"));
        assertEquals("test", BuildTiming.phaseForStepName("Run unit tests"));
        assertEquals("package", BuildTiming.phaseForStepName("Assemble debug APK"));
        assertEquals("upload", BuildTiming.phaseForStepName("Upload artifact"));
        assertEquals("", BuildTiming.phaseForStepName("Post job cleanup"));

        JSONObject jobs = new JSONObject().put("jobs", new JSONArray().put(new JSONObject()
                .put("name", "apk")
                .put("steps", new JSONArray()
                        .put(step("Checkout", "2026-12-30T12:00:00Z", "2026-12-30T12:00:10Z"))
                        .put(step("Set up Java 17", "2026-12-30T12:00:10Z", "2026-12-30T12:00:20Z"))
                        .put(step("Gradle build", "2026-12-30T12:00:20Z", "2026-12-30T12:00:55Z"))
                        .put(step("Run tests", "2026-12-30T12:00:55Z", "2026-12-30T12:01:15Z"))
                        .put(step("Assemble APK", "2026-12-30T12:01:15Z", "2026-12-30T12:01:35Z"))
                        .put(step("Upload artifact", "2026-12-30T12:01:35Z", "2026-12-30T12:01:40Z")))));
        JSONObject run = new JSONObject()
                .put("status", "completed")
                .put("conclusion", "success")
                .put("run_started_at", "2026-12-30T12:00:00Z")
                .put("updated_at", "2026-12-30T12:01:40Z");

        java.util.List<BuildTiming.BuildPhase> phases = BuildTiming.phasesFromJobs(jobs);
        assertEquals(6, phases.size());
        long[] expected = {10_000L, 10_000L, 35_000L, 20_000L, 20_000L, 5_000L};
        String[] names = {"checkout", "setup-java", "gradle", "test", "package", "upload"};
        for (int i = 0; i < expected.length; i++) {
            assertEquals(names[i], phases.get(i).name);
            assertTrue("phase duration tolerance <= 1s", Math.abs(expected[i] - phases.get(i).durationMs) <= 1000L);
        }
        long total = BuildTiming.totalDurationMs(run, phases);
        assertTrue("total duration tolerance <= 1s", Math.abs(100_000L - total) <= 1000L);

        JSONObject built = BuildTiming.buildGitHubRun(EcosystemProtocol.newId(), "Source-Hub", 123L,
                "https://github.com/toniruffin27-wq/Source-Hub/actions/runs/123", "overhaul/abc123",
                "abcdef1234567890", run, jobs);
        assertTrue(EcosystemProtocol.validateGitHubRun(built).summary(), EcosystemProtocol.validateGitHubRun(built).ok());
        assertEquals(100_000L, built.getLong("total_duration_ms"));
        assertEquals(6, built.getJSONArray("phases").length());
        assertEquals("success", built.getString("conclusion"));
    }

    private static JSONObject step(String name, String started, String completed) throws Exception {
        return new JSONObject().put("name", name).put("started_at", started).put("completed_at", completed);
    }

    @Test
    public void branchGuardBlocksDirectMainCommits() {
        assertTrue(GitHubCodingClient.isWorkBranch("main", "overhaul/abc123"));
        assertFalse(GitHubCodingClient.isWorkBranch("main", "main"));
        assertFalse(GitHubCodingClient.isWorkBranch("develop", "develop"));
        assertFalse(GitHubCodingClient.isWorkBranch("develop", "MAIN"));
        assertFalse(GitHubCodingClient.isWorkBranch("main", ""));
    }

    @Test
    public void notificationChannelsAndHonestLabelsMatchContract() throws Exception {
        assertEquals("source_status", EcoNotify.channelForKind(EcoNotify.KIND_STATUS));
        assertEquals("ecosystem_issues", EcoNotify.channelForKind(EcoNotify.KIND_ISSUE));
        assertEquals("playback", EcoNotify.channelForKind(EcoNotify.KIND_PLAYBACK));

        assertEquals("Bridge voice (turn-based)",
                FullDuplexVoiceEngine.transportLabel(FullDuplexVoiceEngine.TRANSPORT_BRIDGE_S2S));
        assertTrue(VoiceCloningEngine.SYNTHESIS_NEEDS_BACKEND.contains("ElevenLabs"));
        VoiceCloningEngine.ClonedVoice elevenClone = new VoiceCloningEngine.ClonedVoice(
                "clone_1", "Test", VoiceCloningEngine.BACKEND_ELEVENLABS, "voice_1", "", 10, 1L);
        assertFalse(VoiceCloningEngine.canTrySynthesis(elevenClone, ""));
        assertTrue(VoiceCloningEngine.canTrySynthesis(elevenClone, "key"));
        VoiceCloningEngine.ClonedVoice localClone = new VoiceCloningEngine.ClonedVoice(
                "clone_2", "Local", VoiceCloningEngine.BACKEND_TERMUX_XTTS, "voice_2", "", 10, 1L);
        assertTrue(VoiceCloningEngine.canTrySynthesis(localClone, ""));
    }

    @Test
    public void manifestAndSourceHonestyChecks() throws Exception {
        File root = new File("src/main");
        if (!root.isDirectory()) root = new File("app/src/main");
        assertTrue(root.isDirectory());
        String manifest = read(new File(root, "AndroidManifest.xml"));
        assertFalse(manifest.contains("usesCleartextTraffic=\"true\""));
        assertTrue(manifest.contains("android:networkSecurityConfig=\"@xml/network_security_config\""));

        File net = new File(root, "res/xml/network_security_config.xml");
        assertTrue(net.isFile());
        String netXml = read(net);
        assertTrue(netXml.contains("cleartextTrafficPermitted=\"false\""));
        assertTrue(netXml.contains(">127.0.0.1<"));
        assertTrue(netXml.contains(">localhost<"));
        assertFalse(netXml.contains("includesubdomains=\"true\""));

        String nativeSource = read(new File(root, "java/com/source/hub/NativeActivity.java"));
        assertTrue(nativeSource.contains("SourceHub v2.3.0 (vc29)"));
        assertFalse(nativeSource.contains("Grok 4.7"));
        assertFalse(nativeSource.contains("katethegreatfirereign"));
        assertTrue(nativeSource.contains("Issue & Health"));
        assertTrue(nativeSource.contains("getString(R.string.default_display_name)"));

        String offline = read(new File(root, "java/com/source/hub/LiveReasoningEngine.java"));
        assertTrue(offline.contains("Offline note (template)"));
        File gradle = new File("build.gradle");
        if (!gradle.isFile()) gradle = new File("app/build.gradle");
        String gradleText = read(gradle);
        assertTrue(gradleText.contains("versionCode 29"));
        assertTrue(gradleText.contains("versionName \"2.3.0\""));
    }

    private static String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }
}
