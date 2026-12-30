package com.source.hub;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/**
 * Converts GitHub Actions run + job timestamps into GitHubRun phase breakdowns.
 * GitHub's API timestamps are the source of truth; no device clock is used for totals.
 */
public final class BuildTiming {
    private BuildTiming() {}

    public static final Set<String> PHASE_NAMES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "checkout", "setup-java", "gradle", "test", "package", "upload")));

    public static final class BuildPhase {
        public final String name;
        public final String startedAt;
        public final String completedAt;
        public final long durationMs;

        public BuildPhase(String name, String startedAt, String completedAt, long durationMs) {
            this.name = PHASE_NAMES.contains(name) ? name : "gradle";
            this.startedAt = startedAt == null ? "" : startedAt;
            this.completedAt = completedAt == null ? "" : completedAt;
            this.durationMs = Math.max(0L, durationMs);
        }

        public JSONObject toJson() throws JSONException {
            return new JSONObject()
                    .put("name", name)
                    .put("started_at", startedAt)
                    .put("completed_at", completedAt)
                    .put("duration_ms", durationMs);
        }
    }

    public static String phaseForStepName(String stepName) {
        String low = stepName == null ? "" : stepName.toLowerCase(Locale.US);
        if (low.contains("checkout")) return "checkout";
        if (low.contains("java") || low.contains("jdk")) return "setup-java";
        if (low.contains("upload") || low.contains("artifact")) return "upload";
        if (low.contains("test")) return "test";
        if (low.contains("package") || low.contains("assemble") || low.contains("apk")) return "package";
        if (low.contains("gradle") || low.contains("build") || low.contains("compile")) return "gradle";
        return "";
    }

    private static final class Span {
        long start = Long.MAX_VALUE;
        long end = Long.MIN_VALUE;
    }

    /** Rolls up matching job steps into canonical phases with earliest start and latest end. */
    public static List<BuildPhase> phasesFromJobs(JSONObject jobsResponse) {
        Map<String, Span> spans = new LinkedHashMap<>();
        JSONArray jobs = jobsResponse == null ? null : jobsResponse.optJSONArray("jobs");
        if (jobs == null) return new ArrayList<>();
        for (int j = 0; j < jobs.length(); j++) {
            JSONObject job = jobs.optJSONObject(j);
            if (job == null) continue;
            JSONArray steps = job.optJSONArray("steps");
            if (steps == null) continue;
            for (int s = 0; s < steps.length(); s++) {
                JSONObject step = steps.optJSONObject(s);
                if (step == null) continue;
                String phase = phaseForStepName(step.optString("name", ""));
                if (phase.isEmpty()) continue;
                Instant start = parseTime(step, "started_at");
                Instant end = parseTime(step, "completed_at");
                if (start == null || end == null) continue;
                long startMs = start.toEpochMilli();
                long endMs = Math.max(startMs, end.toEpochMilli());
                Span span = spans.get(phase);
                if (span == null) {
                    span = new Span();
                    spans.put(phase, span);
                }
                span.start = Math.min(span.start, startMs);
                span.end = Math.max(span.end, endMs);
            }
        }
        List<BuildPhase> out = new ArrayList<>();
        for (String name : new String[]{"checkout", "setup-java", "gradle", "test", "package", "upload"}) {
            Span span = spans.get(name);
            if (span == null) continue;
            out.add(new BuildPhase(name, Instant.ofEpochMilli(span.start).toString(),
                    Instant.ofEpochMilli(span.end).toString(), span.end - span.start));
        }
        return out;
    }

    public static long totalDurationMs(JSONObject runJson, List<BuildPhase> phases) {
        Instant start = parseTime(runJson, "run_started_at");
        if (start == null) start = parseTime(runJson, "started_at");
        if (start == null) start = parseTime(runJson, "created_at");
        Instant end = parseTime(runJson, "completed_at");
        if (end == null) end = parseTime(runJson, "updated_at");
        if (start != null && end != null) return Math.max(0L, Duration.between(start, end).toMillis());
        long min = Long.MAX_VALUE;
        long max = Long.MIN_VALUE;
        if (phases != null) {
            for (BuildPhase p : phases) {
                try {
                    long s = Instant.parse(p.startedAt).toEpochMilli();
                    long e = Instant.parse(p.completedAt).toEpochMilli();
                    min = Math.min(min, s);
                    max = Math.max(max, e);
                } catch (Exception ignored) {}
            }
        }
        return min == Long.MAX_VALUE ? 0L : Math.max(0L, max - min);
    }

    public static JSONObject buildGitHubRun(String packetId, String repo, long runId, String runUrl,
                                            String branch, String commitSha, JSONObject runJson,
                                            JSONObject jobsResponse) throws JSONException {
        List<BuildPhase> phases = phasesFromJobs(jobsResponse);
        String status = runJson == null ? "queued" : runJson.optString("status", "queued");
        if (!"queued".equals(status) && !"in_progress".equals(status) && !"completed".equals(status)) {
            status = "queued";
        }
        String conclusion = runJson == null ? "" : runJson.optString("conclusion", "");
        if (!"success".equals(conclusion) && !"failure".equals(conclusion)
                && !"cancelled".equals(conclusion) && !"skipped".equals(conclusion)) {
            conclusion = "";
        }
        Instant started = parseTime(runJson, "run_started_at");
        if (started == null) started = parseTime(runJson, "started_at");
        if (started == null) started = parseTime(runJson, "created_at");
        if (started == null && !phases.isEmpty()) {
            try { started = Instant.parse(phases.get(0).startedAt); } catch (Exception ignored) {}
        }
        if (started == null) started = Instant.now();
        String completedAt = "";
        if ("completed".equals(status)) {
            Instant end = parseTime(runJson, "completed_at");
            if (end == null) end = parseTime(runJson, "updated_at");
            if (end == null && !phases.isEmpty()) {
                try { end = Instant.parse(phases.get(phases.size() - 1).completedAt); } catch (Exception ignored) {}
            }
            if (end == null) end = started;
            completedAt = end.toString();
        }
        JSONArray phaseArray = new JSONArray();
        for (BuildPhase p : phases) phaseArray.put(p.toJson());
        JSONObject out = new JSONObject()
                .put("id", EcosystemProtocol.newId())
                .put("packet_id", packetId)
                .put("repo", repo == null ? "" : repo)
                .put("run_id", runId)
                .put("run_url", runUrl == null ? "" : runUrl)
                .put("branch", branch == null ? "" : branch)
                .put("commit_sha", commitSha == null ? "" : commitSha)
                .put("started_at", started.toString())
                .put("completed_at", completedAt.isEmpty() ? JSONObject.NULL : completedAt)
                .put("status", status)
                .put("conclusion", conclusion.isEmpty() ? JSONObject.NULL : conclusion)
                .put("phases", phaseArray)
                .put("total_duration_ms", totalDurationMs(runJson, phases));
        return out;
    }

    private static Instant parseTime(JSONObject o, String key) {
        if (o == null || !o.has(key) || o.isNull(key)) return null;
        String value = o.optString(key, "");
        if (value.isEmpty()) return null;
        try {
            return Instant.parse(value);
        } catch (Exception e) {
            return null;
        }
    }
}
