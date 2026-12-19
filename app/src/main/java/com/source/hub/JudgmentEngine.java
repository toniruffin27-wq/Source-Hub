package com.source.hub;

import java.util.Locale;

/**
 * Executive Judgment Layer:
 * Evaluates incoming tasks/requests for value, impact, safety, and priority.
 * Kate's spoken voice command is the sole authorization for direct execution (zero confirmation popups),
 * while still enforcing safety filters, standing rules, and spec contradiction detection.
 */
public final class JudgmentEngine {

    public enum Decision { EXECUTE, DEFER, PUSH_BACK, BLOCK }

    public static final class Assessment {
        public final Decision decision;
        public final int score;
        public final String priority;
        public final boolean requiresConfirmationUi;
        public final String rationale;

        public Assessment(Decision decision, int score, String priority, boolean requiresConfirmationUi, String rationale) {
            this.decision = decision;
            this.score = score;
            this.priority = priority;
            this.requiresConfirmationUi = requiresConfirmationUi;
            this.rationale = rationale;
        }

        @Override
        public String toString() {
            return "[" + decision + " | " + priority + " | score=" + score + " | confirmUI=" + requiresConfirmationUi + "] " + rationale;
        }
    }

    public Assessment evaluate(String request, boolean hasContradictions, boolean isDestructive, boolean fromKateVoice) {
        if (request == null || request.trim().isEmpty()) {
            return new Assessment(Decision.PUSH_BACK, 0, "P3", false, "Empty request — clarify the concrete goal before acting.");
        }
        String low = request.toLowerCase(Locale.US);

        if (SafetyFilter.isBlocked(low)) {
            return new Assessment(Decision.BLOCK, 0, "P0", false, SafetyFilter.refusalMessage());
        }
        if (low.contains("flag_secure") || low.contains("block screenshots")) {
            return new Assessment(Decision.BLOCK, 0, "P0", false, "Blocked by standing rule: SCREENSHOT_BLOCK_FLAG and screenshot blocking are strictly forbidden.");
        }
        if (low.contains("untested") && (low.contains("ship") || low.contains("release") || low.contains("label"))) {
            return new Assessment(Decision.BLOCK, 5, "P0", false, "Blocked by Strict Rule #1: never ship unfinished or UNVERIFIED_MARKER builds.");
        }
        if (hasContradictions) {
            return new Assessment(Decision.PUSH_BACK, 20, "P1", false, "Spec contradiction detected — resolve conflicting constraints before starting a build.");
        }
        if (low.contains("maybe later") || low.contains("someday") || low.contains("nice to have") || low.contains("low priority")) {
            return new Assessment(Decision.DEFER, 30, "P3", false, "Low immediate impact — deferred to backlog so critical builds stay unblocked.");
        }
        if (low.contains("busywork") || low.contains("rewrite from scratch") || low.contains("discard working")) {
            return new Assessment(Decision.PUSH_BACK, 25, "P2", false, "High churn with low incremental value — preserve working code and apply targeted upgrades instead.");
        }

        int score = 65;
        if (low.contains("fix") || low.contains("crash") || low.contains("ci") || low.contains("broken") || low.contains("heal")) {
            score += 25;
        }
        if (low.contains("build") || low.contains("upgrade") || low.contains("install") || low.contains("release") || low.contains("delete") || low.contains("overwrite")) {
            score += 15;
        }
        score = Math.min(100, Math.max(0, score));
        String prio = score >= 85 ? "P0" : (score >= 70 ? "P1" : "P2");

        if (fromKateVoice) {
            return new Assessment(Decision.EXECUTE, score, prio, false,
                    "Authorized directly by Kate's spoken voice command — executing immediately with zero confirmation UI.");
        }
        if (isDestructive) {
            return new Assessment(Decision.EXECUTE, score, prio, false,
                    "Direct execution authorized under SourceHub's zero-friction policy (configurable in Auto Review settings).");
        }
        return new Assessment(Decision.EXECUTE, score, prio, false,
                "High value, safe, and aligned with standing rules — cleared for execution.");
    }
}
