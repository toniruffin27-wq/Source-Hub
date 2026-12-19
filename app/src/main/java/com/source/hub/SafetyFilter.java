package com.source.hub;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Preserves minor-safety and explicit adult-content refusal filters across text and voice.
 */
public final class SafetyFilter {
    private SafetyFilter() {}

    private static final Pattern BLOCKED = Pattern.compile(
            "\\b(csam|child\\s+porn|underage\\s+sex|minor\\s+nude|explicit\\s+porn|hardcore\\s+porn|nsfw\\s+erotica)\\b",
            Pattern.CASE_INSENSITIVE
    );

    public static boolean isBlocked(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        return BLOCKED.matcher(text.toLowerCase(Locale.US)).find();
    }

    public static String refusalMessage() {
        return "I can't help with that request because it violates Source Hub's safety policy.";
    }
}
