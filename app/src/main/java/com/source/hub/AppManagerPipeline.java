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
 * Executes directly for SEVZ, SourceBots, Great Source AI, and SourceHub via Kate's zero-paste
 * Cloudflare Workers Bridge (no GitHub token pasting required) with one-tap Android APK installer handoff.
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

    public static final class ReleaseInfo {
        public final String repo;
        public final String tag;
        public final String apkUrl;
        public final String releasePageUrl;

        public ReleaseInfo(String repo, String tag, String apkUrl, String releasePageUrl) {
            this.repo = repo == null ? "" : repo;
            this.tag = tag == null ? "" : tag;
            this.apkUrl = apkUrl == null ? "" : apkUrl;
            this.releasePageUrl = releasePageUrl == null ? "" : releasePageUrl;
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

    public static ReleaseInfo getLatestReleaseInfo(AppTarget target, String githubToken) {
        String repo = target == null ? "toniruffin27-wq/Source-Hub" : target.repo;
        GitHubCodingClient gh = new GitHubCodingClient(githubToken == null ? "" : githubToken);
        String apkUrl = gh.getLatestReleaseApkUrl(repo);
        String tag = "";
        if (apkUrl != null && apkUrl.contains("/releases/download/")) {
            try {
                String after = apkUrl.substring(apkUrl.indexOf("/releases/download/") + "/releases/download/".length());
                int slash = after.indexOf('/');
                if (slash > 0) tag = after.substring(0, slash);
            } catch (Exception ignored) {}
        }
        String pageUrl = "https://github.com/" + repo + (tag.isEmpty() ? "/releases/latest" : ("/releases/tag/" + tag));
        return new ReleaseInfo(repo, tag, apkUrl == null ? "" : apkUrl, pageUrl);
    }

    public static String installLatestReleaseApk(Context ctx, AppTarget target, String githubToken) {
        if (target == null) target = TARGETS[3];
        ReleaseInfo info = getLatestReleaseInfo(target, githubToken);
        if (info.apkUrl.isEmpty()) {
            return "No release APK found yet for " + target.displayName + " (" + target.repo + ").";
        }
        return downloadAndLaunchApkInstaller(ctx, info.apkUrl, target.displayName.replace(" ", "") + "-latest.apk", githubToken);
    }

    public static String downloadAndLaunchApkInstaller(Context ctx, String apkUrl, String fileName, String githubToken) {
        if (ctx == null) return "Release APK ready: " + apkUrl;
        File out = new File(ctx.getCacheDir(), fileName == null || fileName.trim().isEmpty() ? "SourceApp-latest.apk" : fileName.replaceAll("[^A-Za-z0-9._-]", "_"));
        boolean ok = false;
        if (githubToken != null && !githubToken.trim().isEmpty()) {
            ok = downloadTo(apkUrl, githubToken, out);
        }
        if (!ok) {
            BridgeWebClient bridge = new BridgeWebClient();
            BridgeWebClient.DownloadResult dl = bridge.downloadFileTo(apkUrl, out.getName(), ctx.getCacheDir());
            if (dl.ok && dl.file != null && dl.file.length() > 1000) {
                out = dl.file;
                ok = true;
            }
        }
        if (!ok) {
            ok = downloadTo(apkUrl, "", out);
        }
        if (!ok) {
            return "Could not download APK directly (" + apkUrl + "). Tap to open in browser.";
        }
        return launchApkInstallerForFile(ctx, out);
    }

    public static String launchApkInstallerForFile(Context ctx, File apkFile) {
        if (ctx == null || apkFile == null || !apkFile.isFile()) return "APK file not found on device.";
        try {
            File cacheCopy = apkFile;
            if (!apkFile.getParentFile().equals(ctx.getCacheDir())) {
                cacheCopy = new File(ctx.getCacheDir(), apkFile.getName());
                try (java.io.FileInputStream in = new java.io.FileInputStream(apkFile);
                     FileOutputStream out = new FileOutputStream(cacheCopy, false)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
            }
            Uri uri = Uri.parse("content://com.source.hub.files/" + cacheCopy.getName());
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(uri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(install);
            return "Downloaded " + cacheCopy.getName() + " (" + BridgeWebClient.formatFileSize(cacheCopy.length()) + ") -> Android installer opened.";
        } catch (Exception e) {
            return "Installer handoff note: " + e.getMessage();
        }
    }

    public static String runPipeline(Context ctx, AppTarget target, String action, String githubToken, boolean triggerInstall) {
        StringBuilder log = new StringBuilder();
        log.append("Ecosystem Pipeline [").append(action).append("] -> ").append(target.displayName)
                .append(" (").append(target.repo).append(")\n");
        GitHubCodingClient gh = new GitHubCodingClient(githubToken == null ? "" : githubToken);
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
            log.append(downloadAndLaunchApkInstaller(ctx, apkUrl, target.displayName.replace(" ", "") + "-latest.apk", githubToken));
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

    public static AppScaffolder.ScaffoldResult createAndBuildNewApp(
            String appName, String description, String githubToken, boolean isPrivate) {
        return AppScaffolder.createAndBuild(appName, description, githubToken, isPrivate);
    }
}
