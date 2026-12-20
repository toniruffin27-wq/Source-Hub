package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.util.Locale;

/**
 * Eve posts a Release + direct APK install link only after GitHub Actions CI
 * is green and the live release asset is a real, fresh APK. Otherwise the task
 * stays unfinished and no install link is written into chat.
 */
public final class VerifiedReleaseGate {
    public static final long MIN_LIVE_APK_BYTES = 8_192L;
    public static final String INSTALL_LINK_LABEL = "Direct APK install: ";

    private VerifiedReleaseGate() {}

    public static final class CiRun {
        public final String status;
        public final String conclusion;
        public final boolean green;
        public final boolean finished;

        public CiRun(String status, String conclusion, boolean green, boolean finished) {
            this.status = status == null ? "" : status;
            this.conclusion = conclusion == null ? "" : conclusion;
            this.green = green;
            this.finished = finished;
        }

        public static CiRun parse(String raw) {
            if (raw == null || raw.trim().isEmpty() || "unknown".equalsIgnoreCase(raw.trim())) {
                return new CiRun("unknown", "", false, false);
            }
            String s = raw.trim();
            int c = s.indexOf(':');
            String status = c < 0 ? s : s.substring(0, c);
            String conclusion = c < 0 ? "" : s.substring(c + 1);
            boolean finished = "completed".equalsIgnoreCase(status);
            boolean green = finished && "success".equalsIgnoreCase(conclusion);
            return new CiRun(status, conclusion, green, finished);
        }
    }

    public static final class Asset {
        public final String name;
        public final String downloadUrl;
        public final long sizeBytes;
        public final String tag;
        public final String releasePageUrl;
        public final String state;
        public final String updatedAt;

        public Asset(String name, String downloadUrl, long sizeBytes, String tag,
                     String releasePageUrl, String state, String updatedAt) {
            this.name = name == null ? "" : name;
            this.downloadUrl = downloadUrl == null ? "" : downloadUrl;
            this.sizeBytes = sizeBytes;
            this.tag = tag == null ? "" : tag;
            this.releasePageUrl = releasePageUrl == null ? "" : releasePageUrl;
            this.state = state == null ? "" : state;
            this.updatedAt = updatedAt == null ? "" : updatedAt;
        }
    }

    public static final class Verdict {
        public final boolean verified;
        public final String chatMessage;
        public final String reason;

        public Verdict(boolean verified, String chatMessage, String reason) {
            this.verified = verified;
            this.chatMessage = chatMessage == null ? "" : chatMessage;
            this.reason = reason == null ? "" : reason;
        }
    }

    public interface ReleaseProbes {
        String workflowStatus(long runId);
        long latestRunId();
        Asset latestAsset();
        Instant startedAt();
        void sleepMillis(long ms) throws InterruptedException;
    }

    public static Asset parseReleaseAsset(String releaseJson) {
        if (releaseJson == null || releaseJson.trim().isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(releaseJson);
            String tag = o.optString("tag_name", "");
            String page = o.optString("html_url", "");
            JSONArray assets = o.optJSONArray("assets");
            if (assets == null) return null;
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                String name = a.optString("name", "");
                if (!name.toLowerCase(Locale.US).endsWith(".apk")) continue;
                if (page.isEmpty()) page = releasePageFromDownload(a.optString("browser_download_url", ""), tag);
                return new Asset(name, a.optString("browser_download_url", ""), a.optLong("size", 0L),
                        tag, page, a.optString("state", ""), a.optString("updated_at", ""));
            }
        } catch (Exception ignored) {}
        return null;
    }

    public static String releasePageFromDownload(String downloadUrl, String tag) {
        if (downloadUrl == null) return "";
        int marker = downloadUrl.indexOf("/releases/download/");
        if (marker < 0) return "";
        String repo = downloadUrl.substring(0, marker);
        String useTag = tag == null ? "" : tag;
        if (useTag.isEmpty()) {
            String rest = downloadUrl.substring(marker + "/releases/download/".length());
            int slash = rest.indexOf('/');
            if (slash > 0) useTag = rest.substring(0, slash);
        }
        if (useTag.isEmpty()) return repo + "/releases";
        return repo + "/releases/tag/" + useTag;
    }

    public static boolean assetLooksLive(Asset asset) {
        if (asset == null) return false;
        if (asset.name == null || !asset.name.toLowerCase(Locale.US).endsWith(".apk")) return false;
        if (asset.downloadUrl == null || !asset.downloadUrl.startsWith("https://github.com/")
                || !asset.downloadUrl.contains("/releases/download/")) return false;
        if (asset.sizeBytes < MIN_LIVE_APK_BYTES) return false;
        String state = asset.state == null ? "" : asset.state.toLowerCase(Locale.US);
        if ("starter".equals(state) || "failed".equals(state)) return false;
        return true;
    }

    public static boolean assetIsFresh(Asset asset, Instant notBefore, String previousUrl) {
        if (asset == null || asset.downloadUrl == null || asset.downloadUrl.isEmpty()) return false;
        if (previousUrl != null && !previousUrl.isEmpty() && !asset.downloadUrl.equals(previousUrl)) return true;
        if (notBefore == null || asset.updatedAt == null || asset.updatedAt.isEmpty()) return false;
        try {
            Instant updated = Instant.parse(asset.updatedAt);
            return !updated.isBefore(notBefore.minusSeconds(15));
        } catch (Exception e) {
            return false;
        }
    }

    public static Verdict evaluate(CiRun run, Asset asset, Instant notBefore, String previousUrl) {
        if (run == null || !run.green) {
            if (run != null && run.finished) {
                return new Verdict(false, "", "GitHub Actions CI finished without a green check ("
                        + run.status + ":" + run.conclusion + "). Not posting an install link.");
            }
            return new Verdict(false, "", "Waiting for GitHub Actions CI to pass green.");
        }
        if (!assetLooksLive(asset)) {
            return new Verdict(false, "", "CI is green, but the live APK asset is not verified yet. Not posting an install link.");
        }
        if (!assetIsFresh(asset, notBefore, previousUrl)) {
            return new Verdict(false, "", "CI is green, but the live APK asset is still the previous build. Not posting an install link.");
        }
        String page = asset.releasePageUrl == null || asset.releasePageUrl.isEmpty()
                ? releasePageFromDownload(asset.downloadUrl, asset.tag)
                : asset.releasePageUrl;
        String msg = "Verified. GitHub Actions CI is green and the live APK asset checked out.\n"
                + "Release: " + page + "\n"
                + INSTALL_LINK_LABEL + asset.downloadUrl;
        return new Verdict(true, msg, "verified");
    }

    /**
     * Blocks until a new workflow run (not the baseline run) is green and the
     * release APK asset is live and fresh, or until the polls are exhausted.
     */
    public static Verdict awaitVerified(ReleaseProbes probes, int maxPolls, long sleepMs) {
        if (probes == null) return new Verdict(false, "", "No release probe.");
        long baselineRun = probes.latestRunId();
        Asset baselineAsset = probes.latestAsset();
        String baselineUrl = baselineAsset == null ? "" : baselineAsset.downloadUrl;
        Instant started = probes.startedAt() == null ? Instant.EPOCH : probes.startedAt();
        CiRun last = new CiRun("queued", "", false, false);
        Asset lastAsset = baselineAsset;
        int polls = Math.max(1, maxPolls);
        for (int i = 0; i < polls; i++) {
            long id = probes.latestRunId();
            boolean newRun = id > 0 && id != baselineRun;
            if (newRun) last = CiRun.parse(probes.workflowStatus(id));
            lastAsset = probes.latestAsset();
            if (newRun && last.finished && !last.green) {
                return evaluate(last, lastAsset, started, baselineUrl);
            }
            if (newRun && last.green) {
                Verdict ready = evaluate(last, lastAsset, started, baselineUrl);
                if (ready.verified) return ready;
            }
            if (i < polls - 1) {
                try {
                    probes.sleepMillis(sleepMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return new Verdict(false, "", "Stopped waiting for CI before the APK was verified. Not posting an install link.");
                }
            }
        }
        if (last.green) return evaluate(last, lastAsset, started, baselineUrl);
        return new Verdict(false, "", "Timed out waiting for GitHub Actions CI to pass green and for a live APK asset. Not posting an install link.");
    }
}
