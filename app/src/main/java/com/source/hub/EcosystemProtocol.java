package com.source.hub;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared ecosystem protocol for Source Hub.
 *
 * The JSON shapes live in docs/ecosystem/schemas.json. Every producer validates before emit and
 * every consumer validates before ingest. This class is deliberately free of Android imports so
 * the rules can be tested on the JVM.
 */
public final class EcosystemProtocol {
    private EcosystemProtocol() {}

    public static final String IDEA_BRIEF = "IdeaBrief";
    public static final String BOT_PLAN = "BotPlan";
    public static final String BUILD_PACKET = "BuildPacket";
    public static final String GITHUB_RUN = "GitHubRun";
    public static final String BUILD_REPORT = "BuildReport";
    public static final String ISSUE_EVENT = "IssueEvent";

    public static final String APP_SOURCE_HUB = "source_hub";
    public static final String APP_GREAT_SOURCE_AI = "great_source_ai";
    public static final String APP_SOURCE_BOTS = "source_bots";
    public static final String APP_SOURCE_AI_READER = "source_ai_reader";
    public static final String APP_SOURCE_MUSIC = "source_music";

    public static final String ISSUE_LABEL = "issue-event";
    public static final String HUB_REPO = "toniruffin27-wq/Source-Hub";

    public static final Set<String> SOURCE_APPS = unmodifiableSet(
            APP_GREAT_SOURCE_AI, APP_SOURCE_BOTS, APP_SOURCE_HUB);
    public static final Set<String> ISSUE_APPS = unmodifiableSet(
            APP_SOURCE_HUB, APP_GREAT_SOURCE_AI, APP_SOURCE_BOTS, APP_SOURCE_AI_READER, APP_SOURCE_MUSIC);
    public static final Set<String> SEVERITIES = unmodifiableSet("error", "warning", "info");
    public static final Set<String> CATEGORIES = unmodifiableSet("runtime", "build", "sync", "network", "logic");
    public static final Set<String> TARGET_REPOS = unmodifiableSet(
            "Source-Hub", "great-source-ai", "source-reader-ai", "sourcebots", "source-music");
    public static final Set<String> TRIAGE_STATES = unmodifiableSet(
            "new", "triaged", "acknowledged", "resolved");

    private static final Pattern FENCED_JSON = Pattern.compile("```(?:json)?\\s*(\\{.*?\\})\\s*```", Pattern.DOTALL);
    private static final Pattern BEARER = Pattern.compile("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+");
    private static final Pattern GITHUB_TOKEN = Pattern.compile("\\b(?:gh[pousr]_[A-Za-z0-9]{12,}|github_pat_[A-Za-z0-9_]{12,})\\b");
    private static final Pattern BRIDGE_TOKEN = Pattern.compile("\\bshb_[A-Za-z0-9]{12,}\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern API_KEY = Pattern.compile("\\bsk-[A-Za-z0-9_-]{16,}\\b");
    private static final Pattern EMAIL = Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");

    public static final class Validation {
        public final List<String> errors;

        Validation(List<String> errors) {
            this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
        }

        public boolean ok() {
            return errors.isEmpty();
        }

        public String summary() {
            return errors.isEmpty() ? "ok" : String.join("; ", errors);
        }
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    public static String nowIso() {
        return Instant.now().toString();
    }

    public static Validation validate(String schemaName, JSONObject value) {
        List<String> errors = new ArrayList<>();
        if (value == null) {
            errors.add("object is null");
            return new Validation(errors);
        }
        if (IDEA_BRIEF.equals(schemaName)) validateIdeaBrief(value, errors);
        else if (BOT_PLAN.equals(schemaName)) validateBotPlan(value, errors);
        else if (BUILD_PACKET.equals(schemaName)) validateBuildPacket(value, errors);
        else if (GITHUB_RUN.equals(schemaName)) validateGitHubRun(value, errors);
        else if (BUILD_REPORT.equals(schemaName)) validateBuildReport(value, errors);
        else if (ISSUE_EVENT.equals(schemaName)) validateIssueEvent(value, errors);
        else errors.add("unknown schema: " + schemaName);
        return new Validation(errors);
    }

    public static Validation validateIdeaBrief(JSONObject o) {
        return validate(IDEA_BRIEF, o);
    }

    public static Validation validateBotPlan(JSONObject o) {
        return validate(BOT_PLAN, o);
    }

    public static Validation validateBuildPacket(JSONObject o) {
        return validate(BUILD_PACKET, o);
    }

    public static Validation validateGitHubRun(JSONObject o) {
        return validate(GITHUB_RUN, o);
    }

    public static Validation validateBuildReport(JSONObject o) {
        return validate(BUILD_REPORT, o);
    }

    public static Validation validateIssueEvent(JSONObject o) {
        return validate(ISSUE_EVENT, o);
    }

    private static void validateIdeaBrief(JSONObject o, List<String> e) {
        uuid(o, "id", e);
        iso(o, "created_at", e);
        oneOf(o, "source_app", SOURCE_APPS, e);
        uuid(o, "session_id", e);
        text(o, "title", e);
        text(o, "goal", e);
        stringArray(o, "constraints", e, true);
        stringArray(o, "acceptance", e, true);
        oneOf(o, "priority", unmodifiableSet("low", "normal", "high"), e);
        JSONArray attachments = array(o, "attachments", e, true);
        if (attachments != null) {
            for (int i = 0; i < attachments.length(); i++) {
                JSONObject a = attachments.optJSONObject(i);
                if (a == null) {
                    e.add("attachments[" + i + "] must be an object");
                    continue;
                }
                oneOf(a, "kind", unmodifiableSet("text", "link", "image"), e, "attachments[" + i + "].");
                text(a, "value", e, "attachments[" + i + "].");
            }
        }
    }

    private static void validateBotPlan(JSONObject o, List<String> e) {
        uuid(o, "id", e);
        uuid(o, "brief_id", e);
        iso(o, "created_at", e);
        equalsText(o, "created_by", "source_bots", e);
        text(o, "summary", e);
        JSONArray steps = array(o, "steps", e, false);
        if (steps != null) {
            for (int i = 0; i < steps.length(); i++) {
                JSONObject s = steps.optJSONObject(i);
                if (s == null) {
                    e.add("steps[" + i + "] must be an object");
                    continue;
                }
                String p = "steps[" + i + "].";
                if (!s.has("n") || s.optInt("n", 0) < 1) e.add(p + "n must be >= 1");
                text(s, "action", e, p);
                oneOf(s, "owner", unmodifiableSet("bots", "great_source_ai", "source_hub"), e, p);
                text(s, "done_when", e, p);
                oneOf(s, "risk", unmodifiableSet("low", "medium", "high"), e, p);
            }
        }
        bool(o, "requires_confirmation", e);
        stringArray(o, "questions", e, true);
        oneOf(o, "status", unmodifiableSet("draft", "open", "approved", "rejected"), e);
    }

    private static void validateBuildPacket(JSONObject o, List<String> e) {
        uuid(o, "id", e);
        uuid(o, "plan_id", e);
        iso(o, "created_at", e);
        oneOf(o, "target_repo", TARGET_REPOS, e);
        text(o, "base_branch", e);
        text(o, "work_branch", e);
        String workBranch = o.optString("work_branch", "");
        if (workBranch.equals(o.optString("base_branch", ""))) {
            e.add("work_branch must differ from base_branch");
        }
        if ("main".equalsIgnoreCase(workBranch) || "master".equalsIgnoreCase(workBranch)) {
            e.add("work_branch must not be main");
        } else if (!workBranch.matches("^(overhaul|bots)/[A-Za-z0-9._-]+$")) {
            e.add("work_branch must use overhaul/<id> or bots/<id>");
        }
        text(o, "title", e);
        JSONArray files = array(o, "files", e, false);
        if (files != null) {
            for (int i = 0; i < files.length(); i++) {
                JSONObject f = files.optJSONObject(i);
                if (f == null) {
                    e.add("files[" + i + "] must be an object");
                    continue;
                }
                String p = "files[" + i + "].";
                text(f, "path", e, p);
                oneOf(f, "change", unmodifiableSet("create", "update", "delete"), e, p);
                text(f, "summary", e, p);
            }
        }
        text(o, "workflow", e);
        if (!o.has("inputs") || o.optJSONObject("inputs") == null) e.add("inputs must be an object");
        bool(o, "needs_pat", e);
        bool(o, "approved_by_operator", e);
    }

    private static void validateGitHubRun(JSONObject o, List<String> e) {
        uuid(o, "id", e);
        uuid(o, "packet_id", e);
        text(o, "repo", e);
        if (!o.has("run_id") || o.optLong("run_id", 0L) <= 0L) e.add("run_id must be > 0");
        text(o, "run_url", e);
        text(o, "branch", e);
        text(o, "commit_sha", e);
        iso(o, "started_at", e);
        if (!o.isNull("completed_at")) iso(o, "completed_at", e);
        oneOf(o, "status", unmodifiableSet("queued", "in_progress", "completed"), e);
        if (!o.isNull("conclusion")) {
            oneOf(o, "conclusion", unmodifiableSet("success", "failure", "cancelled", "skipped"), e);
        }
        JSONArray phases = array(o, "phases", e, true);
        if (phases != null) {
            for (int i = 0; i < phases.length(); i++) {
                JSONObject p = phases.optJSONObject(i);
                if (p == null) {
                    e.add("phases[" + i + "] must be an object");
                    continue;
                }
                String prefix = "phases[" + i + "].";
                oneOf(p, "name", BuildTiming.PHASE_NAMES, e, prefix);
                iso(p, "started_at", e, prefix);
                iso(p, "completed_at", e, prefix);
                if (!p.has("duration_ms") || p.optLong("duration_ms", -1L) < 0L) e.add(prefix + "duration_ms must be >= 0");
            }
        }
        if (!o.has("total_duration_ms") || o.optLong("total_duration_ms", -1L) < 0L) {
            e.add("total_duration_ms must be >= 0");
        }
    }

    private static void validateBuildReport(JSONObject o, List<String> e) {
        uuid(o, "id", e);
        uuid(o, "run_id", e);
        iso(o, "created_at", e);
        text(o, "repo", e);
        text(o, "version_name", e);
        if (!o.has("version_code") || o.optLong("version_code", -1L) < 0L) e.add("version_code must be >= 0");
        if (!o.has("apk_bytes") || o.optLong("apk_bytes", -1L) < 0L) e.add("apk_bytes must be >= 0");
        int total = o.optInt("tests_total", -1);
        int passed = o.optInt("tests_passed", -1);
        int failed = o.optInt("tests_failed", -1);
        if (total < 0 || passed < 0 || failed < 0) e.add("test counts must be >= 0");
        else if (passed + failed > total) e.add("tests_passed + tests_failed must not exceed tests_total");
        if (!o.isNull("artifact_url") && !(o.opt("artifact_url") instanceof String)) e.add("artifact_url must be string or null");
        text(o, "summary", e);
        stringArray(o, "issues", e, true);
    }

    private static void validateIssueEvent(JSONObject o, List<String> e) {
        uuid(o, "id", e);
        iso(o, "created_at", e);
        oneOf(o, "app", ISSUE_APPS, e);
        text(o, "app_version", e);
        oneOf(o, "severity", SEVERITIES, e);
        oneOf(o, "category", CATEGORIES, e);
        text(o, "code", e);
        String code = o.optString("code", "");
        if (!code.isEmpty() && !code.matches("[A-Za-z0-9_.-]{1,64}")) e.add("code must be 1-64 letters, digits, dot, dash or underscore");
        text(o, "message", e);
        String message = o.optString("message", "");
        if (message.length() > 1000) e.add("message must be at most 1000 characters");
        Object ctxValue = o.opt("context");
        if (!(ctxValue instanceof JSONObject)) {
            e.add("context must be an object with screen and operation");
        } else {
            JSONObject ctx = (JSONObject) ctxValue;
            for (String key : new String[]{"screen", "operation"}) {
                Object v = ctx.opt(key);
                if (!(v instanceof String)) e.add("context." + key + " must be a string");
                else if (((String) v).length() > 80) e.add("context." + key + " must be at most 80 characters");
            }
        }
        if (!(o.opt("stack") instanceof String)) e.add("stack must be a string");
        else if (((String) o.opt("stack")).length() > 8000) e.add("stack must be at most 8000 characters");
        String fingerprint = o.optString("fingerprint", "");
        if (!fingerprint.matches("[0-9a-f]{64}")) e.add("fingerprint must be 64 lowercase hex characters");
        text(o, "dedupe_key", e);
        if (o.optString("dedupe_key", "").length() > 200) e.add("dedupe_key must be at most 200 characters");
        if (!o.has("duration_ms") || o.optLong("duration_ms", -1L) < 0L) e.add("duration_ms must be >= 0");
        bool(o, "reported_to_hub", e);
    }

    private static void uuid(JSONObject o, String key, List<String> e) {
        String v = o.optString(key, "");
        try {
            UUID.fromString(v);
        } catch (Exception ex) {
            e.add(key + " must be a uuid");
        }
    }

    private static void iso(JSONObject o, String key, List<String> e) {
        iso(o, key, e, "");
    }

    private static void iso(JSONObject o, String key, List<String> e, String prefix) {
        String v = o.optString(key, "");
        try {
            Instant.parse(v);
        } catch (Exception ex) {
            e.add(prefix + key + " must be ISO-8601 UTC");
        }
    }

    private static void text(JSONObject o, String key, List<String> e) {
        text(o, key, e, "");
    }

    private static void text(JSONObject o, String key, List<String> e, String prefix) {
        Object v = o.opt(key);
        if (!(v instanceof String) || ((String) v).trim().isEmpty()) e.add(prefix + key + " must be a non-empty string");
    }

    private static void equalsText(JSONObject o, String key, String expected, List<String> e) {
        if (!expected.equals(o.optString(key, ""))) e.add(key + " must be " + expected);
    }

    private static void oneOf(JSONObject o, String key, Set<String> allowed, List<String> e) {
        oneOf(o, key, allowed, e, "");
    }

    private static void oneOf(JSONObject o, String key, Set<String> allowed, List<String> e, String prefix) {
        String v = o.optString(key, "");
        if (!allowed.contains(v)) e.add(prefix + key + " must be one of " + allowed);
    }

    private static void bool(JSONObject o, String key, List<String> e) {
        if (!(o.opt(key) instanceof Boolean)) e.add(key + " must be a boolean");
    }

    private static JSONArray array(JSONObject o, String key, List<String> e, boolean allowEmpty) {
        Object v = o.opt(key);
        if (!(v instanceof JSONArray)) {
            e.add(key + " must be an array");
            return null;
        }
        JSONArray a = (JSONArray) v;
        if (!allowEmpty && a.length() == 0) e.add(key + " must not be empty");
        return a;
    }

    private static void stringArray(JSONObject o, String key, List<String> e, boolean allowEmpty) {
        JSONArray a = array(o, key, e, allowEmpty);
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            if (!(a.opt(i) instanceof String)) e.add(key + "[" + i + "] must be a string");
        }
    }

    public static String normalizeMessage(String message) {
        if (message == null) return "";
        return message.replaceAll("\\s+", " ").trim().toLowerCase(Locale.US);
    }

    /** Removes common credential shapes before an event leaves the app. */
    public static String redact(String text) {
        if (text == null) return "";
        String out = BEARER.matcher(text).replaceAll("Bearer [redacted]");
        out = GITHUB_TOKEN.matcher(out).replaceAll("[redacted-token]");
        out = BRIDGE_TOKEN.matcher(out).replaceAll("[redacted-token]");
        out = API_KEY.matcher(out).replaceAll("[redacted-key]");
        out = EMAIL.matcher(out).replaceAll("[redacted-email]");
        return out;
    }

    public static String fingerprint(String app, String code, String message) {
        String input = safe(app) + "|" + safe(code) + "|" + normalizeMessage(message);
        return sha256Hex(input);
    }

    public static String defaultDedupeKey(String app, String code, String fingerprint) {
        return safe(app) + ":" + safe(code) + ":" + safe(fingerprint);
    }

    public static String shortMessage(String message) {
        String clean = normalizeMessage(message);
        if (clean.length() <= 72) return clean;
        return clean.substring(0, 69) + "...";
    }

    public static JSONObject createIssueEvent(String app, String appVersion, String severity, String category,
                                              String code, String message, JSONObject context, String stack,
                                              long durationMs, boolean reportedToHub) throws JSONException {
        if (!ISSUE_APPS.contains(app)) throw new IllegalArgumentException("unknown app: " + app);
        if (!SEVERITIES.contains(severity)) throw new IllegalArgumentException("unknown severity: " + severity);
        if (!CATEGORIES.contains(category)) throw new IllegalArgumentException("unknown category: " + category);
        if (code == null || code.trim().isEmpty()) throw new IllegalArgumentException("code is required");
        if (message == null || message.trim().isEmpty()) throw new IllegalArgumentException("message is required");

        String safeCode = code.trim();
        String safeMessage = redact(message).trim();
        if (safeMessage.length() > 1000) safeMessage = safeMessage.substring(0, 1000);
        String fp = fingerprint(app, safeCode, safeMessage);
        JSONObject safeContext = new JSONObject();
        safeContext.put("screen", safeField(context == null ? "" : context.optString("screen", ""), 80));
        safeContext.put("operation", safeField(context == null ? "" : context.optString("operation", ""), 80));
        return new JSONObject()
                .put("id", newId())
                .put("created_at", nowIso())
                .put("app", app)
                .put("app_version", appVersion == null || appVersion.trim().isEmpty() ? "unknown" : appVersion.trim())
                .put("severity", severity)
                .put("category", category)
                .put("code", safeCode)
                .put("message", safeMessage)
                .put("context", safeContext)
                .put("stack", redact(stack == null ? "" : stack))
                .put("fingerprint", fp)
                .put("dedupe_key", defaultDedupeKey(app, safeCode, fp))
                .put("duration_ms", Math.max(0L, durationMs))
                .put("reported_to_hub", reportedToHub);
    }

    public static JSONArray issueLabels(JSONObject issueEvent) {
        JSONArray labels = new JSONArray();
        labels.put(ISSUE_LABEL);
        labels.put("app:" + issueEvent.optString("app", "unknown"));
        labels.put("severity:" + issueEvent.optString("severity", "info"));
        return labels;
    }

    public static String issueTitle(JSONObject issueEvent) {
        return "[IssueEvent] " + issueEvent.optString("app", "unknown") + " "
                + issueEvent.optString("code", "error") + ": "
                + shortMessage(issueEvent.optString("message", ""));
    }

    public static String issueBody(JSONObject issueEvent, String humanSummary) throws JSONException {
        Validation check = validateIssueEvent(issueEvent);
        if (!check.ok()) throw new IllegalArgumentException("invalid IssueEvent: " + check.summary());
        String summary = humanSummary == null || humanSummary.trim().isEmpty()
                ? shortMessage(issueEvent.optString("message", ""))
                : redact(humanSummary).trim();
        return "### " + issueTitle(issueEvent) + "\n\n"
                + summary + "\n\n"
                + "```json\n" + issueEvent.toString(2) + "\n```\n";
    }

    public static JSONObject toGitHubIssuePayload(JSONObject issueEvent, String humanSummary) throws JSONException {
        return new JSONObject()
                .put("title", issueTitle(issueEvent))
                .put("body", issueBody(issueEvent, humanSummary))
                .put("labels", issueLabels(issueEvent));
    }

    /**
     * Parses an IssueEvent from a GitHub issue. Returns null when the issue is not an issue-event,
     * has no JSON block, or fails schema validation.
     */
    public static JSONObject extractIssueEvent(JSONObject githubIssue) {
        if (githubIssue == null) return null;
        if (!hasIssueEventLabel(githubIssue)) return null;
        String body = githubIssue.optString("body", "");
        Matcher m = FENCED_JSON.matcher(body);
        if (!m.find()) return null;
        try {
            JSONObject event = new JSONObject(m.group(1));
            return validateIssueEvent(event).ok() ? event : null;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean hasIssueEventLabel(JSONObject githubIssue) {
        if (githubIssue == null) return false;
        JSONArray labels = githubIssue.optJSONArray("labels");
        if (labels == null) return false;
        for (int i = 0; i < labels.length(); i++) {
            Object item = labels.opt(i);
            String name = item instanceof JSONObject ? ((JSONObject) item).optString("name", "") : String.valueOf(item);
            if (ISSUE_LABEL.equals(name)) return true;
        }
        return false;
    }

    public static final class IngestResult {
        public final boolean accepted;
        public final String reason;
        public final QueueEntry entry;

        IngestResult(boolean accepted, String reason, QueueEntry entry) {
            this.accepted = accepted;
            this.reason = reason;
            this.entry = entry;
        }
    }

    public static final class QueueEntry {
        public final JSONObject event;
        public final int issueNumber;
        public final String issueUrl;
        public String triageState;

        QueueEntry(JSONObject event, int issueNumber, String issueUrl, String triageState) {
            this.event = event;
            this.issueNumber = issueNumber;
            this.issueUrl = issueUrl == null ? "" : issueUrl;
            this.triageState = TRIAGE_STATES.contains(triageState) ? triageState : "new";
        }

        public String id() {
            return event.optString("id", "");
        }

        public String fingerprint() {
            return event.optString("fingerprint", "");
        }

        public String dedupeKey() {
            return event.optString("dedupe_key", "");
        }

        public JSONObject toJson() throws JSONException {
            return new JSONObject()
                    .put("event", event)
                    .put("issue_number", issueNumber)
                    .put("issue_url", issueUrl)
                    .put("triage_state", triageState);
        }

        public static QueueEntry fromJson(JSONObject o) {
            if (o == null) return null;
            JSONObject event = o.optJSONObject("event");
            if (event == null || !validateIssueEvent(event).ok()) return null;
            return new QueueEntry(event, o.optInt("issue_number", 0), o.optString("issue_url", ""),
                    o.optString("triage_state", "new"));
        }
    }

    /** Local Issue & Health queue with fingerprint + dedupe_key deduplication. */
    public static final class IssueQueue {
        private final List<QueueEntry> entries = new ArrayList<>();

        public IngestResult ingestGithubIssue(JSONObject githubIssue) {
            JSONObject event = extractIssueEvent(githubIssue);
            if (event == null) {
                boolean labeled = hasIssueEventLabel(githubIssue);
                return new IngestResult(false, labeled ? "invalid" : "not-issue-event", null);
            }
            String fp = event.optString("fingerprint", "");
            String key = event.optString("dedupe_key", "");
            if (contains(fp, key)) return new IngestResult(false, "duplicate", null);
            QueueEntry entry = new QueueEntry(event, githubIssue.optInt("number", 0),
                    githubIssue.optString("html_url", githubIssue.optString("url", "")), "new");
            entries.add(0, entry);
            return new IngestResult(true, "accepted", entry);
        }

        public int ingestAll(JSONArray githubIssues) {
            if (githubIssues == null) return 0;
            int added = 0;
            for (int i = 0; i < githubIssues.length(); i++) {
                JSONObject issue = githubIssues.optJSONObject(i);
                if (issue != null && ingestGithubIssue(issue).accepted) added++;
            }
            return added;
        }

        public boolean contains(String fingerprint, String dedupeKey) {
            for (QueueEntry entry : entries) {
                if (entry.fingerprint().equals(fingerprint) && entry.dedupeKey().equals(dedupeKey)) return true;
            }
            return false;
        }

        public List<QueueEntry> entries() {
            return Collections.unmodifiableList(new ArrayList<>(entries));
        }

        public int unreadCount() {
            int count = 0;
            for (QueueEntry entry : entries) if ("new".equals(entry.triageState)) count++;
            return count;
        }

        public QueueEntry findById(String eventId) {
            for (QueueEntry entry : entries) if (entry.id().equals(eventId)) return entry;
            return null;
        }

        public boolean setTriageState(String eventId, String newState) {
            if (!TRIAGE_STATES.contains(newState)) return false;
            QueueEntry entry = findById(eventId);
            if (entry == null) return false;
            if (triageRank(newState) < triageRank(entry.triageState)) return false;
            entry.triageState = newState;
            return true;
        }

        public JSONArray toJson() throws JSONException {
            JSONArray arr = new JSONArray();
            for (QueueEntry entry : entries) arr.put(entry.toJson());
            return arr;
        }

        public void load(JSONArray arr) {
            entries.clear();
            if (arr == null) return;
            for (int i = 0; i < arr.length(); i++) {
                QueueEntry entry = QueueEntry.fromJson(arr.optJSONObject(i));
                if (entry != null && !contains(entry.fingerprint(), entry.dedupeKey())) entries.add(entry);
            }
        }

        public void clear() {
            entries.clear();
        }

        private static int triageRank(String state) {
            if ("triaged".equals(state)) return 1;
            if ("acknowledged".equals(state)) return 2;
            if ("resolved".equals(state)) return 3;
            return 0;
        }
    }

    public static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(safe(value).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private static String safeField(String s, int max) {
        String out = redact(s == null ? "" : s);
        return out.length() > max ? out.substring(0, max) : out;
    }

    private static Set<String> unmodifiableSet(String... values) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(values)));
    }
}
