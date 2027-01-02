package com.source.hub;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Local IssueEvent outbox and the Source Hub Issue & Health queue.
 *
 * Other apps flush their IssueEvents to GitHub Issues. Source Hub polls those issues, validates
 * each event, deduplicates by fingerprint + dedupe_key, saves the queue, and posts one high
 * importance notification per new event. Source Hub's own events stay local to avoid a loop.
 */
public final class EcoIssueReporter {
    private EcoIssueReporter() {}

    private static final String PREFS = "hub_prefs";
    private static final String KEY_NOTIFIED_PREFIX = "issue_notified_";
    private static final String OUTBOX_FILE = "issue-outbox.json";
    private static final String QUEUE_FILE = "issue-queue.json";

    public static final long[] RETRY_BACKOFF_MS = {60_000L, 300_000L, 900_000L, 3_600_000L};

    public static long retryDelayMs(int retryCount) {
        int index = Math.max(0, Math.min(RETRY_BACKOFF_MS.length - 1, retryCount));
        return RETRY_BACKOFF_MS[index];
    }

    public static String storedToken(Context context) {
        if (context == null) return "";
        String own = HubStore.vaultGet(context, "github-token");
        if (own != null && !own.trim().isEmpty()) return own.trim();
        try {
            VaultStore.VaultEntry e = new VaultStore(HubStore.hubDir(context), null).find("secret", "GitHub");
            if (e != null && e.secretValue != null && !e.secretValue.trim().isEmpty()) return e.secretValue.trim();
        } catch (Throwable ignored) {}
        return EcosystemTokens.githubTokenFromPeers(context);
    }

    /**
     * Builds an IssueEvent, redacts sensitive text, queues it, and posts one local notification
     * per fingerprint. Source Hub events go straight into the local Issue & Health queue.
     */
    public static JSONObject report(Context context, String app, String appVersion, String severity,
                                    String category, String code, String message, JSONObject issueContext,
                                    String stack, long durationMs) {
        JSONObject event;
        try {
            event = EcosystemProtocol.createIssueEvent(app, appVersion, severity, category, code, message,
                    issueContext, stack, durationMs, EcosystemProtocol.APP_SOURCE_HUB.equals(app));
        } catch (Exception e) {
            return new JSONObject();
        }
        if (context == null) return event;
        if (EcosystemProtocol.APP_SOURCE_HUB.equals(app)) {
            ingestLocalEvent(context, event);
        } else {
            enqueueOutbox(context, event);
            notifyOnce(context, event);
        }
        return event;
    }

    private static void ingestLocalEvent(Context context, JSONObject event) {
        ingest(context, event);
    }

    /** v2.3.1: validates and ingests an IssueEvent received live over the ecosystem bus. Returns true when new. */
    public static boolean ingestIncoming(Context context, JSONObject event) {
        return ingest(context, event);
    }

    private static boolean ingest(Context context, JSONObject event) {
        if (context == null || event == null) return false;
        if (!EcosystemProtocol.validateIssueEvent(event).ok()) return false;
        try {
            JSONObject issue = new JSONObject()
                    .put("number", 0)
                    .put("html_url", "")
                    .put("labels", new JSONArray().put(new JSONObject().put("name", EcosystemProtocol.ISSUE_LABEL)))
                    .put("body", "```json\n" + event.toString() + "\n```");
            EcosystemProtocol.IssueQueue queue = loadQueue(context);
            if (queue.ingestGithubIssue(issue).accepted) {
                saveQueue(context, queue);
                notifyOnce(context, event);
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    private static void enqueueOutbox(Context context, JSONObject event) {
        JSONArray outbox = readArray(context, OUTBOX_FILE);
        String fp = event.optString("fingerprint", "");
        String key = event.optString("dedupe_key", "");
        for (int i = 0; i < outbox.length(); i++) {
            JSONObject wrapper = outbox.optJSONObject(i);
            JSONObject existing = wrapper == null ? null : wrapper.optJSONObject("event");
            if (existing != null && existing.optString("fingerprint", "").equals(fp)
                    && existing.optString("dedupe_key", "").equals(key)) {
                return;
            }
        }
        try {
            outbox.put(new JSONObject()
                    .put("event", event)
                    .put("retry_count", 0)
                    .put("next_retry_at", 0L));
            writeArray(context, OUTBOX_FILE, outbox);
        } catch (Exception ignored) {}
    }

    /** Flushes retry-due events to the Source Hub GitHub Issues queue. Returns sent count. */
    public static int flush(Context context, String token) {
        if (context == null || token == null || token.trim().isEmpty()) return 0;
        GitHubCodingClient github = new GitHubCodingClient(token.trim());
        if (!github.hasToken()) return 0;
        JSONArray outbox = readArray(context, OUTBOX_FILE);
        JSONArray keep = new JSONArray();
        int sent = 0;
        long now = System.currentTimeMillis();
        for (int i = 0; i < outbox.length(); i++) {
            JSONObject wrapper = outbox.optJSONObject(i);
            if (wrapper == null) continue;
            JSONObject event = wrapper.optJSONObject("event");
            if (event == null || EcosystemProtocol.APP_SOURCE_HUB.equals(event.optString("app", ""))) continue;
            long nextRetry = wrapper.optLong("next_retry_at", 0L);
            if (nextRetry > now) {
                keep.put(wrapper);
                continue;
            }
            boolean ok = false;
            try {
                JSONObject payload = EcosystemProtocol.toGitHubIssuePayload(event,
                        "Automatic IssueEvent from " + event.optString("app", "app") + ".");
                GitHubCodingClient.CreatedIssue created = github.createIssue(EcosystemProtocol.HUB_REPO,
                        payload.optString("title", ""), payload.optString("body", ""),
                        payload.optJSONArray("labels"));
                ok = created != null && created.number > 0;
            } catch (Exception ignored) {}
            if (ok) {
                sent++;
            } else {
                int retries = wrapper.optInt("retry_count", 0) + 1;
                try {
                    wrapper.put("retry_count", retries);
                    wrapper.put("next_retry_at", now + retryDelayMs(retries - 1));
                } catch (Exception ignored) {}
                keep.put(wrapper);
            }
        }
        writeArray(context, OUTBOX_FILE, keep);
        return sent;
    }

    /** Polls open issue-event issues and adds new valid events to the local queue. */
    public static int poll(Context context, String token) {
        if (context == null || token == null || token.trim().isEmpty()) return 0;
        GitHubCodingClient github = new GitHubCodingClient(token.trim());
        if (!github.hasToken()) return 0;
        JSONArray issues = github.listIssueEvents(EcosystemProtocol.HUB_REPO);
        if (issues == null) return 0;
        EcosystemProtocol.IssueQueue queue = loadQueue(context);
        int added = 0;
        for (int i = 0; i < issues.length(); i++) {
            JSONObject issue = issues.optJSONObject(i);
            if (issue == null) continue;
            EcosystemProtocol.IngestResult result = queue.ingestGithubIssue(issue);
            if (result.accepted) {
                added++;
                JSONObject event = result.entry.event;
                EcoNotify.notifyIssue(context, EcoNotify.ID_ISSUE + Math.abs(result.entry.fingerprint().hashCode() % 1000),
                        "New " + event.optString("severity", "issue") + " from " + event.optString("app", "app"),
                        event.optString("code", "") + ": " + event.optString("message", ""));
            }
        }
        if (added > 0) saveQueue(context, queue);
        return added;
    }

    public static EcosystemProtocol.IssueQueue loadQueue(Context context) {
        EcosystemProtocol.IssueQueue queue = new EcosystemProtocol.IssueQueue();
        JSONArray stored = readArray(context, QUEUE_FILE);
        if (stored != null) queue.load(stored);
        return queue;
    }

    public static void saveQueue(Context context, EcosystemProtocol.IssueQueue queue) {
        try {
            writeArray(context, QUEUE_FILE, queue.toJson());
        } catch (Exception ignored) {}
    }

    public static boolean triage(Context context, String eventId, String newState) {
        EcosystemProtocol.IssueQueue queue = loadQueue(context);
        if (!queue.setTriageState(eventId, newState)) return false;
        saveQueue(context, queue);
        return true;
    }

    public static int unreadCount(Context context) {
        return loadQueue(context).unreadCount();
    }

    public static int pendingOutboxCount(Context context) {
        return readArray(context, OUTBOX_FILE).length();
    }

    private static void notifyOnce(Context context, JSONObject event) {
        String fp = event.optString("fingerprint", "");
        if (fp.isEmpty()) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_NOTIFIED_PREFIX + fp, false)) return;
        prefs.edit().putBoolean(KEY_NOTIFIED_PREFIX + fp, true).apply();
        EcoNotify.notifyIssue(context, EcoNotify.ID_ISSUE + Math.abs(fp.hashCode() % 1000),
                event.optString("severity", "issue") + " from " + event.optString("app", "app"),
                event.optString("code", "") + ": " + event.optString("message", ""));
    }

    private static JSONArray readArray(Context context, String name) {
        String raw = context == null ? "" : HubStore.read(context, name);
        if (raw == null || raw.trim().isEmpty()) return new JSONArray();
        try {
            return new JSONArray(raw);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static void writeArray(Context context, String name, JSONArray array) {
        if (context == null || array == null) return;
        HubStore.write(context, name, array.toString());
    }

    /** Lists pending events for diagnostics without exposing payloads outside the device. */
    public static List<String> pendingSummary(Context context) {
        List<String> out = new ArrayList<>();
        JSONArray outbox = readArray(context, OUTBOX_FILE);
        for (int i = 0; i < outbox.length(); i++) {
            JSONObject wrapper = outbox.optJSONObject(i);
            JSONObject event = wrapper == null ? null : wrapper.optJSONObject("event");
            if (event != null) {
                out.add(event.optString("app", "app") + " " + event.optString("code", "error")
                        + " (retry " + wrapper.optInt("retry_count", 0) + ")");
            }
        }
        return out;
    }
}
