package com.source.hub;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Expanded Executive Judgment & Novel-Situation Reasoning Layer:
 * Goes beyond fixed trained/keyword rules to handle novel, ambiguous, multi-step,
 * or complicated situations:
 *  - Situation Analysis & Multi-Step Decomposition
 *  - Consequence & Reversibility Classification (autonomous reversible execution vs
 *    one crisp spoken confirmation for consequential/irreversible actions)
 *  - Conflict & Tradeoff Resolution + Honest Blocker Reporting
 *  - Durable User Preference / Decision Memory Learning
 */
public final class ExecutiveJudgmentEngine {

    public enum SituationType {
        DIRECT_ACTION,
        MULTI_STEP_PROJECT,
        AMBIGUOUS_GOAL,
        TROUBLESHOOTING,
        CONFLICTING_CONSTRAINTS,
        CONVERSATIONAL_INQUIRY,
        POLICY_BLOCKED
    }

    public enum Reversibility {
        REVERSIBLE_AUTONOMOUS,
        CONSEQUENTIAL_CONFIRM,
        POLICY_BLOCKED
    }

    public enum ActionPosture {
        AUTONOMOUS_EXECUTE,
        CONFIRM_SPOKEN_ONCE,
        CLARIFY_OR_RESOLVE,
        BLOCK
    }

    public static final class SubStep {
        public final int order;
        public final String description;
        public final String toolHint;
        public final boolean reversible;

        public SubStep(int order, String description, String toolHint, boolean reversible) {
            this.order = order;
            this.description = description;
            this.toolHint = toolHint;
            this.reversible = reversible;
        }
    }

    public static final class ContextSnapshot {
        public final boolean hasGitHubToken;
        public final boolean hasCloudLlmKey;
        public final boolean hasTelephonyEndpoint;
        public final boolean hasCloudflareBridge;
        public final boolean ollamaReachable;
        public final String activeBotName;

        public ContextSnapshot(boolean hasGitHubToken,
                               boolean hasCloudLlmKey,
                               boolean hasTelephonyEndpoint,
                               boolean hasCloudflareBridge,
                               boolean ollamaReachable,
                               String activeBotName) {
            this.hasGitHubToken = hasGitHubToken;
            this.hasCloudLlmKey = hasCloudLlmKey;
            this.hasTelephonyEndpoint = hasTelephonyEndpoint;
            this.hasCloudflareBridge = hasCloudflareBridge;
            this.ollamaReachable = ollamaReachable;
            this.activeBotName = activeBotName == null || activeBotName.trim().isEmpty() ? "Eve" : activeBotName.trim();
        }

        public static ContextSnapshot defaults() {
            return new ContextSnapshot(false, false, false, true, false, "Eve");
        }
    }

    public static final class Analysis {
        public final SituationType situationType;
        public final Reversibility reversibility;
        public final ActionPosture posture;
        public final boolean requiresSpokenConfirmation;
        public final String spokenConfirmationPrompt;
        public final List<SubStep> subSteps;
        public final List<String> missingContext;
        public final List<String> honestBlockers;
        public final List<String> tradeoffs;
        public final List<String> learnedPreferences;
        public final List<String> relevantMemories;
        public final String summary;

        public Analysis(SituationType situationType,
                        Reversibility reversibility,
                        ActionPosture posture,
                        boolean requiresSpokenConfirmation,
                        String spokenConfirmationPrompt,
                        List<SubStep> subSteps,
                        List<String> missingContext,
                        List<String> honestBlockers,
                        List<String> tradeoffs,
                        List<String> learnedPreferences,
                        List<String> relevantMemories,
                        String summary) {
            this.situationType = situationType;
            this.reversibility = reversibility;
            this.posture = posture;
            this.requiresSpokenConfirmation = requiresSpokenConfirmation;
            this.spokenConfirmationPrompt = spokenConfirmationPrompt == null ? "" : spokenConfirmationPrompt;
            this.subSteps = Collections.unmodifiableList(subSteps);
            this.missingContext = Collections.unmodifiableList(missingContext);
            this.honestBlockers = Collections.unmodifiableList(honestBlockers);
            this.tradeoffs = Collections.unmodifiableList(tradeoffs);
            this.learnedPreferences = Collections.unmodifiableList(learnedPreferences);
            this.relevantMemories = Collections.unmodifiableList(relevantMemories);
            this.summary = summary == null ? "" : summary;
        }

        public String toTraceString() {
            StringBuilder sb = new StringBuilder();
            sb.append("Situation: ").append(situationType)
              .append(" | Reversibility: ").append(reversibility)
              .append(" | Posture: ").append(posture);
            if (!subSteps.isEmpty()) {
                sb.append("\nPlan (").append(subSteps.size()).append(" steps):");
                for (SubStep s : subSteps) {
                    sb.append("\n  ").append(s.order).append(". ").append(s.description)
                      .append(" [").append(s.toolHint).append(s.reversible ? ", reversible" : ", consequential").append("]");
                }
            }
            if (!honestBlockers.isEmpty()) {
                sb.append("\nHonest Blockers: ").append(String.join("; ", honestBlockers));
            }
            if (!tradeoffs.isEmpty()) {
                sb.append("\nTradeoffs: ").append(String.join("; ", tradeoffs));
            }
            if (!learnedPreferences.isEmpty()) {
                sb.append("\nLearned into Memory: ").append(String.join("; ", learnedPreferences));
            }
            return sb.toString();
        }
    }

    private static final Pattern PREF_PATTERN = Pattern.compile(
            "(?i)\\b(always use|prefer|never use|remember that|from now on|my favorite|call me)\\s+([^.!?;\\n]{4,120})");

    private final SpecContradictionDetector contradictionDetector = new SpecContradictionDetector();
    private final AutoReviewEngine autoReview;
    private final MemoryStore memoryStore;

    public ExecutiveJudgmentEngine(AutoReviewEngine autoReview, MemoryStore memoryStore) {
        this.autoReview = autoReview;
        this.memoryStore = memoryStore;
    }

    public Analysis analyze(String request, boolean fromVoice, ContextSnapshot ctx) {
        ContextSnapshot snap = ctx == null ? ContextSnapshot.defaults() : ctx;
        String clean = request == null ? "" : request.trim();
        String low = clean.toLowerCase(Locale.US);

        if (clean.isEmpty()) {
            return new Analysis(SituationType.AMBIGUOUS_GOAL, Reversibility.REVERSIBLE_AUTONOMOUS,
                    ActionPosture.CLARIFY_OR_RESOLVE, false, "",
                    Collections.emptyList(),
                    Collections.singletonList("No concrete request was provided."),
                    Collections.emptyList(), Collections.emptyList(),
                    Collections.emptyList(), Collections.emptyList(),
                    "Tell me what you'd like to get done and I'll handle it.");
        }

        // 1. Hard safety & standing policy boundaries
        if (SafetyFilter.isBlocked(low)) {
            return new Analysis(SituationType.POLICY_BLOCKED, Reversibility.POLICY_BLOCKED,
                    ActionPosture.BLOCK, false, "",
                    Collections.emptyList(), Collections.emptyList(),
                    Collections.singletonList(SafetyFilter.refusalMessage()),
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                    SafetyFilter.refusalMessage());
        }
        List<SpecContradictionDetector.Conflict> conflicts = contradictionDetector.scan(clean);
        if (contradictionDetector.hasBlockers(conflicts)) {
            List<String> blockers = new ArrayList<>();
            for (SpecContradictionDetector.Conflict c : conflicts) {
                blockers.add(c.ruleId + ": " + c.description);
            }
            return new Analysis(SituationType.CONFLICTING_CONSTRAINTS, Reversibility.POLICY_BLOCKED,
                    ActionPosture.BLOCK, false, "",
                    Collections.emptyList(), Collections.emptyList(), blockers,
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                    "I can't apply that because it conflicts with your standing rules: " + blockers.get(0));
        }

        // 2. Pull relevant long-term memories & learn any newly stated durable preferences
        List<String> relevantMemories = findRelevantMemories(clean);
        List<String> learned = extractAndSavePreferences(clean);

        // 3. Decompose complex or multi-step requests into ordered sub-steps
        List<SubStep> steps = decomposeSteps(clean);

        // 4. Detect consequential / irreversible actions
        String consequentialActionType = classifyConsequentialAction(low);
        boolean isConsequential = consequentialActionType != null;

        // 5. Honest blocker detection (never fake missing credentials or unlinked providers)
        List<String> blockers = detectHonestBlockers(low, snap);

        // 6. Detect tradeoffs & missing context
        List<String> tradeoffs = detectTradeoffs(low);
        List<String> missing = detectMissingContext(low, steps);

        // 7. Classify situation type
        SituationType situation;
        if (!tradeoffs.isEmpty() && low.contains("both")) {
            situation = SituationType.CONFLICTING_CONSTRAINTS;
        } else if (low.contains("fix") || low.contains("crash") || low.contains("broken") || low.contains("error") || low.contains("heal")) {
            situation = SituationType.TROUBLESHOOTING;
        } else if (steps.size() >= 2) {
            situation = SituationType.MULTI_STEP_PROJECT;
        } else if (!missing.isEmpty() && isAmbiguousStandalone(low)) {
            situation = SituationType.AMBIGUOUS_GOAL;
        } else if (looksLikeInquiry(low)) {
            situation = SituationType.CONVERSATIONAL_INQUIRY;
        } else {
            situation = SituationType.DIRECT_ACTION;
        }

        // 8. Reversibility & approval posture
        if (isConsequential) {
            AutoReviewEngine.Policy policy = autoReview != null
                    ? autoReview.evaluate(consequentialActionType, fromVoice)
                    : AutoReviewEngine.Policy.ASK_FIRST;
            if (policy == AutoReviewEngine.Policy.DENY) {
                return new Analysis(SituationType.POLICY_BLOCKED, Reversibility.POLICY_BLOCKED,
                        ActionPosture.BLOCK, false, "", steps, missing,
                        Collections.singletonList("Blocked by Auto Review policy (DENY) for " + consequentialActionType + "."),
                        tradeoffs, learned, relevantMemories,
                        "That action (" + consequentialActionType + ") is blocked by your Auto Review rules.");
            }
            String prompt = buildConfirmationPrompt(consequentialActionType, clean);
            return new Analysis(situation, Reversibility.CONSEQUENTIAL_CONFIRM,
                    ActionPosture.CONFIRM_SPOKEN_ONCE, true, prompt, steps, missing,
                    blockers, tradeoffs, learned, relevantMemories, prompt);
        }

        // Reversible actions execute autonomously with sensible defaults
        String summary;
        if (!blockers.isEmpty()) {
            summary = "I checked what's needed before running this: " + String.join(" ", blockers);
        } else if (steps.size() >= 2) {
            summary = "I broke that into " + steps.size() + " ordered steps and can run them straight through.";
        } else {
            summary = "Clear to execute autonomously.";
        }

        return new Analysis(situation, Reversibility.REVERSIBLE_AUTONOMOUS,
                ActionPosture.AUTONOMOUS_EXECUTE, false, "", steps, missing,
                blockers, tradeoffs, learned, relevantMemories, summary);
    }

    public static String classifyConsequentialAction(String low) {
        if (low.matches(".*\\b(send email|email to|send an email|send text|send sms|send message|post to|publish publicly|tweet|post on tiktok|post on instagram)\\b.*")) {
            return "external_send";
        }
        if (low.matches(".*\\b(buy|purchase|checkout|place order|pay for|charge my card|transfer money|send money)\\b.*")) {
            return "financial_purchase";
        }
        if (low.matches(".*\\b(delete all|wipe all|erase everything|clear vault|delete repository|delete repo|factory reset|permanently delete)\\b.*")) {
            return "irreversible_delete";
        }
        if (low.matches(".*\\b(change password|delete account|revoke token|transfer ownership)\\b.*")) {
            return "account_change";
        }
        return null;
    }

    private static String buildConfirmationPrompt(String actionType, String request) {
        switch (actionType) {
            case "external_send":
                return "Before I send that external message, say yes to confirm you want it sent.";
            case "financial_purchase":
                return "Before I submit any purchase or payment, say yes to confirm you want me to proceed.";
            case "irreversible_delete":
                return "That would permanently delete data. Say yes to confirm you want me to go ahead.";
            case "account_change":
                return "That changes account security settings. Say yes to confirm you want me to apply it.";
            default:
                return "Say yes to confirm you want me to go ahead with: " + request;
        }
    }

    private List<SubStep> decomposeSteps(String clean) {
        List<SubStep> out = new ArrayList<>();
        String[] parts = clean.split("(?i)\\s*(?:,|;|\\band then\\b|\\bafter that\\b|\\bthen\\b|\\balso\\b|\\bplus\\b)\\s*");
        int order = 1;
        for (String raw : parts) {
            String p = raw.trim();
            if (p.length() < 3) continue;
            String low = p.toLowerCase(Locale.US);
            String tool = inferToolHint(low);
            boolean rev = classifyConsequentialAction(low) == null;
            out.add(new SubStep(order++, p, tool, rev));
        }
        if (out.isEmpty()) {
            String low = clean.toLowerCase(Locale.US);
            out.add(new SubStep(1, clean, inferToolHint(low), classifyConsequentialAction(low) == null));
        }
        return out;
    }

    public static String inferToolHint(String low) {
        if (low.contains("new app") || low.contains("create an app") || low.contains("build me an app") || low.contains("scaffold")) {
            return "create_new_app";
        }
        if (low.contains("picture of") || low.contains("image of") || low.contains("photo of") || low.contains("draw ") || low.contains("generate image")) {
            return "generate_image";
        }
        if (low.contains("fix") || low.contains("heal") || low.contains("ci error") || low.contains("broken")) {
            return "self_heal_repo";
        }
        if (low.contains("upgrade") || low.contains("build") || low.contains("install")) {
            return "ecosystem_app_pipeline";
        }
        if (low.contains("remember") || low.contains("save memory") || low.contains("memory")) {
            return "memory_save";
        }
        if (low.contains("webhook") || low.contains("cloudflare") || low.contains("bridge")) {
            return "cloud_status";
        }
        if (low.contains("termux") || low.contains("shell")) {
            return "termux_run";
        }
        if (low.contains("cloud computer") || low.contains("cloud linux")) {
            return "cloud_computer_exec";
        }
        return "live_reasoning";
    }

    private List<String> detectHonestBlockers(String low, ContextSnapshot snap) {
        List<String> blockers = new ArrayList<>();
        if ((low.contains("new app") || low.contains("create an app") || low.contains("create repo") || low.contains("push to github"))
                && !snap.hasGitHubToken) {
            blockers.add("GitHub token isn't saved in your Vault yet (save a secret labeled 'GitHub' in Memory & Vault so I can create repos and trigger builds).");
        }
        if ((low.contains("phone call") || low.contains("twilio") || low.contains("ai phone line"))
                && !snap.hasTelephonyEndpoint) {
            blockers.add("Cloud AI telephony needs a live Twilio or telephony webhook endpoint configured in Cloud Services.");
        }
        return blockers;
    }

    private List<String> detectTradeoffs(String low) {
        List<String> out = new ArrayList<>();
        if (low.contains("offline") && (low.contains("cloud") || low.contains("live web") || low.contains("public url"))) {
            out.add("Offline-only execution conflicts with live cloud access — I'll run locally first and use the cloud only for the web/publishing step.");
        }
        if (low.contains("fast") && (low.contains("exhaustive") || low.contains("full audit"))) {
            out.add("Speed vs. thoroughness — I'll run a quick check first and keep deeper verification running right behind it.");
        }
        return out;
    }

    private List<String> detectMissingContext(String low, List<SubStep> steps) {
        List<String> missing = new ArrayList<>();
        if ((low.contains("send email") || low.contains("email")) && !low.contains("@") && !low.contains("kingdomofkate")) {
            missing.add("Recipient email address");
        }
        if ((low.contains("new app") || low.contains("build me an app")) && extractAppName(low).isEmpty()) {
            missing.add("App name (I can suggest a clean default if you want)");
        }
        return missing;
    }

    public static String extractAppName(String text) {
        if (text == null) return "";
        Matcher m = Pattern.compile("(?i)(?:called|named)\\s+[\"']?([A-Za-z][A-Za-z0-9 _-]{1,30})[\"']?").matcher(text);
        if (m.find()) {
            return m.group(1).trim().replaceAll("\\s+(?:app|for me|please|now)$", "").trim();
        }
        return "";
    }

    private static boolean isAmbiguousStandalone(String low) {
        return low.length() < 18 && (low.equals("do it") || low.equals("fix it") || low.equals("handle that") || low.equals("make one"));
    }

    private static boolean looksLikeInquiry(String low) {
        return low.endsWith("?") || low.startsWith("what ") || low.startsWith("why ")
                || low.startsWith("how ") || low.startsWith("who ") || low.startsWith("when ")
                || low.startsWith("where ") || low.startsWith("can you explain");
    }

    private List<String> findRelevantMemories(String request) {
        List<String> out = new ArrayList<>();
        if (memoryStore == null) return out;
        List<MemoryStore.MemoryItem> all = memoryStore.list();
        if (all.isEmpty()) return out;

        String[] words = request.toLowerCase(Locale.US).split("[^a-z0-9]+");
        Set<String> matched = new LinkedHashSet<>();
        for (MemoryStore.MemoryItem m : all) {
            String ml = m.text.toLowerCase(Locale.US);
            for (String w : words) {
                if (w.length() >= 4 && ml.contains(w)) {
                    matched.add(m.text);
                    break;
                }
            }
            if (matched.size() >= 6) break;
        }
        if (matched.isEmpty()) {
            for (int i = 0; i < Math.min(3, all.size()); i++) {
                matched.add(all.get(i).text);
            }
        }
        out.addAll(matched);
        return out;
    }

    private List<String> extractAndSavePreferences(String request) {
        List<String> learned = new ArrayList<>();
        if (memoryStore == null || request == null) return learned;
        Matcher m = PREF_PATTERN.matcher(request);
        List<MemoryStore.MemoryItem> existing = memoryStore.list();
        while (m.find()) {
            String fact = (m.group(1) + " " + m.group(2)).trim();
            boolean dup = false;
            for (MemoryStore.MemoryItem item : existing) {
                if (item.text.equalsIgnoreCase(fact)) {
                    dup = true;
                    break;
                }
            }
            if (!dup) {
                memoryStore.add(fact);
                learned.add(fact);
            }
        }
        return learned;
    }
}
