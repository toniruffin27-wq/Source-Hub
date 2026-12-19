package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Autonomous Multi-Step Tool-Calling Planner for Eve & SourceHub Workbench.
 * Integrates Executive JudgmentEngine, SpecContradictionDetector, SelfHealingEngine,
 * CloudServices, AppManagerPipeline, and structured JSON tool execution.
 */
public final class AgentEngine {

    public static final class ToolCall {
        public final String tool;
        public final JSONObject args;
        public final String rationale;

        public ToolCall(String tool, JSONObject args, String rationale) {
            this.tool = tool;
            this.args = args == null ? new JSONObject() : args;
            this.rationale = rationale == null ? "" : rationale;
        }
    }

    public static final class Plan {
        public final JudgmentEngine.Assessment judgment;
        public final List<SpecContradictionDetector.Conflict> conflicts;
        public final List<ToolCall> steps;

        public Plan(JudgmentEngine.Assessment judgment,
                    List<SpecContradictionDetector.Conflict> conflicts,
                    List<ToolCall> steps) {
            this.judgment = judgment;
            this.conflicts = conflicts;
            this.steps = steps;
        }
    }

    private final JudgmentEngine judgmentEngine = new JudgmentEngine();
    private final SpecContradictionDetector contradictionDetector = new SpecContradictionDetector();

    public Plan plan(String userRequest, boolean fromKateVoice) {
        List<SpecContradictionDetector.Conflict> conflicts = contradictionDetector.scan(userRequest);
        boolean hasBlockers = contradictionDetector.hasBlockers(conflicts);
        String low = userRequest == null ? "" : userRequest.toLowerCase(Locale.US);
        boolean isDestructive = low.contains("delete") || low.contains("overwrite") || low.contains("remove")
                || low.contains("upgrade") || low.contains("install") || low.contains("fix");

        JudgmentEngine.Assessment assessment = judgmentEngine.evaluate(userRequest, hasBlockers, isDestructive, fromKateVoice);
        List<ToolCall> steps = new ArrayList<>();
        if (assessment.decision != JudgmentEngine.Decision.EXECUTE) {
            return new Plan(assessment, conflicts, steps);
        }

        // Structured multi-step tool routing
        try {
            if (low.contains("fix") || low.contains("heal") || low.contains("ci error") || low.contains("line 11")) {
                String repo = SelfHealingEngine.resolveRepo(userRequest);
                steps.add(new ToolCall("self_heal_repo", new JSONObject().put("repo", repo).put("request", userRequest),
                        "Diagnose root cause, patch repo/CI, rerun until green, and install verified APK."));
            }
            if (low.contains("upgrade") || low.contains("build") || low.contains("install")) {
                String repo = SelfHealingEngine.resolveRepo(userRequest);
                steps.add(new ToolCall("ecosystem_app_pipeline", new JSONObject().put("repo", repo).put("action", "build_and_install"),
                        "Run full ecosystem build, download, and install pipeline with zero extra prompts."));
            }
            if (low.contains("browse") || low.contains("open https://") || low.contains("automate page")) {
                steps.add(new ToolCall("browser_automate", new JSONObject().put("instruction", userRequest),
                        "Execute WebView DOM automation with Human Takeover support."));
            }
            if (low.contains("publish page") || low.contains("github pages") || low.contains("public url")) {
                steps.add(new ToolCall("cloud_publish_page", new JSONObject().put("request", userRequest),
                        "Publish interactive Page to GitHub Pages live public URL."));
            }
            if (low.contains("cloud computer") || low.contains("cloud vm") || low.contains("cloud linux")) {
                steps.add(new ToolCall("cloud_computer_exec", new JSONObject().put("command", userRequest),
                        "Run job on Always-On Cloud Linux Computer or GitHub Actions cloud.yml fallback."));
            }
            if (low.contains("termux") || low.contains("shell ") || low.contains("run command")) {
                steps.add(new ToolCall("termux_run", new JSONObject().put("command", userRequest),
                        "Dispatch command to Termux RUN_COMMAND bridge."));
            }
            if (low.contains("call ") || low.contains("dial ") || low.contains("reservation") || low.contains("book ")) {
                steps.add(new ToolCall("telephony_or_dialogue", new JSONObject().put("request", userRequest),
                        "Enforce Do Not Call list and execute outbound/triage call or booking dialogue tree."));
            }
            if (low.contains("remember ") || low.contains("save memory") || low.contains("delete memory")) {
                steps.add(new ToolCall("memory_crud", new JSONObject().put("request", userRequest),
                        "Update single-item MemoryStore and sync across EcosystemBus."));
            }
            if (low.contains("cart") || low.contains("checkout") || low.contains("buy ")) {
                steps.add(new ToolCall("shopping_cart", new JSONObject().put("request", userRequest),
                        "Update store-grouped Cart or initiate BrowserActivity checkout."));
            }
            if (low.contains("flight") || low.contains("travel") || low.contains("hotel")) {
                steps.add(new ToolCall("travel_search", new JSONObject().put("request", userRequest),
                        "Query live travel feed or rate-limited flight parser."));
            }
            if (steps.isEmpty()) {
                steps.add(new ToolCall("llm_reply", new JSONObject().put("prompt", userRequest),
                        "Stream response from local Termux Ollama/Llama model."));
            }
        } catch (Exception ignored) {}

        return new Plan(assessment, conflicts, steps);
    }

    public static List<ToolCall> parseModelToolJson(String rawJson) {
        List<ToolCall> out = new ArrayList<>();
        if (rawJson == null || rawJson.trim().isEmpty()) return out;
        try {
            int start = rawJson.indexOf('{');
            int end = rawJson.lastIndexOf('}');
            if (start < 0 || end <= start) return out;
            JSONObject obj = new JSONObject(rawJson.substring(start, end + 1));
            JSONArray arr = obj.optJSONArray("tool_calls");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject c = arr.getJSONObject(i);
                    out.add(new ToolCall(c.optString("tool", ""), c.optJSONObject("args"), c.optString("rationale", "")));
                }
            }
        } catch (Exception ignored) {}
        return out;
    }
}
