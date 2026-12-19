package com.source.hub;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class HubJobs {
    private static final Object LOCK = new Object();

    private HubJobs() {}

    public static JSONArray load(Context context) {
        synchronized (LOCK) {
            try {
                String raw = HubStore.read(context, "tasks.json");
                if (raw.length() == 0) return new JSONArray();
                JSONObject root = new JSONObject(raw);
                JSONArray tasks = root.optJSONArray("tasks");
                return tasks == null ? new JSONArray() : tasks;
            } catch (Exception e) {
                return new JSONArray();
            }
        }
    }

    private static void save(Context context, JSONArray tasks) throws Exception {
        JSONObject root = new JSONObject();
        root.put("tasks", tasks);
        String result = HubStore.write(context, "tasks.json", root.toString());
        if (!"saved".equals(result)) throw new IllegalStateException(result);
    }

    public static String enqueue(Context context, String kind, String title, String payload) {
        synchronized (LOCK) {
            try {
                if (kind == null || !kind.matches("note|http|github|model|search")) return "bad kind";
                if (payload == null || payload.trim().length() == 0) return "empty";
                JSONArray tasks = load(context);
                JSONArray kept = new JSONArray();
                int start = Math.max(0, tasks.length() - 39);
                for (int i = start; i < tasks.length(); i++) kept.put(tasks.getJSONObject(i));
                JSONObject task = new JSONObject();
                task.put("id", Long.toString(System.currentTimeMillis()));
                task.put("kind", kind);
                task.put("title", title == null ? payload : title);
                task.put("payload", payload);
                task.put("status", "queued");
                task.put("bytes", 0);
                task.put("ms", 0);
                task.put("started", 0);
                task.put("result", "");
                kept.put(task);
                save(context, kept);
                return "queued";
            } catch (Exception e) {
                return e.getMessage() == null ? "not queued" : e.getMessage();
            }
        }
    }

    public static int unfinished(Context context) {
        JSONArray tasks = load(context);
        int n = 0;
        for (int i = 0; i < tasks.length(); i++) {
            String status = tasks.optJSONObject(i) == null ? "" : tasks.optJSONObject(i).optString("status");
            if ("running".equals(status) || "paused".equals(status)) n++;
        }
        return n;
    }

    public static String resumeUnfinished(Context context) {
        synchronized (LOCK) {
            try {
                JSONArray tasks = load(context);
                int n = 0;
                for (int i = 0; i < tasks.length(); i++) {
                    JSONObject task = tasks.optJSONObject(i);
                    if (task == null) continue;
                    String status = task.optString("status");
                    if ("running".equals(status) || "paused".equals(status)) {
                        task.put("status", "queued");
                        n++;
                    }
                }
                save(context, tasks);
                return n + " requeued";
            } catch (Exception e) {
                return e.getMessage() == null ? "not resumed" : e.getMessage();
            }
        }
    }

    public static String runNext(Context context) {
        JSONObject claimed;
        synchronized (LOCK) {
            try {
                JSONArray tasks = load(context);
                claimed = null;
                for (int i = 0; i < tasks.length(); i++) {
                    JSONObject item = tasks.optJSONObject(i);
                    if (item != null && "queued".equals(item.optString("status"))) {
                        claimed = item;
                        break;
                    }
                }
                if (claimed == null) return "none";
                claimed.put("status", "running");
                claimed.put("started", System.currentTimeMillis());
                save(context, tasks);
            } catch (Exception e) {
                return e.getMessage() == null ? "not started" : e.getMessage();
            }
        }
        String id = claimed.optString("id");
        String kind = claimed.optString("kind");
        String payload = claimed.optString("payload");
        long started = System.currentTimeMillis();
        String status = "stuck";
        String result;
        int bytes = 0;
        try {
            if ("note".equals(kind)) {
                result = payload;
                bytes = payload.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                status = "done";
            } else if ("http".equals(kind)) {
                HubStore.Net net = HubStore.https("GET", payload, "", "", 100000);
                bytes = net.bytes;
                result = "HTTP " + net.code + " " + clip(net.ok ? net.text : net.error + " " + net.text);
                status = net.ok ? "done" : "stuck";
            } else if ("github".equals(kind)) {
                String token = HubStore.vaultGet(context, "github-token");
                HubStore.Net net = HubStore.github("GET", payload, token, "");
                bytes = net.bytes;
                result = "HTTP " + net.code + " " + clip(net.ok ? net.text : net.error + " " + net.text);
                status = net.ok ? "done" : "stuck";
            } else if ("search".equals(kind)) {
                String q = java.net.URLEncoder.encode(payload, "UTF-8");
                HubStore.Net net = HubStore.https("GET", "https://api.duckduckgo.com/?q=" + q + "&format=json&no_html=1&skip_disambig=1", "", "", 200000);
                bytes = net.bytes;
                result = "HTTP " + net.code + " " + clip(searchText(net));
                status = net.ok ? "done" : "stuck";
            } else if ("model".equals(kind)) {
                String model = HubStore.read(context, "model.txt");
                if (model.length() == 0) model = "tinyllama";
                org.json.JSONArray messages = new org.json.JSONArray();
                JSONObject system = new JSONObject();
                system.put("role", "system");
                system.put("content", "You are Eve on Source Hub. Answer only from the user text. Do not claim you sent mail, edited a repo, or installed an app.");
                JSONObject user = new JSONObject();
                user.put("role", "user");
                user.put("content", payload.length() > 8000 ? payload.substring(0, 8000) : payload);
                messages.put(system);
                messages.put(user);
                JSONObject body = new JSONObject();
                body.put("model", model.trim());
                body.put("stream", false);
                body.put("messages", messages);
                HubStore.Net net = HubStore.localModel(body.toString());
                bytes = net.bytes;
                result = modelText(net);
                status = net.ok && !result.startsWith("model error") ? "done" : "stuck";
            } else {
                result = "unknown kind";
            }
        } catch (Exception e) {
            result = e.getMessage() == null ? "failed" : e.getMessage();
        }
        synchronized (LOCK) {
            try {
                JSONArray tasks = load(context);
                for (int i = 0; i < tasks.length(); i++) {
                    JSONObject current = tasks.optJSONObject(i);
                    if (current != null && id.equals(current.optString("id"))) {
                        current.put("status", status);
                        current.put("result", clip(result));
                        current.put("bytes", bytes);
                        current.put("ms", System.currentTimeMillis() - started);
                        break;
                    }
                }
                save(context, tasks);
            } catch (Exception ignored) {
            }
        }
        return status;
    }


    private static String searchText(HubStore.Net net) {
        if (net == null || !net.ok) return net == null ? "empty" : net.error;
        try {
            JSONObject o = new JSONObject(net.text);
            String text = o.optString("AbstractText");
            if (text.length() == 0) {
                org.json.JSONArray rel = o.optJSONArray("RelatedTopics");
                if (rel != null && rel.length() > 0 && rel.optJSONObject(0) != null) text = rel.optJSONObject(0).optString("Text");
            }
            if (text.length() == 0) text = "DuckDuckGo returned no instant answer.";
            if (o.optString("AbstractURL").length() > 0) text = text + " " + o.optString("AbstractURL");
            return text;
        } catch (Exception e) {
            return "unreadable search result";
        }
    }

    public static String modelText(HubStore.Net net) {
        if (net == null) return "model error: empty";
        if (!net.ok) return "model error: " + net.error + " HTTP " + net.code + " " + clip(net.text);
        try {
            JSONObject outer = new JSONObject(net.text);
            JSONObject message = outer.optJSONObject("message");
            if (message != null && message.optString("content").length() > 0) return message.optString("content");
            org.json.JSONArray choices = outer.optJSONArray("choices");
            if (choices != null && choices.length() > 0) {
                JSONObject choice = choices.optJSONObject(0);
                if (choice != null) {
                    JSONObject msg = choice.optJSONObject("message");
                    if (msg != null && msg.optString("content").length() > 0) return msg.optString("content");
                }
            }
            return "model error: no content. HTTP " + net.code + " " + clip(net.text);
        } catch (Exception e) {
            return "model error: " + clip(net.text);
        }
    }

    public static String report(Context context) {
        synchronized (LOCK) {
            String day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
            StringBuilder sb = new StringBuilder();
            sb.append("Source Hub report ").append(day).append("\n");
            sb.append("This report lists only files and tasks stored on the tablet.\n\n");
            String memory = HubStore.read(context, "memory.txt");
            sb.append("Memory:\n");
            sb.append(memory.length() == 0 ? "(empty)\n" : memory).append("\n\n");
            sb.append("Tasks:\n");
            JSONArray tasks = load(context);
            if (tasks.length() == 0) sb.append("(none)\n");
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject task = tasks.optJSONObject(i);
                if (task == null) continue;
                sb.append(task.optString("status"))
                        .append(" ")
                        .append(task.optString("kind"))
                        .append(" ")
                        .append(task.optString("ms"))
                        .append("ms ")
                        .append(task.optString("bytes"))
                        .append(" bytes ")
                        .append(task.optString("title"))
                        .append("\n");
                if (task.optString("result").length() > 0) sb.append(task.optString("result")).append("\n");
            }
            String name = "report-" + day + ".txt";
            String saved = HubStore.write(context, name, sb.toString());
            if (!"saved".equals(saved)) return saved;
            return name + "\n" + sb;
        }
    }

    public static String clip(String text) {
        if (text == null) return "";
        String one = text.replace("\n", " ").replace("\r", " ");
        return one.length() > 700 ? one.substring(0, 700) : one;
    }
}
