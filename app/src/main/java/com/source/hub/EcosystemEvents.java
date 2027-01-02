package com.source.hub;

import org.json.JSONObject;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Wire format for com.sourceai.action.ECOSYSTEM_EVENT and ECOSYSTEM_HANDOFF.
 */
public final class EcosystemEvents {
    private EcosystemEvents() {}

    public static final String ACTION_EVENT = "com.sourceai.action.ECOSYSTEM_EVENT";
    public static final String ACTION_HANDOFF = "com.sourceai.action.ECOSYSTEM_HANDOFF";
    public static final String EXTRA_EVENT = "com.sourceai.extra.EVENT";
    public static final String EXTRA_HANDOFF = "com.sourceai.extra.HANDOFF";
    /** v2.3.0: validated protocol packets handed to Source Hub by Source Bots. */
    public static final String EXTRA_IDEA_BRIEF = "idea_brief";
    public static final String EXTRA_BUILD_PACKET = "build_packet";
    public static final int VERSION = 1;
    public static final int MAX_BYTES = 16 * 1024;
    public static final long MAX_AGE_MS = 10 * 60_000L;
    public static final long MAX_SKEW_MS = 2 * 60_000L;

    public enum Type { MEMORY_FACT, TURN_UPDATED, ATTACHMENT_PARSED, ITEM_DELETED, STATUS, HANDOFF, THREAD_SYNC, ISSUE_EVENT }

    public static final List<String> PEERS = Collections.unmodifiableList(Arrays.asList(
            EcosystemPins.SEVZ, EcosystemPins.SOURCEBOTS, EcosystemPins.GSAI
    ));

    public static final class Event {
        public final String id, from;
        public final Type type;
        public final long ts;
        public final JSONObject data;

        public Event(String id, String from, Type type, long ts, JSONObject data) {
            this.id = id;
            this.from = from;
            this.type = type;
            this.ts = ts;
            this.data = data == null ? new JSONObject() : data;
        }

        public String encode() {
            try {
                return new JSONObject()
                        .put("v", VERSION)
                        .put("id", id)
                        .put("from", from)
                        .put("type", type.name())
                        .put("ts", ts)
                        .put("data", data)
                        .toString();
            } catch (Exception e) {
                return "{}";
            }
        }
    }

    public static Event make(String from, Type type, long now, Object... kv) {
        JSONObject d = new JSONObject();
        try {
            for (int i = 0; i + 1 < kv.length; i += 2) {
                d.put(String.valueOf(kv[i]), kv[i + 1] == null ? "" : kv[i + 1]);
            }
        } catch (Exception ignored) {}
        String id = from + ":" + now + ":" + Long.toHexString(Double.doubleToLongBits(Math.random()));
        return new Event(id, from, type, now, d);
    }

    public static Event decode(String json, String verifiedSender, long now) {
        if (json == null || json.length() > MAX_BYTES) return null;
        try {
            JSONObject o = new JSONObject(json);
            if (o.optInt("v", 0) != VERSION) return null;
            String from = o.optString("from", "");
            if (verifiedSender != null && !verifiedSender.equals(from)) return null;
            long ts = o.optLong("ts", 0);
            if (ts <= 0 || now - ts > MAX_AGE_MS || ts - now > MAX_SKEW_MS) return null;
            Type type = Type.valueOf(mapLegacyType(o.optString("type", "STATUS")));
            return new Event(o.optString("id", ""), from, type, ts, o.optJSONObject("data"));
        } catch (Exception e) {
            return null;
        }
    }

    /** v2.3.1: also accepts the SourceBots envelope (source/payload) and its type names. */
    public static Event decodeFlexible(String json, String verifiedSender, long now) {
        if (json == null || json.length() > MAX_BYTES) return null;
        try {
            JSONObject o = new JSONObject(json);
            if (o.has("source") && o.has("payload")) {
                String from = o.optString("source", "");
                if (verifiedSender != null && !verifiedSender.equals(from)) return null;
                long ts = o.optLong("ts", 0);
                if (ts <= 0 || now - ts > MAX_AGE_MS || ts - now > MAX_SKEW_MS) return null;
                Type type = Type.valueOf(mapLegacyType(o.optString("type", "STATUS")));
                String id = o.optString("id", "");
                if (id.isEmpty()) id = from + ":" + ts;
                return new Event(id, from, type, ts, o.optJSONObject("payload"));
            }
        } catch (Exception ignored) {}
        return decode(json, verifiedSender, now);
    }

    public static String mapLegacyType(String t) {
        if (t == null) return "STATUS";
        switch (t) {
            case "MEMORY_WRITTEN": return "MEMORY_FACT";
            case "TURN_COMPLETED": return "TURN_UPDATED";
            case "BOT_DELETED": return "ITEM_DELETED";
            case "CONTEXT_HANDOFF": return "HANDOFF";
            case "CI_STATUS": case "CI_HEALED": case "BOT_CREATED": case "STATE_SYNC": return "STATUS";
            default: return t;
        }
    }
}
