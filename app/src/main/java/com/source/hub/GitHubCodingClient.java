package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Real GitHub REST API client for coding workflows, PR tracking, CI log inspection,
 * workflow dispatch/rerun, cloud.yml inbox/outbox sync, release APK lookup, and GitHub Pages publishing.
 */
public final class GitHubCodingClient {
    private static final String API = "https://api.github.com";
    private final String token;
    private final String bridgeUrl;
    private final String bridgeClientSecret;

    public GitHubCodingClient(String token) {
        this(token, CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET);
    }

    public GitHubCodingClient(String token, String bridgeUrl, String bridgeClientSecret) {
        this.token = token == null ? "" : token.trim();
        this.bridgeUrl = bridgeUrl == null ? "" : bridgeUrl.trim().replaceAll("/+$", "");
        this.bridgeClientSecret = bridgeClientSecret == null ? "" : bridgeClientSecret.trim();
    }

    public boolean usesCloudBridge() {
        return token.isEmpty() && !bridgeUrl.isEmpty() && !bridgeClientSecret.isEmpty();
    }

    public boolean hasToken() {
        return !token.isEmpty() || usesCloudBridge();
    }

    public static JSONObject buildProxyPayload(String method, String urlOrPath, String jsonBody) throws Exception {
        String ghPath = urlOrPath == null ? "" : urlOrPath.trim();
        if (ghPath.startsWith(API)) {
            ghPath = ghPath.substring(API.length());
        }
        if (!ghPath.startsWith("/")) {
            ghPath = "/" + ghPath;
        }
        JSONObject payload = new JSONObject()
                .put("method", method == null ? "GET" : method.trim().toUpperCase())
                .put("path", ghPath);
        if (jsonBody != null && !jsonBody.trim().isEmpty()) {
            String trimmed = jsonBody.trim();
            if (trimmed.startsWith("{")) {
                payload.put("body", new JSONObject(trimmed));
            } else if (trimmed.startsWith("[")) {
                payload.put("body", new JSONArray(trimmed));
            } else {
                payload.put("body", trimmed);
            }
        }
        return payload;
    }


    public static JSONObject buildCreateRepoPayload(String name, String description, boolean isPrivate) throws Exception {
        String safeName = sanitizeRepoName(name);
        return new JSONObject()
                .put("name", safeName)
                .put("description", description == null || description.trim().isEmpty()
                        ? "Android app created by SourceHub" : description.trim())
                .put("private", isPrivate)
                .put("auto_init", true);
    }

    public static String sanitizeRepoName(String raw) {
        String s = (raw == null ? "source-app" : raw.trim())
                .replaceAll("[^A-Za-z0-9._-]+", "-")
                .replaceAll("-{2,}", "-")
                .replaceAll("^-+|-+$", "");
        return s.isEmpty() ? "source-app" : s;
    }

    /**
     * Creates a brand-new repository on Kate's GitHub account via POST /user/repos.
     * Returns the repo's full_name (e.g. "toniruffin27-wq/my-app") or "" on failure.
     */
    public String createRepository(String name, String description, boolean isPrivate) {
        if (!hasToken()) return "";
        try {
            JSONObject payload = buildCreateRepoPayload(name, description, isPrivate);
            String resp = request("POST", API + "/user/repos", payload.toString());
            if (resp == null || resp.trim().isEmpty()) return "";
            JSONObject obj = new JSONObject(resp);
            return obj.optString("full_name", "");
        } catch (Exception e) {
            return "";
        }
    }

    public String getAuthenticatedUser() {
        if (!hasToken()) return "";
        String body = request("GET", API + "/user", null);
        try {
            return new JSONObject(body).optString("login", "");
        } catch (Exception e) {
            return "";
        }
    }

    public List<String> listRepos() {
        List<String> out = new ArrayList<>();
        String body = request("GET", API + "/user/repos?per_page=30&sort=updated", null);
        try {
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length(); i++) {
                out.add(arr.getJSONObject(i).optString("full_name", ""));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public String getFileContent(String repo, String path) {
        String body = request("GET", API + "/repos/" + repo + "/contents/" + path, null);
        try {
            JSONObject o = new JSONObject(body);
            String b64 = o.optString("content", "").replaceAll("\\s+", "");
            if (b64.isEmpty()) return "";
            return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public boolean putFileContent(String repo, String path, String content, String commitMessage, String branch) {
        try {
            String existingSha = "";
            String existing = request("GET", API + "/repos/" + repo + "/contents/" + path
                    + (branch != null && !branch.isEmpty() ? "?ref=" + branch : ""), null);
            if (!existing.isEmpty()) {
                existingSha = new JSONObject(existing).optString("sha", "");
            }
            JSONObject payload = new JSONObject()
                    .put("message", commitMessage == null ? "SourceHub update" : commitMessage)
                    .put("content", Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8)));
            if (!existingSha.isEmpty()) payload.put("sha", existingSha);
            if (branch != null && !branch.isEmpty()) payload.put("branch", branch);
            String resp = request("PUT", API + "/repos/" + repo + "/contents/" + path, payload.toString());
            return resp.contains("\"commit\"");
        } catch (Exception e) {
            return false;
        }
    }

    public String createPullRequest(String repo, String title, String head, String base, String bodyText) {
        try {
            JSONObject payload = new JSONObject()
                    .put("title", title)
                    .put("head", head)
                    .put("base", base == null || base.isEmpty() ? "main" : base)
                    .put("body", bodyText == null ? "" : bodyText);
            String resp = request("POST", API + "/repos/" + repo + "/pulls", payload.toString());
            return new JSONObject(resp).optString("html_url", "");
        } catch (Exception e) {
            return "";
        }
    }

    public List<String> listPullRequests(String repo) {
        List<String> out = new ArrayList<>();
        String body = request("GET", API + "/repos/" + repo + "/pulls?state=all&per_page=10", null);
        try {
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject pr = arr.getJSONObject(i);
                String state = pr.optBoolean("merged", false) || !pr.isNull("merged_at") ? "MERGED" : pr.optString("state", "open").toUpperCase();
                out.add("#" + pr.optInt("number") + " [" + state + "] " + pr.optString("title"));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public boolean dispatchWorkflow(String repo, String workflowFile, String ref, JSONObject inputs) {
        try {
            JSONObject payload = new JSONObject().put("ref", ref == null || ref.isEmpty() ? "main" : ref);
            if (inputs != null) payload.put("inputs", inputs);
            int code = requestCode("POST", API + "/repos/" + repo + "/actions/workflows/" + workflowFile + "/dispatches", payload.toString());
            return code == 204 || (code >= 200 && code < 300);
        } catch (Exception e) {
            return false;
        }
    }

    public JSONObject getLatestWorkflowRun(String repo) {
        String body = request("GET", API + "/repos/" + repo + "/actions/runs?per_page=1", null);
        try {
            JSONArray arr = new JSONObject(body).optJSONArray("workflow_runs");
            if (arr != null && arr.length() > 0) return arr.getJSONObject(0);
        } catch (Exception ignored) {}
        return new JSONObject();
    }

    public String getFailedJobsSummary(String repo, long runId) {
        if (runId <= 0) return "";
        String body = request("GET", API + "/repos/" + repo + "/actions/runs/" + runId + "/jobs", null);
        StringBuilder sb = new StringBuilder();
        try {
            JSONArray jobs = new JSONObject(body).optJSONArray("jobs");
            if (jobs != null) {
                for (int i = 0; i < jobs.length(); i++) {
                    JSONObject j = jobs.getJSONObject(i);
                    if ("failure".equalsIgnoreCase(j.optString("conclusion"))) {
                        sb.append("Job failed: ").append(j.optString("name")).append("\n");
                        JSONArray steps = j.optJSONArray("steps");
                        if (steps != null) {
                            for (int s = 0; s < steps.length(); s++) {
                                JSONObject st = steps.getJSONObject(s);
                                if ("failure".equalsIgnoreCase(st.optString("conclusion"))) {
                                    sb.append("  Step failed: ").append(st.optString("name")).append("\n");
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }


    public static String cancelRunUrl(String repo, long runId) {
        return API + "/repos/" + repo + "/actions/runs/" + runId + "/cancel";
    }

    public boolean cancelWorkflowRun(String repo, long runId) {
        if (!hasToken() || runId <= 0) return false;
        int code = requestCode("POST", cancelRunUrl(repo, runId), "{}");
        return code >= 200 && code < 300;
    }

    public String getWorkflowRunStatus(String repo, long runId) {
        if (runId <= 0) return "unknown";
        String body = request("GET", API + "/repos/" + repo + "/actions/runs/" + runId, null);
        try {
            JSONObject o = new JSONObject(body);
            String st = o.optString("status", "unknown");
            String conc = o.optString("conclusion", "");
            return conc.isEmpty() ? st : (st + ":" + conc);
        } catch (Exception e) {
            return "unknown";
        }
    }

    public long getLatestWorkflowRunId(String repo, String workflowFile) {
        String body = request("GET", API + "/repos/" + repo + "/actions/workflows/" + workflowFile + "/runs?per_page=1", null);
        try {
            JSONArray runs = new JSONObject(body).optJSONArray("workflow_runs");
            if (runs != null && runs.length() > 0) {
                return runs.getJSONObject(0).optLong("id", -1L);
            }
        } catch (Exception ignored) {}
        return -1L;
    }

    public boolean rerunWorkflow(String repo, long runId) {
        if (runId <= 0) return false;
        int code = requestCode("POST", API + "/repos/" + repo + "/actions/runs/" + runId + "/rerun", "{}");
        return code >= 200 && code < 300;
    }

    public String getLatestReleaseApkUrl(String repo) {
        String body = request("GET", API + "/repos/" + repo + "/releases/latest", null);
        try {
            JSONArray assets = new JSONObject(body).optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name", "").endsWith(".apk")) {
                        return a.optString("browser_download_url", "");
                    }
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    public String publishGitHubPage(String repo, String slug, String htmlContent) {
        String safeSlug = (slug == null ? "page" : slug).toLowerCase().replaceAll("[^a-z0-9-]", "-");
        if (safeSlug.isEmpty()) safeSlug = "page";
        boolean ok = putFileContent(repo, "docs/" + safeSlug + "/index.html", htmlContent,
                "Publish SourceHub interactive page: " + safeSlug, "main");
        if (!ok) return "";
        String[] parts = repo.split("/");
        if (parts.length == 2) {
            return "https://" + parts[0] + ".github.io/" + parts[1] + "/" + safeSlug + "/";
        }
        return "";
    }

    private String request(String method, String urlStr, String jsonBody) {
        HttpURLConnection conn = null;
        try {
            conn = open(method, urlStr, jsonBody);
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            if (is == null) return "";
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private int requestCode(String method, String urlStr, String jsonBody) {
        HttpURLConnection conn = null;
        try {
            conn = open(method, urlStr, jsonBody);
            return conn.getResponseCode();
        } catch (Exception e) {
            return -1;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private HttpURLConnection open(String method, String urlStr, String jsonBody) throws Exception {
        if (usesCloudBridge()) {
            HttpURLConnection conn = (HttpURLConnection) new URL(bridgeUrl + "/github/proxy").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(20000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("User-Agent", "SourceHub/2.1.1");
            conn.setRequestProperty(CloudServices.BRIDGE_CLIENT_HEADER, bridgeClientSecret);
            String proxyBody = buildProxyPayload(method, urlStr, jsonBody).toString();
            try (OutputStream os = conn.getOutputStream()) {
                os.write(proxyBody.getBytes(StandardCharsets.UTF_8));
            }
            return conn;
        }
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "SourceHub/2.1.1");
        if (!token.isEmpty()) {
            conn.setRequestProperty("Authorization", "Bearer " + token);
        }
        if (jsonBody != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }
        }
        return conn;
    }
}
