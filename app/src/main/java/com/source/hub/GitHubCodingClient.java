package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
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

    public static final class RepoInfo {
        public final String fullName;
        public final String name;
        public final String defaultBranch;
        public final boolean isPrivate;
        public final String description;
        public final String htmlUrl;
        public final String updatedAt;

        public RepoInfo(String fullName, String name, String defaultBranch, boolean isPrivate,
                        String description, String htmlUrl, String updatedAt) {
            this.fullName = fullName == null ? "" : fullName;
            this.name = name == null ? "" : name;
            this.defaultBranch = (defaultBranch == null || defaultBranch.isEmpty()) ? "main" : defaultBranch;
            this.isPrivate = isPrivate;
            this.description = description == null ? "" : description;
            this.htmlUrl = htmlUrl == null ? "" : htmlUrl;
            this.updatedAt = updatedAt == null ? "" : updatedAt;
        }
    }

    /** Dynamically lists ALL repositories in the authenticated GitHub account (up to 100, sorted by recent activity). */
    public List<RepoInfo> listAllRepositories() {
        List<RepoInfo> out = new ArrayList<>();
        String body = request("GET", API + "/user/repos?per_page=100&sort=updated&affiliation=owner,collaborator", null);
        parseRepoArray(body, out);
        if (out.isEmpty()) {
            String fallback = request("GET", API + "/users/toniruffin27-wq/repos?per_page=100&sort=updated", null);
            parseRepoArray(fallback, out);
        }
        return out;
    }

    public static void parseRepoArray(String jsonArrayBody, List<RepoInfo> out) {
        if (jsonArrayBody == null || jsonArrayBody.trim().isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(jsonArrayBody);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.optJSONObject(i);
                if (r == null) continue;
                String fn = r.optString("full_name", "");
                if (fn.isEmpty()) continue;
                out.add(new RepoInfo(
                        fn,
                        r.optString("name", fn.contains("/") ? fn.substring(fn.indexOf('/') + 1) : fn),
                        r.optString("default_branch", "main"),
                        r.optBoolean("private", false),
                        r.optString("description", ""),
                        r.optString("html_url", "https://github.com/" + fn),
                        r.optString("updated_at", "")
                ));
            }
        } catch (Exception ignored) {}
    }

    public List<String> listRepos() {
        List<String> out = new ArrayList<>();
        for (RepoInfo ri : listAllRepositories()) {
            if (!ri.fullName.isEmpty()) out.add(ri.fullName);
        }
        return out;
    }

    /** Lists files/directories at a given path inside any repository. */
    public List<String> listFiles(String repo, String path, String branch) {
        List<String> out = new ArrayList<>();
        String cleanPath = path == null ? "" : path.trim();
        while (cleanPath.startsWith("/")) cleanPath = cleanPath.substring(1);
        String url = API + "/repos/" + repo + "/contents" + (cleanPath.isEmpty() ? "" : "/" + cleanPath)
                + (branch != null && !branch.isEmpty() ? "?ref=" + branch : "");
        String body = request("GET", url, null);
        try {
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) {
                    String p = o.optString("path", "");
                    String type = o.optString("type", "file");
                    if (!p.isEmpty()) out.add("dir".equals(type) ? p + "/" : p);
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    /** Auto-detects the primary GitHub Actions build workflow file for any repository. */
    public String detectWorkflowFile(String repo) {
        if (repo != null && repo.toLowerCase().endsWith("/source-hub")) return "blank.yml";
        List<String> wfs = listFiles(repo, ".github/workflows", "");
        for (String wf : wfs) {
            String low = wf.toLowerCase();
            if (low.endsWith("/build.yml") || low.equals("build.yml")) return "build.yml";
            if (low.endsWith("/blank.yml") || low.equals("blank.yml")) return "blank.yml";
        }
        for (String wf : wfs) {
            if (wf.endsWith(".yml") || wf.endsWith(".yaml")) {
                int slash = wf.lastIndexOf('/');
                return slash >= 0 ? wf.substring(slash + 1) : wf;
            }
        }
        return "build.yml";
    }

    /**
     * AI-powered file editor: fetches current file from GitHub, asks SourceHub Cloud Bridge AI
     * to apply the requested edit/fix/upgrade, commits to a work branch, and opens a PR.
     * Passing an empty branch or main derives an overhaul/<short-id> work branch.
     */
    public String aiEditAndCommitFile(String repo, String filePath, String instruction, String branch) {
        if (repo == null || repo.trim().isEmpty()) return "Missing repository name.";
        if (filePath == null || filePath.trim().isEmpty()) return "Missing file path.";
        if (instruction == null || instruction.trim().isEmpty()) return "Missing edit/fix instruction.";
        String baseBranch = "main";
        String targetBranch = branch == null ? "" : branch.trim();
        if (targetBranch.isEmpty() || targetBranch.equalsIgnoreCase("main")) {
            targetBranch = "overhaul/" + java.util.UUID.randomUUID().toString().substring(0, 8);
        }
        if (!isWorkBranch(baseBranch, targetBranch)) {
            return "Refused: direct commits to main are not allowed by default. Use a work branch.";
        }
        String existing = getFileContent(repo.trim(), filePath.trim());
        try {
            String prompt = "You are SourceHub's autonomous code editor. Return ONLY the complete updated file content with NO markdown code fences or extra commentary.\n"
                    + "Repository: " + repo + "\n"
                    + "File: " + filePath + "\n"
                    + "Instruction: " + instruction + "\n\n"
                    + (existing.isEmpty() ? "(New file — create complete clean content)" : ("Current file content:\n" + existing));
            JSONObject payload = new JSONObject()
                    .put("model", LiveReasoningEngine.DEFAULT_FRONTIER_MODEL)
                    .put("max_tokens", 4096)
                    .put("messages", new JSONArray()
                            .put(new JSONObject().put("role", "system").put("content", "Output ONLY raw valid file contents. Never wrap in markdown fences."))
                            .put(new JSONObject().put("role", "user").put("content", prompt)));
            HttpURLConnection conn = (HttpURLConnection) new URL(CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL + "/ai/chat").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(60000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("X-SourceHub-Client", CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            if (is != null) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
            }
            conn.disconnect();
            String resp = baos.toString("UTF-8");
            if (code < 200 || code >= 300) return "AI edit failed (HTTP " + code + ").";
            JSONObject jo = new JSONObject(resp);
            String updated = jo.optString("reply", "");
            if (updated.isEmpty()) {
                JSONArray choices = jo.optJSONArray("choices");
                if (choices != null && choices.length() > 0) {
                    updated = choices.getJSONObject(0).optJSONObject("message").optString("content", "");
                }
            }
            updated = stripCodeFences(updated);
            if (updated.isEmpty()) return "AI returned empty file content; aborted commit.";
            String commitMsg = "SourceHub AI edit: " + (instruction.length() > 60 ? instruction.substring(0, 60) : instruction);
            boolean ok = putFileContentOnWorkBranch(repo.trim(), filePath.trim(), updated, commitMsg,
                    baseBranch, targetBranch);
            if (!ok) return "Failed to commit " + filePath + " to " + repo + " on work branch " + targetBranch + ".";
            String pr = createPullRequest(repo.trim(), "SourceHub edit: " + filePath, targetBranch, baseBranch,
                    "Automated edit by Source Hub. Review the diff, wait for CI on the work branch, then merge.");
            return "Committed updated " + filePath + " to " + repo + " on work branch " + targetBranch + "."
                    + (pr.isEmpty() ? " Could not open a pull request (check PAT pull-request scope)."
                    : " Pull request: " + pr);
        } catch (Exception e) {
            return "AI edit error: " + e.getMessage();
        }
    }

    public static String stripCodeFences(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.startsWith("```")) {
            int nl = t.indexOf('\n');
            if (nl > 0) t = t.substring(nl + 1);
            if (t.endsWith("```")) t = t.substring(0, t.length() - 3);
        }
        return t.trim();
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

    public static final class CreatedIssue {
        public final int number;
        public final String url;

        public CreatedIssue(int number, String url) {
            this.number = number;
            this.url = url == null ? "" : url;
        }
    }

    /** Creates an issue in the given repository. Returns null when GitHub rejects the request. */
    public CreatedIssue createIssue(String repo, String title, String body, JSONArray labels) {
        if (!hasToken() || repo == null || repo.trim().isEmpty()) return null;
        try {
            JSONObject payload = new JSONObject()
                    .put("title", title == null ? "[IssueEvent]" : title)
                    .put("body", body == null ? "" : body);
            if (labels != null) payload.put("labels", labels);
            ApiResponse response = requestWithCode("POST", API + "/repos/" + repo.trim() + "/issues", payload.toString());
            if (response.code < 200 || response.code >= 300) return null;
            JSONObject issue = new JSONObject(response.body);
            int number = issue.optInt("number", 0);
            if (number <= 0) return null;
            return new CreatedIssue(number, issue.optString("html_url", ""));
        } catch (Exception e) {
            return null;
        }
    }

    /** Lists open issues carrying the issue-event label, newest first. */
    public JSONArray listIssueEvents(String repo) {
        if (!hasToken() || repo == null || repo.trim().isEmpty()) return null;
        String body = request("GET", API + "/repos/" + repo.trim()
                + "/issues?state=open&labels=issue-event&per_page=50", null);
        try {
            return new JSONArray(body);
        } catch (Exception e) {
            return null;
        }
    }

    public boolean commentOnIssue(String repo, int issueNumber, String body) {
        if (!hasToken() || issueNumber <= 0) return false;
        try {
            ApiResponse response = requestWithCode("POST", API + "/repos/" + repo
                    + "/issues/" + issueNumber + "/comments",
                    new JSONObject().put("body", body == null ? "" : body).toString());
            return response.code >= 200 && response.code < 300;
        } catch (Exception e) {
            return false;
        }
    }

    /** A work branch must exist, differ from the base branch, and never be main. */
    public static boolean isWorkBranch(String baseBranch, String workBranch) {
        if (workBranch == null || workBranch.trim().isEmpty()) return false;
        String work = workBranch.trim();
        String base = baseBranch == null ? "main" : baseBranch.trim();
        if (work.equalsIgnoreCase(base)) return false;
        return !work.equalsIgnoreCase("main");
    }

    public boolean ensureBranch(String repo, String baseBranch, String workBranch) {
        if (!hasToken() || !isWorkBranch(baseBranch, workBranch)) return false;
        String base = baseBranch == null || baseBranch.trim().isEmpty() ? "main" : baseBranch.trim();
        String work = workBranch.trim();
        try {
            ApiResponse baseRef = requestWithCode("GET", API + "/repos/" + repo + "/git/ref/heads/" + base, null);
            if (baseRef.code == 200) {
                String sha = new JSONObject(baseRef.body).optJSONObject("object") == null ? ""
                        : new JSONObject(baseRef.body).optJSONObject("object").optString("sha", "");
                if (sha.isEmpty()) return false;
                ApiResponse created = requestWithCode("POST", API + "/repos/" + repo + "/git/refs",
                        new JSONObject().put("ref", "refs/heads/" + work).put("sha", sha).toString());
                return created.code == 201 || created.code == 422 || (created.code >= 200 && created.code < 300);
            }
            if (baseRef.code == 404) return false;
            ApiResponse existing = requestWithCode("GET", API + "/repos/" + repo + "/git/ref/heads/" + work, null);
            return existing.code == 200;
        } catch (Exception e) {
            return false;
        }
    }

    /** Commits one file to an explicit work branch. Never commits directly to main. */
    public boolean putFileContentOnWorkBranch(String repo, String path, String content, String commitMessage,
                                              String baseBranch, String workBranch) {
        if (!hasToken() || !isWorkBranch(baseBranch, workBranch)) return false;
        if (!ensureBranch(repo, baseBranch, workBranch)) return false;
        return putFileContent(repo, path, content, commitMessage, workBranch.trim());
    }

    public boolean dispatchWorkflowOnBranch(String repo, String workflowFile, String branch, JSONObject inputs) {
        if (!hasToken() || branch == null || branch.trim().isEmpty() || branch.trim().equalsIgnoreCase("main")) {
            return false;
        }
        return dispatchWorkflow(repo, workflowFile, branch.trim(), inputs);
    }

    public JSONArray getWorkflowRunsForBranch(String repo, String branch, String event) {
        if (!hasToken() || branch == null || branch.trim().isEmpty()) return null;
        try {
            String q = URLEncoder.encode(branch.trim(), "UTF-8");
            String ev = URLEncoder.encode(event == null || event.isEmpty() ? "workflow_dispatch" : event, "UTF-8");
            String body = request("GET", API + "/repos/" + repo + "/actions/runs?branch=" + q
                    + "&event=" + ev + "&per_page=10", null);
            return new JSONObject(body).optJSONArray("workflow_runs");
        } catch (Exception e) {
            return null;
        }
    }

    public JSONObject getWorkflowRun(String repo, long runId) {
        if (!hasToken() || runId <= 0L) return new JSONObject();
        try {
            return new JSONObject(request("GET", API + "/repos/" + repo + "/actions/runs/" + runId, null));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public JSONObject getWorkflowRunJobs(String repo, long runId) {
        if (!hasToken() || runId <= 0L) return new JSONObject();
        try {
            return new JSONObject(request("GET", API + "/repos/" + repo + "/actions/runs/" + runId + "/jobs", null));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public String getLatestReleaseApkUrl(String repo) {
        VerifiedReleaseGate.Asset asset = fetchLatestReleaseApk(repo);
        return asset == null ? "" : asset.downloadUrl;
    }

    public VerifiedReleaseGate.Asset fetchLatestReleaseApk(String repo) {
        String body = request("GET", API + "/repos/" + repo + "/releases/latest", null);
        return VerifiedReleaseGate.parseReleaseAsset(body);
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

    private static final class ApiResponse {
        final int code;
        final String body;

        ApiResponse(int code, String body) {
            this.code = code;
            this.body = body == null ? "" : body;
        }
    }

    private ApiResponse requestWithCode(String method, String urlStr, String jsonBody) {
        HttpURLConnection conn = null;
        try {
            conn = open(method, urlStr, jsonBody);
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            if (is == null) return new ApiResponse(code, "");
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append("\n");
            }
            return new ApiResponse(code, sb.toString());
        } catch (Exception e) {
            return new ApiResponse(-1, "");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private String request(String method, String urlStr, String jsonBody) {
        return requestWithCode(method, urlStr, jsonBody).body;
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
            conn.setRequestProperty("User-Agent", "SourceHub/2.3.0");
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
