package com.source.hub;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java Human Takeover & Browser Workflow State Machine:
 * Pauses an active automated browser workflow at SSO, passkey, CAPTCHA, QR, or bank card verification,
 * hands the live screen to Kate, and resumes the exact remaining steps when she taps Resume.
 */
public final class BrowserTakeoverState {
    public enum Mode { IDLE, AUTOMATING, HUMAN_TAKEOVER, COMPLETED }

    private Mode mode = Mode.IDLE;
    private String takeoverReason = "";
    private final List<String> pendingSteps = new ArrayList<>();
    private final List<String> completedSteps = new ArrayList<>();

    public synchronized void startWorkflow(List<String> steps) {
        pendingSteps.clear();
        completedSteps.clear();
        if (steps != null) pendingSteps.addAll(steps);
        takeoverReason = "";
        mode = pendingSteps.isEmpty() ? Mode.COMPLETED : Mode.AUTOMATING;
    }

    public synchronized String nextStep() {
        if (mode != Mode.AUTOMATING || pendingSteps.isEmpty()) {
            if (pendingSteps.isEmpty() && mode == Mode.AUTOMATING) mode = Mode.COMPLETED;
            return null;
        }
        String step = pendingSteps.get(0);
        if (requiresHumanTakeover(step)) {
            pauseForHuman("Human verification step: " + step);
            return null;
        }
        pendingSteps.remove(0);
        completedSteps.add(step);
        if (pendingSteps.isEmpty()) mode = Mode.COMPLETED;
        return step;
    }

    public synchronized void pauseForHuman(String reason) {
        this.takeoverReason = reason == null ? "Take control" : reason;
        this.mode = Mode.HUMAN_TAKEOVER;
    }

    public synchronized void resumeAfterHuman() {
        if (mode == Mode.HUMAN_TAKEOVER) {
            if (!pendingSteps.isEmpty() && requiresHumanTakeover(pendingSteps.get(0))) {
                completedSteps.add("HUMAN_COMPLETED: " + pendingSteps.remove(0));
            }
            takeoverReason = "";
            mode = pendingSteps.isEmpty() ? Mode.COMPLETED : Mode.AUTOMATING;
        }
    }

    public static boolean requiresHumanTakeover(String step) {
        if (step == null) return false;
        String low = step.toLowerCase();
        return low.contains("captcha") || low.contains("passkey") || low.contains("sso")
                || low.contains("qr") || low.contains("2fa") || low.contains("card verify");
    }

    public synchronized Mode getMode() { return mode; }
    public synchronized String getTakeoverReason() { return takeoverReason; }
    public synchronized List<String> getPendingSteps() { return new ArrayList<>(pendingSteps); }
    public synchronized List<String> getCompletedSteps() { return new ArrayList<>(completedSteps); }
}
