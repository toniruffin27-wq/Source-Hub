package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Autonomous Conversation & Decision-Tree Engine:
 * Supports outbound triage, appointment/reservation booking, alternative-slot negotiation,
 * structured allergy/special-request capture, and rules-based agent/human escalation.
 */
public final class DialogueTreeEngine {

    public static final class StepOutcome {
        public final String nextReply;
        public final String state;
        public final boolean escalateToHuman;
        public final JSONObject capturedData;

        public StepOutcome(String nextReply, String state, boolean escalateToHuman, JSONObject capturedData) {
            this.nextReply = nextReply;
            this.state = state;
            this.escalateToHuman = escalateToHuman;
            this.capturedData = capturedData;
        }
    }

    private final List<String> alternativeSlots = new ArrayList<>();
    private final JSONObject captured = new JSONObject();
    private int slotIndex = 0;

    public DialogueTreeEngine(String requestedSlot, List<String> backups) {
        try {
            captured.put("requestedSlot", requestedSlot == null ? "7:00 PM" : requestedSlot);
            captured.put("allergies", new JSONArray());
            captured.put("specialRequests", new JSONArray());
        } catch (Exception ignored) {}
        if (backups != null) alternativeSlots.addAll(backups);
        if (alternativeSlots.isEmpty()) {
            alternativeSlots.add("7:30 PM");
            alternativeSlots.add("8:00 PM");
        }
    }

    public StepOutcome processCounterpartyTurn(String heard) {
        String low = heard == null ? "" : heard.toLowerCase(Locale.US);
        try {
            if (low.contains("allergy") || low.contains("peanut") || low.contains("gluten") || low.contains("shellfish")) {
                captured.getJSONArray("allergies").put(heard.trim());
            }
            if (low.contains("window") || low.contains("quiet") || low.contains("booth") || low.contains("birthday")) {
                captured.getJSONArray("specialRequests").put(heard.trim());
            }
            if (low.contains("credit card") || low.contains("deposit") || low.contains("manager") || low.contains("speak to owner") || low.contains("verify identity")) {
                captured.put("escalationReason", heard.trim());
                return new StepOutcome(
                        "One moment — I'm ringing Kate right now to take over this verification step.",
                        "ESCALATE_HUMAN", true, captured);
            }
            if (low.contains("booked") || low.contains("confirmed") || low.contains("see you")) {
                captured.put("confirmed", true);
                return new StepOutcome(
                        "Thank you! Could you confirm the confirmation number so I can log it?",
                        "CONFIRMED", false, captured);
            }
            if (low.contains("full") || low.contains("unavailable") || low.contains("no tables") || low.contains("booked up")) {
                if (slotIndex < alternativeSlots.size()) {
                    String alt = alternativeSlots.get(slotIndex++);
                    captured.put("negotiatedSlot", alt);
                    return new StepOutcome(
                            "No problem — do you have availability at " + alt + " instead?",
                            "NEGOTIATING_SLOT", false, captured);
                }
                return new StepOutcome(
                        "Understood. Let me check with Kate on another day and follow up.",
                        "ESCALATE_HUMAN", true, captured);
            }
        } catch (Exception ignored) {}
        return new StepOutcome(
                "Got it — please note any special requests and confirm the time slot for Kate.",
                "ACTIVE", false, captured);
    }

    public JSONObject getCaptured() {
        return captured;
    }
}
