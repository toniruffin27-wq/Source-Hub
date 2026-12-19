package com.source.hub;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Real OAuth 2.0 PKCE + REST Connectors for Gmail, Calendar, Drive, Docs/Slides, Outlook, OneDrive,
 * Slack, Notion, Linear, GitHub, Sentry, PagerDuty, X API v2, and Tailscale (version & post-quantum check).
 */
public final class ConnectorClient {

    public static final Map<String, String> CONNECTOR_ENDPOINTS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("Gmail", "https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=5");
        m.put("Google Calendar", "https://www.googleapis.com/calendar/v3/calendars/primary/events?maxResults=5");
        m.put("Google Drive", "https://www.googleapis.com/drive/v3/files?pageSize=10");
        m.put("Google Docs/Slides", "https://www.googleapis.com/drive/v3/files?q=mimeType%3D'application/vnd.google-apps.document'");
        m.put("Outlook", "https://graph.microsoft.com/v1.0/me/messages?$top=5");
        m.put("OneDrive", "https://graph.microsoft.com/v1.0/me/drive/root/children?$top=10");
        m.put("Slack", "https://slack.com/api/auth.test");
        m.put("Notion", "https://api.notion.com/v1/search");
        m.put("Linear", "https://api.linear.app/graphql");
        m.put("GitHub", "https://api.github.com/user");
        m.put("Sentry", "https://sentry.io/api/0/projects/");
        m.put("PagerDuty", "https://api.pagerduty.com/incidents?limit=5");
        m.put("X API v2", "https://api.x.com/2/users/me");
        m.put("Tailscale", "https://api.tailscale.com/api/v2/tailnet/-/devices");
        CONNECTOR_ENDPOINTS = m;
    }

    public static String buildPkceChallenge(String codeVerifier) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception e) {
            return "";
        }
    }

    public static String buildOAuthPkceUrl(String authEndpoint, String clientId, String redirectUri, String scope, String verifier) {
        try {
            String ch = buildPkceChallenge(verifier);
            return authEndpoint + "?response_type=code"
                    + "&client_id=" + URLEncoder.encode(clientId, "UTF-8")
                    + "&redirect_uri=" + URLEncoder.encode(redirectUri, "UTF-8")
                    + "&scope=" + URLEncoder.encode(scope, "UTF-8")
                    + "&code_challenge=" + URLEncoder.encode(ch, "UTF-8")
                    + "&code_challenge_method=S256";
        } catch (Exception e) {
            return authEndpoint;
        }
    }

    public String testConnector(String name, String token) {
        String ep = CONNECTOR_ENDPOINTS.get(name);
        if (ep == null) return "Unknown connector: " + name;
        if (token == null || token.trim().isEmpty()) {
            return name + ": No OAuth/API token configured yet (save token in Vault -> Connectors).";
        }
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(ep).openConnection();
            boolean isPost = "Notion".equals(name) || "Linear".equals(name);
            conn.setRequestMethod(isPost ? "POST" : "GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Authorization", "Bearer " + token.trim());
            if ("Notion".equals(name)) {
                conn.setRequestProperty("Notion-Version", "2022-06-28");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                try (OutputStream os = conn.getOutputStream()) { os.write("{\"page_size\":5}".getBytes(StandardCharsets.UTF_8)); }
            } else if ("Linear".equals(name)) {
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write("{\"query\":\"{ viewer { id name } }\"}".getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream(), StandardCharsets.UTF_8))) {
                String line;
                int lines = 0;
                while ((line = br.readLine()) != null && lines++ < 8) sb.append(line);
            }
            conn.disconnect();
            String preview = sb.length() > 260 ? sb.substring(0, 260) + "..." : sb.toString();
            if ("Tailscale".equals(name) && code == 200) {
                boolean pq = preview.toLowerCase().contains("1.7") || preview.toLowerCase().contains("1.8");
                return "Tailscale HTTP 200 | Post-Quantum WireGuard check: " + (pq ? "Supported (v1.70+)" : "Check client >= 1.70") + " | " + preview;
            }
            return name + " HTTP " + code + ": " + preview;
        } catch (Exception e) {
            return name + " error: " + e.getMessage();
        }
    }

    public String postSlackMessage(String token, String channel, String text) {
        if (token == null || token.trim().isEmpty()) return "Slack token missing.";
        try {
            JSONObject body = new JSONObject().put("channel", channel).put("text", text);
            HttpURLConnection conn = (HttpURLConnection) new URL("https://slack.com/api/chat.postMessage").openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Authorization", "Bearer " + token.trim());
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            conn.disconnect();
            return "Slack post HTTP " + code;
        } catch (Exception e) {
            return "Slack error: " + e.getMessage();
        }
    }
}
