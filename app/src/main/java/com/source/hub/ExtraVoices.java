package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * v2.1.4: Kokoro and Google Cloud voice output, restored alongside the 6 Studio Cloud Voices.
 *
 *  - Local Termux Kokoro: kokoro-fastapi on http://127.0.0.1:8880 (OpenAI-style POST /v1/audio/speech)
 *    and the shared source_voice.py server on http://127.0.0.1:8096 (POST /tts -> WAV).
 *  - Cloud Kokoro: hexgrad/kokoro-82m through the live Cloudflare bridge POST /ai/voice-turn (read word for word).
 *  - Google Cloud Text-to-Speech: POST https://texttospeech.googleapis.com/v1/text:synthesize (Studio / Neural2 / Chirp 3 HD).
 *    This is voice OUTPUT only; speech recognition stays on the offline sherpa-onnx Zipformer.
 *
 * Pure Java (java.net + org.json) so it is unit-tested on the JVM.
 */
public final class ExtraVoices {
    private ExtraVoices() {}

    public static final String ENGINE_STUDIO = "studio";
    public static final String ENGINE_KOKORO_LOCAL = "kokoro_local";
    public static final String ENGINE_KOKORO_CLOUD = "kokoro_cloud";
    public static final String ENGINE_GOOGLE = "google_cloud";
    public static final String ENGINE_CLONED = "cloned";

    public static final String PREF_ENGINE = "voice_output_engine";
    public static final String PREF_KOKORO_LOCAL_VOICE = "kokoro_local_voice";
    public static final String PREF_KOKORO_CLOUD_VOICE = "kokoro_cloud_voice";
    public static final String PREF_GOOGLE_VOICE = "google_cloud_voice";
    public static final String PREF_GOOGLE_TTS_KEY = "gcloud_tts_key";

    public static final String KOKORO_FASTAPI_BASE = "http://127.0.0.1:8880";
    public static final String SOURCE_VOICE_BASE = "http://127.0.0.1:8096";
    public static final String GOOGLE_TTS_URL = "https://texttospeech.googleapis.com/v1/text:synthesize";
    public static final String KOKORO_CLOUD_MODEL = "hexgrad/kokoro-82m";

    public static final String DEFAULT_KOKORO_VOICE = "af_heart";
    public static final String DEFAULT_GOOGLE_VOICE = "en-US-Studio-O";

    /** A selectable voice: id is what the engine receives, label is what Kate sees. */
    public static final class Choice {
        public final String id;
        public final String label;
        public Choice(String id, String label) { this.id = id; this.label = label; }
    }

    public static String normalizeEngine(String engine) {
        if (engine == null) return ENGINE_STUDIO;
        String e = engine.trim().toLowerCase(Locale.US);
        if (ENGINE_KOKORO_LOCAL.equals(e) || ENGINE_KOKORO_CLOUD.equals(e) || ENGINE_GOOGLE.equals(e) || ENGINE_CLONED.equals(e)) return e;
        return ENGINE_STUDIO;
    }

    public static boolean isStudio(String engine) {
        return ENGINE_STUDIO.equals(normalizeEngine(engine));
    }

    public static String engineLabel(String engine) {
        switch (normalizeEngine(engine)) {
            case ENGINE_KOKORO_LOCAL: return "Kokoro (Local Termux)";
            case ENGINE_KOKORO_CLOUD: return "Kokoro (Cloud)";
            case ENGINE_GOOGLE: return "Google Cloud";
            case ENGINE_CLONED: return "Cloned Voice";
            default: return "Studio Cloud Voice";
        }
    }

    /** Local Kokoro-82M voices (English), shown in Settings > Voice. */
    public static final Choice[] KOKORO_LOCAL_VOICES = {
            new Choice("af_heart", "Heart"),
            new Choice("af_bella", "Bella"),
            new Choice("af_sarah", "Sarah"),
            new Choice("af_nicole", "Nicole"),
            new Choice("af_sky", "Sky"),
            new Choice("am_michael", "Michael"),
            new Choice("am_adam", "Adam"),
            new Choice("am_puck", "Puck"),
            new Choice("bf_emma", "Emma (UK)"),
            new Choice("bf_isabella", "Isabella (UK)"),
            new Choice("bm_george", "George (UK)"),
            new Choice("bm_fable", "Fable (UK)"),
    };

    /**
     * Cloud Kokoro voices reachable through the bridge. The bridge maps the Studio voice names to Kokoro IDs:
     * coral->af_heart, shimmer->af_bella, verse->af_sarah, ash->am_michael, sage->am_adam, ballad->bm_george.
     */
    public static final Choice[] KOKORO_CLOUD_VOICES = {
            new Choice("coral", "Heart (af_heart)"),
            new Choice("shimmer", "Bella (af_bella)"),
            new Choice("verse", "Sarah (af_sarah)"),
            new Choice("ash", "Michael (am_michael)"),
            new Choice("sage", "Adam (am_adam)"),
            new Choice("ballad", "George (bm_george)"),
    };

    public static String kokoroIdForCloudChoice(String studioName) {
        String s = studioName == null ? "" : studioName.trim().toLowerCase(Locale.US);
        switch (s) {
            case "shimmer": return "af_bella";
            case "verse": return "af_sarah";
            case "ash": return "am_michael";
            case "sage": return "am_adam";
            case "ballad": return "bm_george";
            default: return "af_heart";
        }
    }

    /** Google Cloud TTS voices: Studio, Neural2 and Chirp 3 HD (en-US). */
    public static final Choice[] GOOGLE_VOICES = {
            new Choice("en-US-Studio-O", "Studio O (female)"),
            new Choice("en-US-Studio-Q", "Studio Q (male)"),
            new Choice("en-US-Neural2-F", "Neural2 F (female)"),
            new Choice("en-US-Neural2-C", "Neural2 C (female)"),
            new Choice("en-US-Neural2-D", "Neural2 D (male)"),
            new Choice("en-US-Neural2-J", "Neural2 J (male)"),
            new Choice("en-US-Chirp3-HD-Aoede", "Chirp 3 HD Aoede"),
            new Choice("en-US-Chirp3-HD-Kore", "Chirp 3 HD Kore"),
            new Choice("en-US-Chirp3-HD-Charon", "Chirp 3 HD Charon"),
            new Choice("en-US-Chirp3-HD-Puck", "Chirp 3 HD Puck"),
    };

    public static String labelFor(Choice[] list, String id) {
        if (list != null && id != null) for (Choice c : list) if (c.id.equals(id)) return c.label;
        return id == null ? "" : id;
    }

    public static String googleLanguageCode(String voiceName) {
        if (voiceName == null) return "en-US";
        String[] p = voiceName.split("-");
        if (p.length >= 2 && p[0].length() == 2 && p[1].length() == 2) return p[0] + "-" + p[1];
        return "en-US";
    }

    /** Google key priority: dedicated Google Cloud TTS key, then the saved Gemini key. Empty = fall back to Studio. */
    public static String resolveGoogleKey(String dedicatedTtsKey, String savedGeminiKey) {
        if (dedicatedTtsKey != null && !dedicatedTtsKey.trim().isEmpty()) return dedicatedTtsKey.trim();
        if (savedGeminiKey != null && !savedGeminiKey.trim().isEmpty()) return savedGeminiKey.trim();
        return "";
    }

    public static String googleRequestBody(String text, String voiceName, float speed) throws Exception {
        String v = voiceName == null || voiceName.trim().isEmpty() ? DEFAULT_GOOGLE_VOICE : voiceName.trim();
        float rate = BotVoiceSettings.clampSpeed(speed);
        return new JSONObject()
                .put("input", new JSONObject().put("text", clip(text, 4500)))
                .put("voice", new JSONObject().put("languageCode", googleLanguageCode(v)).put("name", v))
                .put("audioConfig", new JSONObject().put("audioEncoding", "MP3").put("speakingRate", (double) rate))
                .toString();
    }

    public static byte[] parseGoogleAudio(String responseJson) throws Exception {
        if (responseJson == null || responseJson.trim().isEmpty()) throw new Exception("empty Google TTS response");
        JSONObject o = new JSONObject(responseJson);
        byte[] audio = Base64.getDecoder().decode(o.optString("audioContent", "").replace("\n", ""));
        if (audio.length < 200) throw new Exception("Google TTS returned no audio");
        return audio;
    }

    /** Synthesize with Google Cloud TTS. Returns MP3 bytes. */
    public static byte[] googleSynth(String apiKey, String text, String voiceName, float speed) throws Exception {
        if (apiKey == null || apiKey.trim().isEmpty()) throw new Exception("no Google key");
        String url = GOOGLE_TTS_URL + "?key=" + URLEncoder.encode(apiKey.trim(), "UTF-8");
        Resp r = post(url, googleRequestBody(text, voiceName, speed), null, null, 8000, 30000);
        if (r.code != 200) throw new Exception("Google TTS HTTP " + r.code);
        return parseGoogleAudio(new String(r.body, StandardCharsets.UTF_8));
    }

    public static String kokoroFastApiBody(String text, String voice, float speed) throws Exception {
        return new JSONObject()
                .put("model", "kokoro")
                .put("input", clip(text, 3500))
                .put("voice", voice == null || voice.trim().isEmpty() ? DEFAULT_KOKORO_VOICE : voice.trim())
                .put("response_format", "mp3")
                .put("speed", (double) BotVoiceSettings.clampSpeed(speed))
                .toString();
    }

    public static String sourceVoiceBody(String text, String voice, float speed) throws Exception {
        return new JSONObject()
                .put("text", clip(text, 3500))
                .put("voice", voice == null || voice.trim().isEmpty() ? DEFAULT_KOKORO_VOICE : voice.trim())
                .put("speed", (double) BotVoiceSettings.clampSpeed(speed))
                .toString();
    }

    public static final class Audio {
        public final byte[] bytes;
        public final String ext; // "mp3" or "wav"
        public final String source;
        public Audio(byte[] bytes, String ext, String source) { this.bytes = bytes; this.ext = ext; this.source = source; }
    }

    /**
     * Local Termux Kokoro. Tries kokoro-fastapi on 127.0.0.1:8880 first, then source_voice.py on 127.0.0.1:8096.
     * Throws if neither is running.
     */
    public static Audio localKokoroSynth(String text, String voice, float speed) throws Exception {
        return localKokoroSynth(text, voice, speed, KOKORO_FASTAPI_BASE, SOURCE_VOICE_BASE);
    }

    public static Audio localKokoroSynth(String text, String voice, float speed, String fastApiBase, String sourceVoiceBase) throws Exception {
        String err = "";
        try {
            Resp r = post(fastApiBase + "/v1/audio/speech", kokoroFastApiBody(text, voice, speed), null, null, 1200, 30000);
            if (r.code == 200 && r.body.length > 200 && !looksLikeJson(r.body)) {
                return new Audio(r.body, isWav(r.body) ? "wav" : "mp3", "kokoro-fastapi:8880");
            }
            err = "8880 HTTP " + r.code;
        } catch (Exception e) { err = "8880 " + e.getClass().getSimpleName(); }
        try {
            Resp r = post(sourceVoiceBase + "/tts", sourceVoiceBody(text, voice, speed), null, null, 1200, 30000);
            if (r.code == 200 && isWav(r.body)) return new Audio(r.body, "wav", "source_voice:8096");
            err += "; 8096 HTTP " + r.code;
        } catch (Exception e) { err += "; 8096 " + e.getClass().getSimpleName(); }
        throw new Exception("Local Kokoro not reachable (" + err + ")");
    }

    public static JSONObject kokoroCloudPayload(String text, String cloudChoice) throws Exception {
        String v = cloudChoice == null || cloudChoice.trim().isEmpty() ? "coral" : cloudChoice.trim().toLowerCase(Locale.US);
        return new JSONObject()
                .put("model", KOKORO_CLOUD_MODEL)
                .put("voice", v)
                .put("systemPrompt", "Read the following word for word.")
                .put("prompt", clip(text, 3500));
    }

    /** Cloud Kokoro through the Cloudflare bridge /ai/voice-turn. Returns MP3 bytes. */
    public static byte[] cloudKokoroSynth(String bridgeUrl, String clientSecret, String text, String cloudChoice) throws Exception {
        String base = bridgeUrl == null || bridgeUrl.trim().isEmpty() ? CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL : bridgeUrl.trim();
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String sec = clientSecret == null || clientSecret.trim().isEmpty() ? CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET : clientSecret.trim();
        Resp r = post(base + "/ai/voice-turn", kokoroCloudPayload(text, cloudChoice).toString(),
                CloudServices.BRIDGE_CLIENT_HEADER, sec, 8000, 45000);
        if (r.code != 200) throw new Exception("Bridge HTTP " + r.code);
        JSONObject o = new JSONObject(new String(r.body, StandardCharsets.UTF_8));
        if (!o.optBoolean("ok", false)) throw new Exception(o.optString("error", "bridge voice failed"));
        byte[] audio = Base64.getDecoder().decode(o.optString("audioBase64", "").replace("\n", ""));
        if (audio.length < 200) throw new Exception("bridge returned no audio");
        return audio;
    }

    /** Studio Cloud Voice read-aloud through the bridge (fallback when Kokoro/Google can't speak). Returns MP3 or empty. */
    public static byte[] studioSynth(String bridgeUrl, String clientSecret, String text, String studioVoiceName) {
        try {
            String base = bridgeUrl == null || bridgeUrl.trim().isEmpty() ? CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL : bridgeUrl.trim();
            if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
            String sec = clientSecret == null || clientSecret.trim().isEmpty() ? CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET : clientSecret.trim();
            JSONObject p = new JSONObject()
                    .put("model", "openai/gpt-audio")
                    .put("voice", VoiceEngine.mapToStudioVoice(studioVoiceName))
                    .put("systemPrompt", "Read the following word for word.")
                    .put("prompt", clip(text, 3500));
            Resp r = post(base + "/ai/voice-turn", p.toString(), CloudServices.BRIDGE_CLIENT_HEADER, sec, 8000, 45000);
            if (r.code != 200) return new byte[0];
            JSONObject o = new JSONObject(new String(r.body, StandardCharsets.UTF_8));
            byte[] audio = Base64.getDecoder().decode(o.optString("audioBase64", "").replace("\n", ""));
            return audio.length >= 200 ? audio : new byte[0];
        } catch (Exception e) {
            return new byte[0];
        }
    }

    /** Lists Google Cloud en-US voices (Studio, Neural2, Chirp 3 HD, WaveNet) for the saved key. */
    public static List<Choice> listGoogleVoices(String apiKey) throws Exception {
        List<Choice> out = new ArrayList<>();
        String url = "https://texttospeech.googleapis.com/v1/voices?languageCode=en-US&key=" + URLEncoder.encode(apiKey.trim(), "UTF-8");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(8000); c.setReadTimeout(20000);
            if (c.getResponseCode() != 200) throw new Exception("Google voices HTTP " + c.getResponseCode());
            JSONArray arr = new JSONObject(new String(readAll(c.getInputStream()), StandardCharsets.UTF_8)).optJSONArray("voices");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String n = o.optString("name", "");
                String fam = n.contains("Studio") ? "Studio" : n.contains("Chirp3-HD") ? "Chirp 3 HD"
                        : n.contains("Neural2") ? "Neural2" : n.contains("Wavenet") ? "WaveNet" : null;
                if (fam == null) continue;
                String g = o.optString("ssmlGender", "").toLowerCase(Locale.US);
                out.add(new Choice(n, fam + " " + n.substring(n.lastIndexOf('-') + 1) + (g.isEmpty() ? "" : " (" + g + ")")));
            }
        } finally { c.disconnect(); }
        return out;
    }

    static boolean isWav(byte[] b) {
        return b != null && b.length > 44 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F';
    }

    static boolean looksLikeJson(byte[] b) {
        if (b == null) return false;
        for (byte x : b) {
            if (x == ' ' || x == '\n' || x == '\r' || x == '\t') continue;
            return x == '{';
        }
        return false;
    }

    private static String clip(String s, int max) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    static final class Resp { final int code; final byte[] body; Resp(int c, byte[] b) { code = c; body = b; } }

    static Resp post(String url, String json, String headerName, String headerValue, int connectMs, int readMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(connectMs);
            c.setReadTimeout(readMs);
            c.setUseCaches(false);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("User-Agent", "SourceHub/2.1.4");
            if (headerName != null) c.setRequestProperty(headerName, headerValue);
            try (OutputStream os = c.getOutputStream()) { os.write(json.getBytes(StandardCharsets.UTF_8)); }
            int code = c.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            return new Resp(code, in == null ? new byte[0] : readAll(in));
        } finally { c.disconnect(); }
    }

    static byte[] readAll(InputStream in) throws Exception {
        try (InputStream i = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = i.read(b)) > 0) bo.write(b, 0, n);
            return bo.toByteArray();
        }
    }
}
