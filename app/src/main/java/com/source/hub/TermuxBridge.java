package com.source.hub;

import android.content.Context;
import android.content.Intent;

/**
 * Real Termux execution bridge via com.termux.RUN_COMMAND intent + local helper script generator.
 */
public final class TermuxBridge {
    public static final String ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND";
    public static final String TERMUX_PKG = "com.termux";
    public static final String TERMUX_SERVICE = "com.termux.app.RunCommandService";

    private TermuxBridge() {}

    public static Intent buildRunIntent(String command, String workDir, boolean background) {
        Intent intent = new Intent(ACTION_RUN_COMMAND);
        intent.setClassName(TERMUX_PKG, TERMUX_SERVICE);
        intent.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash");
        intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-lc", command == null ? "echo ready" : command});
        intent.putExtra("com.termux.RUN_COMMAND_WORKDIR",
                (workDir == null || workDir.isEmpty()) ? "/data/data/com.termux/files/home" : workDir);
        intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", background);
        return intent;
    }

    public static boolean dispatch(Context ctx, String command, String workDir, boolean background) {
        try {
            Intent i = buildRunIntent(command, workDir, background);
            ctx.startService(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String helperScript() {
        return "#!/data/data/com.termux/files/usr/bin/bash\n"
                + "# SourceHub Termux Bridge Helper (Ollama + Shell)\n"
                + "set -euo pipefail\n"
                + "mkdir -p ~/.termux\n"
                + "grep -q 'allow-external-apps=true' ~/.termux/termux.properties 2>/dev/null || echo 'allow-external-apps=true' >> ~/.termux/termux.properties\n"
                + "termux-reload-settings || true\n"
                + "pgrep -x ollama >/dev/null || (OLLAMA_HOST=127.0.0.1:11434 ollama serve > ~/.ollama.log 2>&1 &)\n"
                + "echo 'SourceHub Termux bridge & Ollama ready on 127.0.0.1:11434'\n";
    }
}
