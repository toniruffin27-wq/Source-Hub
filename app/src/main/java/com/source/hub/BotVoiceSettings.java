package com.source.hub;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persistent Per-Bot Voice, Speed, Language, and Neural Voice Pack Settings for every bot in SourceHub.
 */
public final class BotVoiceSettings {

    public static final class BotConfig {
        public final String botId;
        public final String displayName;
        public final String voiceName;
        public final float speed;
        public final String languageTag;
        public final String neuralVoiceId;

        public BotConfig(String botId, String displayName, String voiceName, float speed, String languageTag) {
            this(botId, displayName, voiceName, speed, languageTag, "");
        }

        public BotConfig(String botId, String displayName, String voiceName, float speed, String languageTag, String neuralVoiceId) {
            this.botId = botId == null || botId.trim().isEmpty() ? "eve" : botId.trim().toLowerCase();
            this.displayName = displayName == null || displayName.trim().isEmpty() ? "Eve" : displayName.trim();
            this.voiceName = voiceName == null || voiceName.trim().isEmpty() ? "Eve" : voiceName.trim();
            this.speed = clampSpeed(speed);
            this.languageTag = languageTag == null || languageTag.trim().isEmpty() ? "en-US" : languageTag.trim();
            this.neuralVoiceId = neuralVoiceId == null ? "" : neuralVoiceId.trim();
        }

        public String composerHint() {
            return composerHintFor(displayName);
        }
    }

    private final File file;

    public BotVoiceSettings(File baseDir) {
        baseDir.mkdirs();
        this.file = new File(baseDir, "bot-voice-settings.json");
    }

    public static float clampSpeed(float speed) {
        if (Float.isNaN(speed) || Float.isInfinite(speed)) return 1.0f;
        return Math.max(0.75f, Math.min(1.50f, speed));
    }

    public static String composerHintFor(String botDisplayName) {
        String clean = botDisplayName == null ? "" : botDisplayName.trim();
        return "Ask " + (clean.isEmpty() ? "Eve" : clean);
    }

    public synchronized BotConfig get(String botId, String defaultDisplayName) {
        String key = normalizeId(botId);
        JSONObject root = load();
        JSONObject o = root.optJSONObject(key);
        if (o != null) {
            return new BotConfig(
                    key,
                    o.optString("displayName", defaultNameFor(key, defaultDisplayName)),
                    o.optString("voiceName", defaultVoiceFor(key)),
                    (float) o.optDouble("speed", 1.0),
                    o.optString("languageTag", "en-US"),
                    o.optString("neuralVoiceId", "")
            );
        }
        return new BotConfig(key, defaultNameFor(key, defaultDisplayName), defaultVoiceFor(key), 1.0f, "en-US", "");
    }

    public synchronized void save(BotConfig cfg) {
        if (cfg == null) return;
        JSONObject root = load();
        try {
            root.put(normalizeId(cfg.botId), new JSONObject()
                    .put("displayName", cfg.displayName)
                    .put("voiceName", cfg.voiceName)
                    .put("speed", clampSpeed(cfg.speed))
                    .put("languageTag", cfg.languageTag)
                    .put("neuralVoiceId", cfg.neuralVoiceId));
            persist(root);
        } catch (Exception ignored) {}
    }

    public synchronized Map<String, BotConfig> listAll() {
        Map<String, BotConfig> out = new LinkedHashMap<>();
        out.put("eve", get("eve", "Eve"));
        out.put("sevz", get("sevz", "SEVZ"));
        out.put("sourcebots", get("sourcebots", "SourceBots"));
        out.put("gsai", get("gsai", "Great Source AI"));
        JSONObject root = load();
        Iterator<String> keys = root.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            if (!out.containsKey(k)) {
                out.put(k, get(k, k));
            }
        }
        return out;
    }

    private static String normalizeId(String id) {
        return id == null || id.trim().isEmpty() ? "eve" : id.trim().toLowerCase();
    }

    private static String defaultNameFor(String id, String fallback) {
        if (fallback != null && !fallback.trim().isEmpty()) return fallback.trim();
        switch (id) {
            case "sevz": return "SEVZ";
            case "sourcebots": return "SourceBots";
            case "gsai": return "Great Source AI";
            default: return "Eve";
        }
    }

    private static String defaultVoiceFor(String id) {
        switch (id) {
            case "sevz": return "Ara";
            case "sourcebots": return "Rex";
            case "gsai": return "Leo";
            default: return "Eve";
        }
    }

    private JSONObject load() {
        if (!file.isFile()) return new JSONObject();
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] b = new byte[(int) Math.min(file.length(), 100_000)];
            int n = in.read(b);
            return n > 0 ? new JSONObject(new String(b, 0, n, StandardCharsets.UTF_8)) : new JSONObject();
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private void persist(JSONObject o) {
        try (FileOutputStream out = new FileOutputStream(file, false)) {
            out.write(o.toString(2).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }
}
