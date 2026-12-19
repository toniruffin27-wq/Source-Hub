package com.source.hub;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * One-Button & Voice Ecosystem App Manager (Upgrade / Fix / Build / Download / Install).
 * Executes directly for SEVZ, SourceBots, Great Source AI, and SourceHub with ZERO repeated confirmation prompts
 * (and ZERO confirmation UI on Kate's spoken voice commands).
 */
public final class AppManagerPipeline {

    public static final class AppTarget {
        public final String displayName;
        public final String packageName;
        public final String repo;
        public final String workflowFile;

        public AppTarget(String displayName, String packageName, String repo, String workflowFile) {
            this.displayName = displayName;
            this.packageName = packageName;
            this.repo = repo;
            this.workflowFile = workflowFile;
        }
    }

    public static final AppTarget[] TARGETS = {
            new AppTarget("SEVZ", EcosystemPins.SEVZ, "toniruffin27-wq/sevz", "build.yml"),
            new AppTarget("SourceBots", EcosystemPins.SOURCEBOTS, "toniruffin27-wq/sourcebots", "build.yml"),
            new AppTarget("Great Source AI", EcosystemPins.GSAI, "toniruffin27-wq/great-source-ai", "build.yml"),
            new AppTarget("SourceHub", EcosystemPins.SOURCEHUB, "toniruffin27-wq/Source-Hub", "blank.yml")
    };

    public static AppTarget findByNameOrRepo(String q) {
        if (q == null) return TARGETS[3];
        String low = q.toLowerCase();
        for (AppTarget t : TARGETS) {
            if (low.contains(t.displayName.toLowerCase().replace(" ", ""))
                    || low.contains(t.repo.toLowerCase())
                    || low.contains(t.packageName.toLowerCase())) {
                return t;
            }
        }
        if (low.contains("sev")) return TARGETS[0];
        if (low.contains("bot")) return TARGETS[1];
        if (low.contains("great")) return TARGETS[2];
        return TARGETS[3];
    }

    public static String runPipeline(Context ctx, AppTarget target, String action, String githubToken, boolean triggerInstall) {
        StringBuilder log = new StringBuilder();
        log.append("Ecosystem Pipeline [").append(action).append("] -> ").append(target.displayName)
                .append(" (").append(target.repo).append(")\n");
        if (githubToken == null || githubToken.trim().isEmpty()) {
            log.append("GitHub token not set in Vault — add token in Vault/Settings to run live remote build & install.");
            return log.toString();
        }
        GitHubCodingClient gh = new GitHubCodingClient(githubToken);
        if ("fix".equalsIgnoreCase(action)) {
            SelfHealingEngine healer = new SelfHealingEngine();
            log.append(healer.healEcosystemRepo(target.repo, githubToken, 3)).append("\n");
        } else {
            boolean dispatched = gh.dispatchWorkflow(target.repo, target.workflowFile, "main", null);
            log.append("Workflow ").append(target.workflowFile).append(" dispatch: ")
                    .append(dispatched ? "OK" : "using latest release").append("\n");
        }

        JSONObject latestRun = gh.getLatestWorkflowRun(target.repo);
        log.append("Latest CI run #").append(latestRun.optLong("id", 0))
                .append(" status=").append(latestRun.optString("status", "unknown"))
                .append(" conclusion=").append(latestRun.optString("conclusion", "pending")).append("\n");

        String apkUrl = gh.getLatestReleaseApkUrl(target.repo);
        if (apkUrl.isEmpty()) {
            log.append("No release APK asset found yet — waiting for CI release.");
            return log.toString();
        }
        log.append("Release APK: ").append(apkUrl).append("\n");

        if (triggerInstall && ctx != null) {
            File out = new File(ctx.getCacheDir(), target.displayName.replace(" ", "") + "-latest.apk");
            if (downloadTo(apkUrl, githubToken, out)) {
                log.append("Downloaded ").append(out.length()).append(" bytes -> launching Android installer.\n");
                Uri uri = Uri.parse("content://com.source.hub.files/" + out.getName());
                Intent install = new Intent(Intent.ACTION_VIEW);
                install.setDataAndType(uri, "application/vnd.android.package-archive");
                install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    ctx.startActivity(install);
                } catch (Exception e) {
                    log.append("Installer handoff note: ").append(e.getMessage());
                }
            } else {
                log.append("APK download failed — verify network/token.");
            }
        }
        return log.toString();
    }

    private static boolean downloadTo(String urlStr, String token, File dest) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(60000);
            if (token != null && !token.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + token);
            }
            try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(dest, false)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            conn.disconnect();
            return dest.isFile() && dest.length() > 1000;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Creates a brand-new Android app repository from scratch on Kate's GitHub,
     * commits all Gradle + MainActivity (v7 zero-blue executive theme) + CI release workflow files,
     * and dispatches the APK build workflow end-to-end.
     */
    public static AppScaffolder.ScaffoldResult createAndBuildNewApp(
            String appName, String description, String githubToken, boolean isPrivate) {
        return AppScaffolder.createAndBuild(appName, description, githubToken, isPrivate);
    }

}
