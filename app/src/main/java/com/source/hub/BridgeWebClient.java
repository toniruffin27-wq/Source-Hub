package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * On-demand Web Browsing (/web/fetch), Browser Automation "Hands" (/web/act),
 * File Download Proxy (/web/download), and GitHub Capability Research client
 * wired through Kate's zero-paste Cloudflare Workers Bridge.
 */
public final class BridgeWebClient {

    public static final class FetchResult {
        public final boolean ok;
        public final String url;
        public final String finalUrl;
        public final int status;
        public final String contentType;
        public final String title;
        public final String text;
        public final List<String> links;
        public final String error;

        public FetchResult(boolean ok, String url, String finalUrl, int status, String contentType,
                           String title, String text, List<String> links, String error) {
            this.ok = ok;
            this.url = url == null ? "" : url;
            this.finalUrl = finalUrl == null ? "" : finalUrl;
            this.status = status;
            this.contentType = contentType == null ? "" : contentType;
            this.title = title == null ? "" : title;
            this.text = text == null ? "" : text;
            this.links = links == null ? Collections.emptyList() : Collections.unmodifiableList(links);
            this.error = error == null ? "" : error;
        }
    }

    public static final class ActResult {
        public final boolean ok;
        public final String mode;
        public final String url;
        public final String finalUrl;
        public final String title;
        public final String text;
        public final int actionsExecutedCount;
        public final List<String> downloadUrls;
        public final String cloudActionsUrl;
        public final String error;

        public ActResult(boolean ok, String mode, String url, String finalUrl, String title, String text,
                         int actionsExecutedCount, List<String> downloadUrls, String cloudActionsUrl, String error) {
            this.ok = ok;
            this.mode = mode == null ? "" : mode;
            this.url = url == null ? "" : url;
            this.finalUrl = finalUrl == null ? "" : finalUrl;
            this.title = title == null ? "" : title;
            this.text = text == null ? "" : text;
            this.actionsExecutedCount = actionsExecutedCount;
            this.downloadUrls = downloadUrls == null ? Collections.emptyList() : Collections.unmodifiableList(downloadUrls);
            this.cloudActionsUrl = cloudActionsUrl == null ? "" : cloudActionsUrl;
            this.error = error == null ? "" : error;
        }
    }

    public static final class DownloadResult {
        public final boolean ok;
        public final File file;
        public final String filename;
        public final String contentType;
        public final long bytes;
        public final String sourceUrl;
        public final String error;

        public DownloadResult(boolean ok, File file, String filename, String contentType,
                              long bytes, String sourceUrl, String error) {
            this.ok = ok;
            this.file = file;
            this.filename = filename == null ? "" : filename;
            this.contentType = contentType == null ? "" : contentType;
            this.bytes = bytes;
            this.sourceUrl = sourceUrl == null ? "" : sourceUrl;
            this.error = error == null ? "" : error;
        }

        public String toAttachmentTag() {
            String path = file == null ? "" : file.getAbsolutePath();
            return "FILE|" + filename.replace("|", "_") + "|" + bytes + "|" + path + "|" + contentType.replace("|", "_");
        }
    }

    public static final class FileAttachmentMeta {
        public final String filename;
        public final long bytes;
        public final String localPath;
        public final String contentType;

        public FileAttachmentMeta(String filename, long bytes, String localPath, String contentType) {
            this.filename = filename;
            this.bytes = bytes;
            this.localPath = localPath;
            this.contentType = contentType;
        }

        public boolean isApk() {
            return filename.toLowerCase(Locale.US).endsWith(".apk")
                    || "application/vnd.android.package-archive".equalsIgnoreCase(contentType);
        }
    }

    public static FileAttachmentMeta parseFileAttachmentTag(String label) {
        if (label == null || !label.startsWith("FILE|")) return null;
        String[] parts = label.split("\\|", 5);
        if (parts.length < 4) return null;
        long bytes = 0L;
        try { bytes = Long.parseLong(parts[2]); } catch (Exception ignored) {}
        String mime = parts.length >= 5 ? parts[4] : "application/octet-stream";
        return new FileAttachmentMeta(parts[1], bytes, parts[3], mime);
    }

    public static String formatFileSize(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        if (bytes < 1024L * 1024L) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    public static boolean isValidPublicUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) return false;
        try {
            URI u = URI.create(rawUrl.trim());
            String scheme = u.getScheme();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) return false;
            String host = u.getHost();
            if (host == null || host.trim().isEmpty()) return false;
            String h = host.toLowerCase(Locale.US);
            if ("localhost".equals(h) || h.endsWith(".localhost") || h.endsWith(".local") || h.endsWith(".internal")) return false;
            if (h.startsWith("127.") || h.startsWith("10.") || h.startsWith("192.168.") || h.startsWith("169.254.") || "0.0.0.0".equals(h)) return false;
            if (h.equals("::1") || h.equals("[::1]")) return false;
            if (h.startsWith("172.")) {
                String[] parts = h.split("\\.");
                if (parts.length == 4) {
                    int second = Integer.parseInt(parts[1]);
                    if (second >= 16 && second <= 31) return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private final String bridgeBaseUrl;
    private final String clientSecret;

    public BridgeWebClient() {
        this(CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET);
    }

    public BridgeWebClient(String bridgeBaseUrl, String clientSecret) {
        String b = (bridgeBaseUrl == null || bridgeBaseUrl.trim().isEmpty())
                ? CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL : bridgeBaseUrl.trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        this.bridgeBaseUrl = b;
        this.clientSecret = (clientSecret == null || clientSecret.trim().isEmpty())
                ? CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET : clientSecret.trim();
    }

    public FetchResult fetchUrl(String targetUrl, int maxChars, boolean extractLinks) {
        if (!isValidPublicUrl(targetUrl)) {
            return new FetchResult(false, targetUrl, "", 400, "", "", "", Collections.emptyList(),
                    "Blocked or invalid URL (must be a public http/https URL).");
        }
        try {
            JSONObject body = new JSONObject();
            body.put("url", targetUrl.trim());
            body.put("maxChars", Math.max(500, Math.min(40000, maxChars)));
            body.put("extractLinks", extractLinks);
            JSONObject res = postJson("/web/fetch", body, 30000);
            boolean ok = res.optBoolean("ok", false);
            List<String> links = new ArrayList<>();
            JSONArray arr = res.optJSONArray("links");
            if (arr != null) {
                for (int i = 0; i < Math.min(25, arr.length()); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item != null) {
                        String href = item.optString("href", "");
                        if (!href.isEmpty()) links.add(href);
                    }
                }
            }
            return new FetchResult(ok, targetUrl, res.optString("finalUrl", targetUrl),
                    res.optInt("status", ok ? 200 : 500), res.optString("contentType", ""),
                    res.optString("title", ""), res.optString("text", ""), links, res.optString("error", ""));
        } catch (Exception e) {
            return new FetchResult(false, targetUrl, "", 0, "", "", "", Collections.emptyList(), e.getMessage());
        }
    }

    public ActResult runBrowserHands(String targetUrl, JSONArray actions, boolean dispatchCloud) {
        if (!isValidPublicUrl(targetUrl)) {
            return new ActResult(false, "", targetUrl, "", "", "", 0, Collections.emptyList(), "",
                    "Blocked or invalid URL for browser hands.");
        }
        try {
            JSONObject body = new JSONObject();
            body.put("url", targetUrl.trim());
            body.put("actions", actions != null ? actions : new JSONArray());
            body.put("dispatchCloud", dispatchCloud);
            JSONObject res = postJson("/web/act", body, 45000);
            boolean ok = res.optBoolean("ok", false);
            List<String> dlUrls = new ArrayList<>();
            JSONArray dls = res.optJSONArray("downloads");
            if (dls != null) {
                for (int i = 0; i < dls.length(); i++) {
                    JSONObject d = dls.optJSONObject(i);
                    if (d != null && !d.optString("url", "").isEmpty()) dlUrls.add(d.optString("url"));
                }
            }
            JSONArray exec = res.optJSONArray("actionsExecuted");
            int count = exec != null ? exec.length() : res.optInt("actionsCount", 0);
            return new ActResult(ok, res.optString("mode", "direct_interactive"), targetUrl,
                    res.optString("finalUrl", targetUrl), res.optString("title", ""),
                    res.optString("text", ""), count, dlUrls, res.optString("cloudActionsUrl", ""),
                    res.optString("error", ""));
        } catch (Exception e) {
            return new ActResult(false, "", targetUrl, "", "", "", 0, Collections.emptyList(), "", e.getMessage());
        }
    }

    public DownloadResult downloadFileTo(String targetUrl, String preferredFilename, File destDir) {
        if (!isValidPublicUrl(targetUrl)) {
            return new DownloadResult(false, null, "", "", 0L, targetUrl, "Blocked or invalid download URL.");
        }
        if (destDir == null) {
            return new DownloadResult(false, null, "", "", 0L, targetUrl, "Destination directory missing.");
        }
        try {
            destDir.mkdirs();
            JSONObject body = new JSONObject();
            body.put("url", targetUrl.trim());
            if (preferredFilename != null && !preferredFilename.trim().isEmpty()) {
                body.put("filename", preferredFilename.trim());
            }
            HttpURLConnection conn = (HttpURLConnection) new URL(bridgeBaseUrl + "/web/download").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(90000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("User-Agent", "SourceHub/2.1.2");
            conn.setRequestProperty(CloudServices.BRIDGE_CLIENT_HEADER, clientSecret);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String errBody = readStream(conn.getErrorStream());
                conn.disconnect();
                return new DownloadResult(false, null, "", "", 0L, targetUrl, "HTTP " + code + ": " + errBody);
            }
            String contentType = conn.getHeaderField("Content-Type");
            if (contentType == null) contentType = "application/octet-stream";
            String fname = conn.getHeaderField("X-SourceHub-Filename");
            if (fname == null || fname.trim().isEmpty()) {
                fname = (preferredFilename != null && !preferredFilename.trim().isEmpty())
                        ? preferredFilename.trim() : guessFilenameFromUrl(targetUrl);
            }
            fname = fname.replaceAll("[^A-Za-z0-9._-]", "_");
            if (fname.isEmpty()) fname = "download-" + System.currentTimeMillis() + ".bin";
            File outFile = new File(destDir, fname);
            long total = 0L;
            try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(outFile, false)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    total += n;
                }
            }
            conn.disconnect();
            return new DownloadResult(true, outFile, fname, contentType, total, targetUrl, "");
        } catch (Exception e) {
            return new DownloadResult(false, null, "", "", 0L, targetUrl, e.getMessage());
        }
    }

    public String researchGitHubRepos(String query, int limit) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return "Provide a capability or topic to research on GitHub.";
        int n = Math.max(1, Math.min(8, limit));
        try {
            String apiUrl = "https://api.github.com/search/repositories?q="
                    + URLEncoder.encode(q, "UTF-8") + "&sort=stars&order=desc&per_page=" + n;
            FetchResult res = fetchUrl(apiUrl, 24000, false);
            if (!res.ok || res.text.isEmpty()) {
                return "GitHub research failed: " + res.error;
            }
            JSONObject root = new JSONObject(res.text);
            JSONArray items = root.optJSONArray("items");
            if (items == null || items.length() == 0) {
                return "No public GitHub repositories matched '" + q + "'.";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("Top verified GitHub repositories for \"").append(q).append("\":\n");
            for (int i = 0; i < Math.min(n, items.length()); i++) {
                JSONObject r = items.optJSONObject(i);
                if (r == null) continue;
                String full = r.optString("full_name", "");
                String html = r.optString("html_url", "");
                String desc = r.optString("description", "No description provided.");
                int stars = r.optInt("stargazers_count", 0);
                String lang = r.optString("language", "Multi");
                sb.append(i + 1).append(". ").append(full)
                  .append(" (★ ").append(stars).append(", ").append(lang).append(")\n")
                  .append("   ").append(desc).append("\n")
                  .append("   ").append(html).append("\n");
            }
            return sb.toString().trim();
        } catch (Exception e) {
            return "GitHub research error: " + e.getMessage();
        }
    }

    private JSONObject postJson(String endpointPath, JSONObject body, int readTimeoutMs) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(bridgeBaseUrl + endpointPath).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(readTimeoutMs);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("User-Agent", "SourceHub/2.1.2");
        conn.setRequestProperty(CloudServices.BRIDGE_CLIENT_HEADER, clientSecret);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        String raw = readStream(stream);
        conn.disconnect();
        JSONObject obj = raw.trim().startsWith("{") ? new JSONObject(raw) : new JSONObject().put("raw", raw);
        if (!obj.has("status")) obj.put("status", code);
        return obj;
    }

    private static String readStream(InputStream in) {
        if (in == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append("\n");
        } catch (Exception ignored) {}
        return sb.toString().trim();
    }

    private static String guessFilenameFromUrl(String rawUrl) {
        try {
            String path = URI.create(rawUrl).getPath();
            if (path != null) {
                String[] segs = path.split("/");
                for (int i = segs.length - 1; i >= 0; i--) {
                    if (!segs[i].trim().isEmpty()) return segs[i].trim();
                }
            }
        } catch (Exception ignored) {}
        return "download.bin";
    }
}
