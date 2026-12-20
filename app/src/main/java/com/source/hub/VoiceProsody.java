package com.source.hub;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Dynamic Cadence, Prosody, 6 Core Character Voices (Eve, Ara, Rex, Sal, Leo, Una),
 * 11 Conversational Modes, Per-Bot Language Catalog, and Automatic Language Detection.
 */
public final class VoiceProsody {

    public static final class VoiceProfile {
        public final String name;
        public final String style;
        public final float pitch;
        public final float rate;
        public final String customSamplePath;

        public VoiceProfile(String name, String style, float pitch, float rate, String customSamplePath) {
            this.name = name;
            this.style = style;
            this.pitch = pitch;
            this.rate = rate;
            this.customSamplePath = customSamplePath == null ? "" : customSamplePath;
        }
    }

    public static final List<VoiceProfile> CORE_VOICES = Collections.unmodifiableList(Arrays.asList(
            new VoiceProfile("Eve", "Warm executive strategist, crisp cadence", 1.04f, 1.02f, ""),
            new VoiceProfile("Ara", "Bright, expressive, dynamic pacing", 1.12f, 1.05f, ""),
            new VoiceProfile("Rex", "Steady baritone, calm authority", 0.88f, 0.98f, ""),
            new VoiceProfile("Sal", "Grounded, dry wit, candid", 0.94f, 1.01f, ""),
            new VoiceProfile("Leo", "Focused technical lead, brisk", 0.96f, 1.06f, ""),
            new VoiceProfile("Una", "Clear, luminous, poised cadence", 1.06f, 1.00f, "")
    ));

    public static final Map<String, String> SUPPORTED_LANGUAGES;
    static {
        Map<String, String> langs = new LinkedHashMap<>();
        langs.put("en-US", "English (US)");
        langs.put("en-GB", "English (UK)");
        langs.put("es-ES", "Spanish");
        langs.put("fr-FR", "French");
        langs.put("de-DE", "German");
        langs.put("pt-BR", "Portuguese");
        langs.put("it-IT", "Italian");
        langs.put("ja-JP", "Japanese");
        langs.put("ko-KR", "Korean");
        langs.put("ar-SA", "Arabic");
        langs.put("hi-IN", "Hindi");
        SUPPORTED_LANGUAGES = Collections.unmodifiableMap(langs);
    }

    public static final Map<String, String> MODES;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("Assistant", "Direct, sharp, candid autonomous partner. Speak naturally like a live call.");
        m.put("Therapist", "Reflective, calm, grounding, empathetic active listener.");
        m.put("Meditation", "Slow, spacious, soothing cadence with gentle pauses.");
        m.put("Storyteller", "Vivid imagery, narrative rhythm, expressive phrasing.");
        m.put("Motivation", "High energy, decisive momentum, action-oriented coaching.");
        m.put("Debate", "Sharp, analytical, steel-manning counterarguments briskly.");
        m.put("Kids", "Playful, gentle, age-appropriate, encouraging curiosity.");
        m.put("Romantic", "Warm, affectionate, poetic, tender tone.");
        m.put("Conspiracy", "Playful investigative mystery-thriller framing.");
        m.put("Unhinged", "Wild, witty, high-voltage improvisational humor within safety bounds.");
        m.put("Custom", "Follow the user's custom persona instructions.");
        MODES = Collections.unmodifiableMap(m);
    }

    public static VoiceProfile findVoice(String name) {
        if (name != null) {
            for (VoiceProfile vp : CORE_VOICES) {
                if (vp.name.equalsIgnoreCase(name.trim())) return vp;
            }
        }
        return CORE_VOICES.get(0);
    }

    public static Locale localeForTag(String tag) {
        if (tag == null || tag.trim().isEmpty()) return Locale.US;
        Locale loc = Locale.forLanguageTag(tag.trim());
        return (loc == null || loc.getLanguage().isEmpty()) ? Locale.US : loc;
    }

    public static String languageNameForTag(String tag) {
        if (tag == null || tag.trim().isEmpty()) return "English (US)";
        String found = SUPPORTED_LANGUAGES.get(tag.trim());
        return found != null ? found : "English (US)";
    }

    public static float[] modulateProsody(VoiceProfile base, String mode, String text) {
        return modulateProsody(base, mode, text, 1.0f);
    }

    public static float[] modulateProsody(VoiceProfile base, String mode, String text, float userSpeedMultiplier) {
        float pitch = base.pitch;
        float rate = base.rate * BotVoiceSettings.clampSpeed(userSpeedMultiplier);
        if ("Meditation".equalsIgnoreCase(mode)) {
            rate *= 0.84f;
            pitch *= 0.96f;
        } else if ("Motivation".equalsIgnoreCase(mode) || "Debate".equalsIgnoreCase(mode)) {
            rate *= 1.08f;
            pitch *= 1.03f;
        }
        if (text != null) {
            if (text.contains("!")) {
                rate *= 1.04f;
                pitch *= 1.04f;
            } else if (text.contains("?")) {
                pitch *= 1.03f;
            } else if (text.length() > 220) {
                rate *= 1.03f;
            }
        }
        return new float[]{clamp(pitch, 0.7f, 1.4f), clamp(rate, 0.65f, 1.65f)};
    }

    public static Locale detectLanguage(String text) {
        if (text == null || text.trim().isEmpty()) return Locale.US;
        String low = text.toLowerCase(Locale.US);
        if (low.matches(".*\\b(hola|gracias|por favor|buenos dias|como estas)\\b.*")) return new Locale("es", "ES");
        if (low.matches(".*\\b(bonjour|merci|sil vous plait|comment ca va)\\b.*")) return Locale.FRENCH;
        if (low.matches(".*\\b(hallo|danke|bitte|guten tag)\\b.*")) return Locale.GERMAN;
        if (low.matches(".*\\b(ciao|grazie|per favore|buongiorno)\\b.*")) return Locale.ITALIAN;
        if (low.matches(".*\\b(ola|obrigado|por favor|bom dia)\\b.*")) return new Locale("pt", "BR");
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= 0x3040 && ch <= 0x30FF) return Locale.JAPANESE;
            if (ch >= 0xAC00 && ch <= 0xD7AF) return Locale.KOREAN;
            if (ch >= 0x4E00 && ch <= 0x9FFF) return Locale.SIMPLIFIED_CHINESE;
        }
        return Locale.US;
    }

    public static final String PREF_CUSTOM_MODE_PROMPT = "voice_custom_mode_prompt";

    /**
     * Builds a concise mode & language directive injected into both Live Call and regular chat system prompts.
     */
    public static String buildModeAndLanguageDirective(String mode, String customInstructions, String languageTag) {
        String m = (mode == null || mode.trim().isEmpty()) ? "Assistant" : mode.trim();
        String desc = MODES.get(m);
        if (desc == null) desc = MODES.get("Assistant");
        String langName = languageNameForTag(languageTag);
        StringBuilder sb = new StringBuilder();
        sb.append("Active Conversational Mode: ").append(m).append(" — ").append(desc);
        if ("Custom".equalsIgnoreCase(m) && customInstructions != null && !customInstructions.trim().isEmpty()) {
            sb.append(" Custom persona instructions: ").append(customInstructions.trim());
        }
        sb.append(" Reply naturally in ").append(langName).append(" (").append(languageTag == null || languageTag.trim().isEmpty() ? "en-US" : languageTag.trim()).append(") unless the user switches languages mid-conversation.");
        return sb.toString();
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
