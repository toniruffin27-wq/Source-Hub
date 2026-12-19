package com.source.hub;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Web Page Change Watcher: fetches URL, hashes normalized text, and detects diffs.
 */
public final class WebWatcher {
    private final File baseDir;

    public WebWatcher(File baseDir) {
        baseDir.mkdirs();
        this.baseDir = baseDir;
    }

    public static final class WatchResult {
        public final String url;
        public final boolean changed;
        public final String hash;
        public final String summary;

        public WatchResult(String url, boolean changed, String hash, String summary) {
            this.url = url;
            this.changed = changed;
            this.hash = hash;
            this.summary = summary;
        }
    }

    public WatchResult checkContent(String url, String currentText) {
        String norm = (currentText == null ? "" : currentText).replaceAll("\\s+", " ").trim();
        String newHash = sha256(norm);
        File f = new File(baseDir, "watch-" + sha256(url).substring(0, 12) + ".txt");
        String prevHash = "";
        if (f.isFile()) {
            try (FileInputStream in = new FileInputStream(f)) {
                byte[] b = new byte[(int) Math.min(f.length(), 128)];
                int n = in.read(b);
                if (n > 0) prevHash = new String(b, 0, n, StandardCharsets.UTF_8).trim();
            } catch (Exception ignored) {}
        }
        boolean changed = !prevHash.isEmpty() && !prevHash.equals(newHash);
        try (FileOutputStream out = new FileOutputStream(f, false)) {
            out.write(newHash.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
        String summary = prevHash.isEmpty() ? "Baseline captured" : (changed ? "CHANGE DETECTED on " + url : "No change");
        return new WatchResult(url, changed, newHash, summary);
    }

    public WatchResult fetchAndCheck(String urlStr) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(10000);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null && sb.length() < 80000) sb.append(line).append(' ');
            }
            conn.disconnect();
            return checkContent(urlStr, sb.toString());
        } catch (Exception e) {
            return new WatchResult(urlStr, false, "", "Fetch failed: " + e.getMessage());
        }
    }

    private static String sha256(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest((s == null ? "" : s).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
