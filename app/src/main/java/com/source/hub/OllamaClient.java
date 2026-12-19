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

/**
 * Local Termux Ollama/Llama client (http://127.0.0.1:11434) with model auto-discovery (/api/tags),
 * streaming /api/chat (emits sentence chunks for low-latency Eve voice calls), and optional HTTPS fallback.
 */
public final class OllamaClient {
    public static final String DEFAULT_BASE_URL = "http://127.0.0.1:11434";

    public interface StreamCallback {
        void onToken(String token);
        void onSentence(String sentence);
    }

    private String baseUrl;
    private String fallbackHttpsUrl;
    private String fallbackApiKey;

    public OllamaClient(String baseUrl, String fallbackHttpsUrl, String fallbackApiKey) {
        this.baseUrl = (baseUrl == null || baseUrl.trim().isEmpty()) ? DEFAULT_BASE_URL : baseUrl.trim().replaceAll("/+$", "");
        this.fallbackHttpsUrl = fallbackHttpsUrl == null ? "" : fallbackHttpsUrl.trim();
        this.fallbackApiKey = fallbackApiKey == null ? "" : fallbackApiKey.trim();
    }

    public List<String> discoverModels() {
        List<String> models = new ArrayList<>();
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(baseUrl + "/api/tags").openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(2500);
            conn.setReadTimeout(3500);
            if (conn.getResponseCode() == 200) {
                String body = readAll(conn);
                JSONArray arr = new JSONObject(body).optJSONArray("models");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        String name = arr.getJSONObject(i).optString("name", "");
                        if (!name.isEmpty()) models.add(name);
                    }
                }
            }
            conn.disconnect();
        } catch (Exception ignored) {}
        return models;
    }

    public String pickBestModel(List<String> available, String preferred) {
        if (preferred != null && !preferred.trim().isEmpty()) {
            if (available == null || available.isEmpty() || available.contains(preferred.trim())) {
                return preferred.trim();
            }
        }
        if (available != null && !available.isEmpty()) {
            for (String m : available) {
                if (m.toLowerCase().contains("llama3")) return m;
            }
            return available.get(0);
        }
        return "llama3.2";
    }

    public String chatStreaming(String model, String systemPrompt, List<JSONObject> history, String userText, StreamCallback cb) {
        try {
            JSONArray msgs = new JSONArray();
            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                msgs.put(new JSONObject().put("role", "system").put("content", systemPrompt));
            }
            if (history != null) {
                int start = Math.max(0, history.size() - 12);
                for (int i = start; i < history.size(); i++) msgs.put(history.get(i));
            }
            msgs.put(new JSONObject().put("role", "user").put("content", userText));

            JSONObject payload = new JSONObject()
                    .put("model", model == null || model.isEmpty() ? "llama3.2" : model)
                    .put("stream", true)
                    .put("messages", msgs);

            HttpURLConnection conn = (HttpURLConnection) new URL(baseUrl + "/api/chat").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(45000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }

            if (conn.getResponseCode() == 200) {
                StringBuilder full = new StringBuilder();
                StringBuilder sentenceBuf = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (line.trim().isEmpty()) continue;
                        JSONObject chunk = new JSONObject(line);
                        JSONObject msg = chunk.optJSONObject("message");
                        if (msg != null) {
                            String tok = msg.optString("content", "");
                            if (!tok.isEmpty()) {
                                full.append(tok);
                                sentenceBuf.append(tok);
                                if (cb != null) cb.onToken(tok);
                                String s = sentenceBuf.toString();
                                if (s.matches("(?s).*[.!?\\n]\\s*$") && s.trim().length() >= 18) {
                                    if (cb != null) cb.onSentence(s.trim());
                                    sentenceBuf.setLength(0);
                                }
                            }
                        }
                        if (chunk.optBoolean("done", false)) break;
                    }
                }
                if (sentenceBuf.toString().trim().length() > 0 && cb != null) {
                    cb.onSentence(sentenceBuf.toString().trim());
                }
                conn.disconnect();
                return full.toString().trim();
            }
            conn.disconnect();
        } catch (Exception ignored) {}

        // Optional HTTPS OpenAI-compatible fallback
        if (!fallbackHttpsUrl.isEmpty() && fallbackHttpsUrl.startsWith("https://")) {
            return callHttpsFallback(model, systemPrompt, userText, cb);
        }
        return "";
    }

    private String callHttpsFallback(String model, String systemPrompt, String userText, StreamCallback cb) {
        try {
            JSONArray msgs = new JSONArray();
            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                msgs.put(new JSONObject().put("role", "system").put("content", systemPrompt));
            }
            msgs.put(new JSONObject().put("role", "user").put("content", userText));
            JSONObject body = new JSONObject().put("model", model).put("messages", msgs);

            HttpURLConnection conn = (HttpURLConnection) new URL(fallbackHttpsUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(30000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            if (!fallbackApiKey.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + fallbackApiKey);
            }
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
                JSONObject resp = new JSONObject(readAll(conn));
                JSONArray choices = resp.optJSONArray("choices");
                if (choices != null && choices.length() > 0) {
                    String txt = choices.getJSONObject(0).getJSONObject("message").optString("content", "").trim();
                    if (cb != null && !txt.isEmpty()) cb.onSentence(txt);
                    conn.disconnect();
                    return txt;
                }
            }
            conn.disconnect();
        } catch (Exception ignored) {}
        return "";
    }

    public String summarizeSession(String model, List<String> turns) {
        if (turns == null || turns.isEmpty()) return "No session turns to summarize.";
        StringBuilder joined = new StringBuilder();
        for (String t : turns) joined.append("- ").append(t).append("\n");
        String llm = chatStreaming(model,
                "Summarize this 30-minute voice session concisely: key decisions, open actions, and memory facts.",
                null, joined.toString(), null);
        if (!llm.isEmpty()) return llm;
        int n = turns.size();
        return "30-min Session Summary (" + n + " turns): latest focus -> " + turns.get(n - 1);
    }

    private static String readAll(HttpURLConnection conn) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append("\n");
        }
        return sb.toString();
    }
}
