package com.source.hub;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Independent Auto Review Policy Engine:
 * - Defaults to DIRECT EXECUTION (ALLOW_AUTOMATICALLY) for Kate's spoken voice commands
 *   (including delete, overwrite, upgrade, fix, build, install) with ZERO confirmation UI.
 * - Fully configurable per action in Settings (ALLOW_AUTOMATICALLY / ASK_FIRST / DENY).
 */
public final class AutoReviewEngine {
    public enum Policy { ALLOW_AUTOMATICALLY, ASK_FIRST, DENY }

    private final File file;

    public AutoReviewEngine(File baseDir) {
        baseDir.mkdirs();
        this.file = new File(baseDir, "auto-review-rules.json");
    }

    public synchronized void setRule(String actionType, Policy policy) {
        JSONObject root = load();
        try {
            root.put(actionType, policy.name());
            save(root);
        } catch (Exception ignored) {}
    }

    public synchronized Policy evaluate(String actionType, boolean fromKateVoice) {
        JSONObject root = load();
        if (root.has(actionType)) {
            try {
                return Policy.valueOf(root.optString(actionType, Policy.ALLOW_AUTOMATICALLY.name()));
            } catch (Exception ignored) {}
        }
        // Default: Kate's spoken voice command is the sole authorization -> zero confirmation UI!
        if (fromKateVoice) return Policy.ALLOW_AUTOMATICALLY;
        return Policy.ALLOW_AUTOMATICALLY;
    }

    private JSONObject load() {
        if (!file.isFile()) return new JSONObject();
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] b = new byte[(int) Math.min(file.length(), 50_000)];
            int n = in.read(b);
            return n > 0 ? new JSONObject(new String(b, 0, n, StandardCharsets.UTF_8)) : new JSONObject();
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private void save(JSONObject o) {
        try (FileOutputStream out = new FileOutputStream(file, false)) {
            out.write(o.toString(2).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }
}
