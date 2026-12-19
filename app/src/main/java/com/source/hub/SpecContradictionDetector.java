package com.source.hub;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Spec Contradiction Detector:
 * Automatically scans requirements, specs, and pending changes against Kate's standing rules
 * and flags conflicting requirements BEFORE any build starts.
 */
public final class SpecContradictionDetector {

    public static final class Conflict {
        public final String ruleId;
        public final String severity;
        public final String description;

        public Conflict(String ruleId, String severity, String description) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.description = description;
        }

        @Override
        public String toString() {
            return "[" + severity + "] " + ruleId + ": " + description;
        }
    }

    public List<Conflict> scan(String specOrChangeText) {
        List<Conflict> out = new ArrayList<>();
        if (specOrChangeText == null || specOrChangeText.trim().isEmpty()) return out;
        String low = specOrChangeText.toLowerCase(Locale.US);

        if (low.contains("flag_secure") || low.contains("prevent screenshots")) {
            out.add(new Conflict("RULE_NO_SCREENSHOT_BLOCK_FLAG", "BLOCKER",
                    "Contradicts standing rule: SCREENSHOT_BLOCK_FLAG / screenshot prevention is strictly banned."));
        }
        if (low.contains("android.speech.speechrecognizer") || low.contains("use google speech")) {
            out.add(new Conflict("RULE_NO_GOOGLE_ASR", "BLOCKER",
                    "Contradicts voice rule: Google SpeechRecognizer is banned; use bundled offline sherpa-onnx Zipformer."));
        }
        if (low.contains("untested") && (low.contains("apk") || low.contains("banner") || low.contains("release"))) {
            out.add(new Conflict("RULE_NO_UNVERIFIED_MARKER_LABELS", "BLOCKER",
                    "Contradicts standing rule: UNVERIFIED_MARKER markers/labels/filenames are prohibited."));
        }
        if (low.contains("re-prompt pin on resume") || low.contains("idle re-lock timer") || low.contains("pin on every screen")) {
            out.add(new Conflict("RULE_PIN_PROCESS_LIFETIME", "BLOCKER",
                    "Contradicts PIN policy: 0110 unlocks once at cold start for the process lifetime."));
        }
        if (low.contains("x86_64 only") || low.contains("emulator-only apk")) {
            out.add(new Conflict("RULE_ARM64_REQUIRED", "BLOCKER",
                    "Contradicts Tab S11 hardware rule: APK native-code must include arm64-v8a."));
        }
        if (low.contains("zip bundle") || low.contains("upload as zip")) {
            out.add(new Conflict("RULE_NO_ZIP_DELIVERY", "HIGH",
                    "Contradicts delivery rule: upload individual APK/files to Drive root, not zip archives."));
        }
        if (low.contains("zoom meeting join") || low.contains("teams meeting bot")) {
            out.add(new Conflict("RULE_EXCLUDE_MEETING_BOT", "MEDIUM",
                    "Contradicts Tab S11 exclusion: Zoom/Meet/Teams live meeting joining is explicitly excluded."));
        }
        if (low.contains("plain white background") && low.contains("no wallpaper")) {
            out.add(new Conflict("RULE_UNIFIED_WALLPAPER", "HIGH",
                    "Contradicts visual rule: every page must use the unified bold blue-sky-offwhite-peach wallpaper."));
        }
        return out;
    }

    public boolean hasBlockers(List<Conflict> conflicts) {
        if (conflicts == null) return false;
        for (Conflict c : conflicts) {
            if ("BLOCKER".equals(c.severity)) return true;
        }
        return false;
    }
}
