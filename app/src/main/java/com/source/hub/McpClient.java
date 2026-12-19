package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Real Native MCP (Model Context Protocol) JSON-RPC 2.0 Client.
 */
public final class McpClient {
    private final AtomicInteger seq = new AtomicInteger(1);

    public JSONObject buildRequest(String method, JSONObject params) {
        JSONObject req = new JSONObject();
        try {
            req.put("jsonrpc", "2.0");
            req.put("id", seq.getAndIncrement());
            req.put("method", method);
            req.put("params", params == null ? new JSONObject() : params);
        } catch (Exception ignored) {}
        return req;
    }

    public List<String> listTools(String serverUrl, String bearerToken) {
        List<String> tools = new ArrayList<>();
        String resp = send(serverUrl, buildRequest("tools/list", new JSONObject()), bearerToken);
        try {
            JSONArray arr = new JSONObject(resp).optJSONObject("result").optJSONArray("tools");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject t = arr.getJSONObject(i);
                    tools.add(t.optString("name") + " — " + t.optString("description"));
                }
            }
        } catch (Exception ignored) {}
        return tools;
    }

    public String callTool(String serverUrl, String toolName, JSONObject arguments, String bearerToken) {
        try {
            JSONObject params = new JSONObject()
                    .put("name", toolName)
                    .put("arguments", arguments == null ? new JSONObject() : arguments);
            return send(serverUrl, buildRequest("tools/call", params), bearerToken);
        } catch (Exception e) {
            return "MCP error: " + e.getMessage();
        }
    }

    public String send(String serverUrl, JSONObject rpc, String bearerToken) {
        if (serverUrl == null || !serverUrl.startsWith("http")) {
            return "{\"error\":\"Invalid MCP server URL\"}";
        }
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(serverUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(15000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "application/json, text/event-stream");
            if (bearerToken != null && !bearerToken.trim().isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + bearerToken.trim());
            }
            try (OutputStream os = conn.getOutputStream()) {
                os.write(rpc.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append("\n");
            }
            conn.disconnect();
            return sb.toString().trim();
        } catch (Exception e) {
            return "{\"error\":" + JSONObject.quote(String.valueOf(e.getMessage())) + "}";
        }
    }
}
