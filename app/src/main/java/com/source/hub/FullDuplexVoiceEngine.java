package com.source.hub;

import android.annotation.SuppressLint;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * SourceHub v2.2.0 Full-Duplex Speech-to-Speech (S2S) Engine.
 *
 * Supports two real live transports:
 *  1) OpenAI Realtime WebSocket S2S (wss://api.openai.com/v1/realtime?model=gpt-4o-realtime-preview):
 *     PCM16 24kHz mic audio streamed continuously in + PCM16 audio streamed directly to AudioTrack out,
 *     with server_vad low-latency turn-taking and instant response.cancel barge-in.
 *  2) SourceHub Bridge Continuous S2S Loop (zero-setup default, no key pasting required):
 *     Pre-warmed HTTPS connection to Cloudflare Bridge /ai/voice-turn, tuned low-latency VAD
 *     (reduced hesitation gaps), non-blocking background reasoning executor (web search / image /
 *     repo tools run without stalling dialogue), and instant AudioTrack/MediaPlayer + HTTP barge-in.
 */
public final class FullDuplexVoiceEngine {

    public static final String PREF_FULL_DUPLEX_ENABLED = "full_duplex_s2s_enabled";
    public static final String PREF_OPENAI_REALTIME_KEY = "openai_realtime_api_key";

    public static final String TRANSPORT_OPENAI_REALTIME = "openai_realtime";
    public static final String TRANSPORT_BRIDGE_S2S = "bridge_s2s";

    public static final String REALTIME_HOST = "api.openai.com";
    public static final int REALTIME_PORT = 443;
    public static final String REALTIME_PATH = "/v1/realtime?model=gpt-4o-realtime-preview";
    public static final int REALTIME_SAMPLE_RATE = 24000;
    public static final int LOW_LATENCY_SILENCE_MS = 280;

    public enum State {
        IDLE,
        CONNECTING,
        LISTENING,
        THINKING_BG,
        SPEAKING,
        BARGED_IN
    }

    public interface Callback {
        void onStateChanged(State state, String transportLabel);
        void onTranscriptDelta(String speaker, String text, boolean isFinal);
        void onBackgroundResult(String tag, String summary);
        void onError(String message);
    }

    private final AtomicReference<State> state = new AtomicReference<>(State.IDLE);
    private final AtomicBoolean active = new AtomicBoolean(false);
    private final AtomicBoolean muted = new AtomicBoolean(false);
    private final AtomicInteger turnGen = new AtomicInteger(0);

    private final ExecutorService ioExec = Executors.newCachedThreadPool();
    private final ExecutorService bgReasoningExec = Executors.newFixedThreadPool(2);

    private volatile String activeTransport = TRANSPORT_BRIDGE_S2S;
    private volatile Callback callback;
    private volatile SSLSocket wsSocket;
    private volatile OutputStream wsOut;
    private volatile AudioRecord realtimeRecord;
    private volatile AudioTrack realtimeTrack;
    private volatile HttpURLConnection activeHttpConn;
    private volatile Future<?> activeBgTask;
    private final List<Future<?>> durableFollowThrough = new CopyOnWriteArrayList<>();
    private volatile Runnable externalBargeInHook;

    public void setCallback(Callback cb) {
        this.callback = cb;
    }

    public void setExternalBargeInHook(Runnable hook) {
        this.externalBargeInHook = hook;
    }

    public State getState() {
        return state.get();
    }

    public boolean isActive() {
        return active.get();
    }

    public int getTurnGeneration() {
        return turnGen.get();
    }

    public String getActiveTransport() {
        return activeTransport;
    }

    public void setMuted(boolean m) {
        muted.set(m);
    }

    public boolean isMuted() {
        return muted.get();
    }

    /** Selects OpenAI Realtime S2S when an OpenAI API key is saved; otherwise zero-setup Bridge S2S. */
    public static String selectTransport(String openAiApiKey) {
        if (openAiApiKey != null && openAiApiKey.trim().startsWith("sk-") && openAiApiKey.trim().length() >= 20) {
            return TRANSPORT_OPENAI_REALTIME;
        }
        return TRANSPORT_BRIDGE_S2S;
    }

    public static String transportLabel(String transport) {
        if (TRANSPORT_OPENAI_REALTIME.equals(transport)) {
            return "OpenAI Realtime S2S";
        }
        return "Bridge voice (turn-based)";
    }

    public static String mapToRealtimeVoice(String voiceName) {
        if (voiceName == null) return "coral";
        String low = voiceName.trim().toLowerCase();
        if (low.contains("eve")) return "coral";
        if (low.contains("ara")) return "shimmer";
        if (low.contains("rex")) return "ash";
        if (low.contains("sal")) return "echo";
        if (low.contains("leo")) return "verse";
        if (low.contains("una")) return "ballad";
        if (low.contains("gork")) return "sage";
        return "coral";
    }

    public static JSONObject buildRealtimeSessionUpdateJson(String voiceName, String mode, String languageTag, String instructions) throws Exception {
        JSONObject vad = new JSONObject()
                .put("type", "server_vad")
                .put("threshold", 0.45)
                .put("prefix_padding_ms", 200)
                .put("silence_duration_ms", LOW_LATENCY_SILENCE_MS)
                .put("create_response", true);
        String prompt = instructions == null ? "" : instructions.trim();
        if (prompt.isEmpty()) {
            prompt = VoiceProsody.buildModeAndLanguageDirective(mode, "", languageTag);
        }
        JSONObject session = new JSONObject()
                .put("modalities", new org.json.JSONArray().put("audio").put("text"))
                .put("voice", mapToRealtimeVoice(voiceName))
                .put("input_audio_format", "pcm16")
                .put("output_audio_format", "pcm16")
                .put("turn_detection", vad)
                .put("instructions", prompt);
        return new JSONObject()
                .put("type", "session.update")
                .put("session", session);
    }

    public static JSONObject buildRealtimeCancelJson() throws Exception {
        return new JSONObject().put("type", "response.cancel");
    }

    public static JSONObject buildRealtimeAudioAppendJson(byte[] pcm16Bytes) throws Exception {
        String b64 = Base64.getEncoder().encodeToString(pcm16Bytes == null ? new byte[0] : pcm16Bytes);
        return new JSONObject()
                .put("type", "input_audio_buffer.append")
                .put("audio", b64);
    }

    public static JSONObject buildBridgeS2SPayload(String text,
                                                   String voiceName,
                                                   String mode,
                                                   String languageTag,
                                                   String systemPrompt,
                                                   String backgroundContext) throws Exception {
        StringBuilder sys = new StringBuilder();
        if (systemPrompt != null && !systemPrompt.trim().isEmpty()) {
            sys.append(systemPrompt.trim()).append("\n");
        }
        sys.append(VoiceProsody.buildModeAndLanguageDirective(mode, "", languageTag));
        if (backgroundContext != null && !backgroundContext.trim().isEmpty()) {
            sys.append("\nBackground reasoning context: ").append(backgroundContext.trim());
        }
        return new JSONObject()
                .put("text", text == null ? "" : text)
                .put("voice", voiceName == null || voiceName.trim().isEmpty() ? "Eve" : voiceName.trim())
                .put("mode", mode == null || mode.trim().isEmpty() ? "Assistant" : mode.trim())
                .put("language", languageTag == null || languageTag.trim().isEmpty() ? "en-US" : languageTag.trim())
                .put("fullDuplex", true)
                .put("lowLatency", true)
                .put("system", sys.toString());
    }

    private void transition(State next) {
        state.set(next);
        Callback cb = callback;
        if (cb != null) {
            cb.onStateChanged(next, transportLabel(activeTransport));
        }
    }

    /**
     * Starts Full-Duplex S2S mode. Uses OpenAI Realtime WebSocket when an OpenAI key is provided,
     * or starts the pre-warmed Cloudflare Bridge S2S loop with zero key setup.
     */
    public void start(String openAiApiKey, String voiceName, String mode, String languageTag, String instructions) {
        stop();
        active.set(true);
        turnGen.incrementAndGet();
        activeTransport = selectTransport(openAiApiKey);
        transition(State.CONNECTING);

        if (TRANSPORT_OPENAI_REALTIME.equals(activeTransport)) {
            ioExec.submit(() -> runOpenAiRealtimeLoop(openAiApiKey.trim(), voiceName, mode, languageTag, instructions));
        } else {
            // Pre-warm bridge TLS connection in background for low-latency first turn
            ioExec.submit(() -> {
                prewarmBridge();
                if (active.get()) {
                    transition(State.LISTENING);
                }
            });
        }
    }

    /**
     * Runs a non-blocking background reasoning task (e.g. live web search, image lookup, repo check)
     * without stalling ongoing dialogue. Cancels cleanly on barge-in or stop.
     */
    public Future<?> submitBackgroundReasoning(String tag, java.util.concurrent.Callable<String> task) {
        final int gen = turnGen.get();
        if (active.get() && state.get() == State.LISTENING) {
            transition(State.THINKING_BG);
        }
        Future<?> f = bgReasoningExec.submit(() -> {
            try {
                String res = task.call();
                if (gen == turnGen.get() && res != null && !res.isEmpty()) {
                    Callback cb = callback;
                    if (cb != null) cb.onBackgroundResult(tag, res);
                }
            } catch (Throwable ignored) {}
            if (gen == turnGen.get() && active.get() && state.get() == State.THINKING_BG) {
                transition(State.LISTENING);
            }
        });
        activeBgTask = f;
        return f;
    }

    /**
     * App edit / upgrade work started during Live Call. Barge-in and End do not cancel it.
     * The result is delivered even after the call has stopped, so Eve can post a verified APK link.
     */
    public Future<?> submitDurableFollowThrough(String tag, java.util.concurrent.Callable<String> task) {
        Future<?> f = bgReasoningExec.submit(() -> {
            String res = "";
            try {
                res = task.call();
            } catch (Throwable t) {
                res = "Follow-through failed: " + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
            }
            Callback cb = callback;
            if (cb != null && res != null && !res.isEmpty()) {
                try { cb.onBackgroundResult(tag == null ? "follow-through" : tag, res); } catch (Throwable ignored) {}
            }
        });
        durableFollowThrough.add(f);
        return f;
    }

    public int durableInFlight() {
        int n = 0;
        for (Future<?> f : durableFollowThrough) {
            if (f != null && !f.isDone()) n++;
        }
        return n;
    }

    /**
     * Instant interruption & barge-in: halts audio playback, cancels active HTTP/WebSocket response
     * and pending background reasoning, and immediately returns to LISTENING.
     */
    public void bargeIn() {
        turnGen.incrementAndGet();
        transition(State.BARGED_IN);

        // 1. Halt AudioTrack immediately
        AudioTrack tr = realtimeTrack;
        if (tr != null) {
            try { tr.pause(); tr.flush(); tr.play(); } catch (Throwable ignored) {}
        }

        // 2. Cancel active OpenAI Realtime response over WebSocket
        OutputStream out = wsOut;
        if (out != null && TRANSPORT_OPENAI_REALTIME.equals(activeTransport)) {
            ioExec.submit(() -> {
                try {
                    sendWsTextFrame(out, buildRealtimeCancelJson().toString());
                } catch (Throwable ignored) {}
            });
        }

        // 3. Cancel active HTTP connection and background task
        HttpURLConnection conn = activeHttpConn;
        if (conn != null) {
            activeHttpConn = null;
            try { conn.disconnect(); } catch (Throwable ignored) {}
        }
        Future<?> bg = activeBgTask;
        if (bg != null) {
            activeBgTask = null;
            try { bg.cancel(true); } catch (Throwable ignored) {}
        }

        // 4. Invoke external audio/stream cancel hook (VoiceEngine + LiveReasoningEngine)
        Runnable hook = externalBargeInHook;
        if (hook != null) {
            try { hook.run(); } catch (Throwable ignored) {}
        }

        if (active.get()) {
            transition(State.LISTENING);
        } else {
            transition(State.IDLE);
        }
    }

    public void registerActiveHttp(HttpURLConnection conn) {
        this.activeHttpConn = conn;
    }

    public void markSpeaking(boolean speakingNow) {
        if (!active.get()) return;
        transition(speakingNow ? State.SPEAKING : State.LISTENING);
    }

    public void stop() {
        active.set(false);
        turnGen.incrementAndGet();
        HttpURLConnection conn = activeHttpConn;
        activeHttpConn = null;
        if (conn != null) {
            try { conn.disconnect(); } catch (Throwable ignored) {}
        }
        Future<?> bg = activeBgTask;
        activeBgTask = null;
        if (bg != null) {
            try { bg.cancel(true); } catch (Throwable ignored) {}
        }
        AudioRecord rec = realtimeRecord;
        realtimeRecord = null;
        if (rec != null) {
            try { rec.stop(); } catch (Throwable ignored) {}
            try { rec.release(); } catch (Throwable ignored) {}
        }
        AudioTrack tr = realtimeTrack;
        realtimeTrack = null;
        if (tr != null) {
            try { tr.stop(); } catch (Throwable ignored) {}
            try { tr.release(); } catch (Throwable ignored) {}
        }
        Socket s = wsSocket;
        wsSocket = null;
        wsOut = null;
        if (s != null) {
            try { s.close(); } catch (Throwable ignored) {}
        }
        transition(State.IDLE);
    }

    private void prewarmBridge() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL + "/health").openConnection();
            c.setRequestMethod("GET");
            c.setConnectTimeout(4000);
            c.setReadTimeout(4000);
            c.getResponseCode();
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try { c.disconnect(); } catch (Throwable ignored) {}
        }
    }

    private void runOpenAiRealtimeLoop(String apiKey, String voiceName, String mode, String languageTag, String instructions) {
        try {
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket socket = (SSLSocket) factory.createSocket(REALTIME_HOST, REALTIME_PORT);
            socket.setSoTimeout(30000);
            wsSocket = socket;

            byte[] keyBytes = new byte[16];
            new SecureRandom().nextBytes(keyBytes);
            String wsKey = Base64.getEncoder().encodeToString(keyBytes);

            OutputStream out = socket.getOutputStream();
            wsOut = out;
            InputStream in = socket.getInputStream();

            String handshake = "GET " + REALTIME_PATH + " HTTP/1.1\r\n"
                    + "Host: " + REALTIME_HOST + "\r\n"
                    + "Upgrade: websocket\r\n"
                    + "Connection: Upgrade\r\n"
                    + "Sec-WebSocket-Key: " + wsKey + "\r\n"
                    + "Sec-WebSocket-Version: 13\r\n"
                    + "Authorization: Bearer " + apiKey + "\r\n"
                    + "OpenAI-Beta: realtime=v1\r\n\r\n";
            out.write(handshake.getBytes(StandardCharsets.UTF_8));
            out.flush();

            String statusLine = readHttpHandshakeHeader(in);
            if (!statusLine.contains("101")) {
                throw new IllegalStateException("Realtime WS handshake failed: " + statusLine);
            }

            // Send session configuration
            sendWsTextFrame(out, buildRealtimeSessionUpdateJson(voiceName, mode, languageTag, instructions).toString());
            transition(State.LISTENING);

            // Init AudioTrack for 24kHz PCM16 streaming output
            int minOut = AudioTrack.getMinBufferSize(REALTIME_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(REALTIME_SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(Math.max(minOut, 8192))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            realtimeTrack = track;
            track.play();

            // Start continuous mic capture thread streaming PCM16 frames to OpenAI Realtime
            ioExec.submit(() -> streamMicToRealtime(out));

            // Read incoming WebSocket frames
            while (active.get() && !socket.isClosed()) {
                String frame = readWsTextFrame(in);
                if (frame == null) break;
                handleRealtimeEvent(frame, track);
            }
        } catch (Throwable t) {
            if (active.get()) {
                // Fall back automatically to zero-setup Bridge S2S so Kate's call never dies
                activeTransport = TRANSPORT_BRIDGE_S2S;
                transition(State.LISTENING);
                Callback cb = callback;
                if (cb != null) {
                    cb.onError("OpenAI Realtime unavailable (" + t.getMessage() + "); switched to SourceHub Bridge S2S");
                }
            }
        }
    }

    // RECORD_AUDIO is requested before a live call starts; a revoked permission is caught below.
    @SuppressLint("MissingPermission")
    private void streamMicToRealtime(OutputStream out) {
        int minIn = AudioRecord.getMinBufferSize(REALTIME_SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord rec = null;
        try {
            rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    REALTIME_SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(minIn, 4800));
            realtimeRecord = rec;
            rec.startRecording();
            byte[] buf = new byte[4800]; // 100ms chunks at 24kHz PCM16
            while (active.get() && TRANSPORT_OPENAI_REALTIME.equals(activeTransport)) {
                int n = rec.read(buf, 0, buf.length);
                if (n > 0 && !muted.get()) {
                    byte[] chunk = new byte[n];
                    System.arraycopy(buf, 0, chunk, 0, n);
                    sendWsTextFrame(out, buildRealtimeAudioAppendJson(chunk).toString());
                }
            }
        } catch (SecurityException ignored) {
        } catch (Throwable ignored) {
        } finally {
            if (rec != null) {
                try { rec.stop(); } catch (Throwable ignored) {}
                try { rec.release(); } catch (Throwable ignored) {}
            }
        }
    }

    private void handleRealtimeEvent(String jsonText, AudioTrack track) {
        try {
            JSONObject ev = new JSONObject(jsonText);
            String type = ev.optString("type", "");
            if ("input_audio_buffer.speech_started".equals(type)) {
                bargeIn();
            } else if ("response.audio.delta".equals(type)) {
                String delta = ev.optString("delta", "");
                if (!delta.isEmpty()) {
                    transition(State.SPEAKING);
                    byte[] pcm = Base64.getDecoder().decode(delta);
                    track.write(pcm, 0, pcm.length);
                }
            } else if ("response.audio.done".equals(type) || "response.done".equals(type)) {
                if (active.get()) transition(State.LISTENING);
            } else if ("response.audio_transcript.delta".equals(type)) {
                String delta = ev.optString("delta", "");
                Callback cb = callback;
                if (cb != null && !delta.isEmpty()) cb.onTranscriptDelta("assistant", delta, false);
            } else if ("response.audio_transcript.done".equals(type)) {
                String transcript = ev.optString("transcript", "");
                Callback cb = callback;
                if (cb != null && !transcript.isEmpty()) cb.onTranscriptDelta("assistant", transcript, true);
            } else if ("conversation.item.input_audio_transcription.completed".equals(type)) {
                String transcript = ev.optString("transcript", "");
                Callback cb = callback;
                if (cb != null && !transcript.isEmpty()) cb.onTranscriptDelta("user", transcript, true);
            }
        } catch (Throwable ignored) {}
    }

    private static String readHttpHandshakeHeader(InputStream in) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int prev1 = 0, prev2 = 0, prev3 = 0, cur;
        while ((cur = in.read()) != -1) {
            baos.write(cur);
            if (prev3 == '\r' && prev2 == '\n' && prev1 == '\r' && cur == '\n') break;
            prev3 = prev2;
            prev2 = prev1;
            prev1 = cur;
            if (baos.size() > 8192) break;
        }
        String all = baos.toString("UTF-8");
        int nl = all.indexOf("\r\n");
        return nl > 0 ? all.substring(0, nl) : all;
    }

    private static synchronized void sendWsTextFrame(OutputStream out, String text) throws Exception {
        byte[] payload = text.getBytes(StandardCharsets.UTF_8);
        byte[] mask = new byte[4];
        new SecureRandom().nextBytes(mask);
        ByteArrayOutputStream frame = new ByteArrayOutputStream(payload.length + 14);
        frame.write(0x81); // FIN + text frame
        if (payload.length <= 125) {
            frame.write(0x80 | payload.length);
        } else if (payload.length <= 65535) {
            frame.write(0x80 | 126);
            frame.write((payload.length >> 8) & 0xFF);
            frame.write(payload.length & 0xFF);
        } else {
            frame.write(0x80 | 127);
            long len = payload.length;
            for (int i = 7; i >= 0; i--) frame.write((int) ((len >> (i * 8)) & 0xFF));
        }
        frame.write(mask);
        for (int i = 0; i < payload.length; i++) {
            frame.write(payload[i] ^ mask[i % 4]);
        }
        out.write(frame.toByteArray());
        out.flush();
    }

    private static String readWsTextFrame(InputStream in) throws Exception {
        int b1 = in.read();
        if (b1 == -1) return null;
        int opcode = b1 & 0x0F;
        int b2 = in.read();
        if (b2 == -1) return null;
        boolean masked = (b2 & 0x80) != 0;
        long len = b2 & 0x7F;
        if (len == 126) {
            len = ((in.read() & 0xFF) << 8) | (in.read() & 0xFF);
        } else if (len == 127) {
            len = 0;
            for (int i = 0; i < 8; i++) len = (len << 8) | (in.read() & 0xFF);
        }
        byte[] mask = new byte[4];
        if (masked) readFully(in, mask);
        if (len > 4_000_000L) return null;
        byte[] data = new byte[(int) len];
        readFully(in, data);
        if (masked) {
            for (int i = 0; i < data.length; i++) data[i] ^= mask[i % 4];
        }
        if (opcode == 0x8) return null; // close frame
        if (opcode == 0x1 || opcode == 0x0) {
            return new String(data, StandardCharsets.UTF_8);
        }
        return "";
    }

    private static void readFully(InputStream in, byte[] buf) throws Exception {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n == -1) throw new IllegalStateException("EOF");
            off += n;
        }
    }
}
