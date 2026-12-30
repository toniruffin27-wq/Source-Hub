package com.source.hub;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * SourceHub v2.2.0 Real 2-Minute Neural Voice Cloning Engine.
 *
 * Supports:
 *  - In-app 16kHz PCM16 mono WAV microphone capture up to 120 seconds (2 minutes) with live timer
 *  - Existing WAV/audio sample import
 *  - ElevenLabs Instant Voice Cloning (POST /v1/voices/add + POST /v1/text-to-speech/{voice_id})
 *  - Local Termux Neural Cloning Server (XTTS-v2 / F5-TTS / Chatterbox at http://127.0.0.1:8097)
 *  - Persistent saved cloned voice profiles stored in JSON so clones appear right in the voice picker.
 */
public final class VoiceCloningEngine {

    public static final int MAX_SAMPLE_SECONDS = 120;
    public static final int SAMPLE_RATE = 16000;
    public static final int CHANNELS = 1;
    public static final int BITS_PER_SAMPLE = 16;

    public static final String PREF_ELEVENLABS_KEY = "elevenlabs_api_key";
    public static final String PREF_ACTIVE_CLONE_ID = "active_cloned_voice_id";

    public static final String BACKEND_ELEVENLABS = "elevenlabs";
    public static final String BACKEND_TERMUX_XTTS = "termux_xtts";
    public static final String BACKEND_LOCAL_PROFILE = "local_profile";

    public static final String ELEVENLABS_ADD_URL = "https://api.elevenlabs.io/v1/voices/add";
    public static final String ELEVENLABS_TTS_BASE = "https://api.elevenlabs.io/v1/text-to-speech/";
    public static final String TERMUX_CLONE_BASE = "http://127.0.0.1:8097";
    public static final String SYNTHESIS_NEEDS_BACKEND = "Needs ElevenLabs key or Termux";

    /**
     * True when synthesis has the credentials it needs to be attempted. Local Termux backends
     * still need the local server running; a null result is handled as "no audio produced".
     */
    public static boolean canTrySynthesis(ClonedVoice voice, String elevenLabsKey) {
        if (voice == null) return false;
        if (BACKEND_ELEVENLABS.equals(voice.backend)) {
            return !voice.remoteVoiceId.isEmpty() && elevenLabsKey != null && !elevenLabsKey.trim().isEmpty();
        }
        return true;
    }

    public static final class ClonedVoice {
        public final String id;
        public final String name;
        public final String backend;
        public final String remoteVoiceId;
        public final String sampleWavPath;
        public final int durationSec;
        public final long createdAtMs;

        public ClonedVoice(String id, String name, String backend, String remoteVoiceId,
                           String sampleWavPath, int durationSec, long createdAtMs) {
            this.id = id == null || id.isEmpty() ? "clone_" + UUID.randomUUID().toString().substring(0, 8) : id;
            this.name = name == null || name.trim().isEmpty() ? "Custom Clone" : name.trim();
            this.backend = backend == null || backend.isEmpty() ? BACKEND_LOCAL_PROFILE : backend;
            this.remoteVoiceId = remoteVoiceId == null ? "" : remoteVoiceId;
            this.sampleWavPath = sampleWavPath == null ? "" : sampleWavPath;
            this.durationSec = Math.max(0, Math.min(MAX_SAMPLE_SECONDS, durationSec));
            this.createdAtMs = createdAtMs > 0 ? createdAtMs : System.currentTimeMillis();
        }

        public JSONObject toJson() throws Exception {
            return new JSONObject()
                    .put("id", id)
                    .put("name", name)
                    .put("backend", backend)
                    .put("remoteVoiceId", remoteVoiceId)
                    .put("sampleWavPath", sampleWavPath)
                    .put("durationSec", durationSec)
                    .put("createdAtMs", createdAtMs);
        }

        public static ClonedVoice fromJson(JSONObject o) {
            if (o == null) return null;
            return new ClonedVoice(
                    o.optString("id", ""),
                    o.optString("name", "Custom Clone"),
                    o.optString("backend", BACKEND_LOCAL_PROFILE),
                    o.optString("remoteVoiceId", ""),
                    o.optString("sampleWavPath", ""),
                    o.optInt("durationSec", 0),
                    o.optLong("createdAtMs", System.currentTimeMillis())
            );
        }
    }

    public interface RecordListener {
        void onTick(int elapsedSeconds, int maxSeconds);
        void onFinished(File wavFile, int durationSeconds, String error);
    }

    private final File baseDir;
    private final File storeFile;
    private final AtomicBoolean recording = new AtomicBoolean(false);
    private volatile int lastRecordedSeconds = 0;

    public VoiceCloningEngine(File baseDir) {
        this.baseDir = baseDir;
        if (!baseDir.exists()) baseDir.mkdirs();
        this.storeFile = new File(baseDir, "cloned_voices.json");
    }

    public boolean isRecording() {
        return recording.get();
    }

    public File createNewSampleFile(String label) {
        String safe = (label == null ? "sample" : label).toLowerCase().replaceAll("[^a-z0-9]+", "_");
        if (safe.isEmpty()) safe = "sample";
        return new File(baseDir, "clone_" + safe + "_" + System.currentTimeMillis() + ".wav");
    }

    /** Builds a standard 44-byte RIFF/WAVE PCM header. */
    public static byte[] buildWavHeader(int pcmDataBytes, int sampleRate, int channels, int bitsPerSample) {
        int byteRate = sampleRate * channels * (bitsPerSample / 8);
        int blockAlign = channels * (bitsPerSample / 8);
        int chunkSize = 36 + pcmDataBytes;
        byte[] h = new byte[44];
        h[0] = 'R'; h[1] = 'I'; h[2] = 'F'; h[3] = 'F';
        writeLeInt(h, 4, chunkSize);
        h[8] = 'W'; h[9] = 'A'; h[10] = 'V'; h[11] = 'E';
        h[12] = 'f'; h[13] = 'm'; h[14] = 't'; h[15] = ' ';
        writeLeInt(h, 16, 16);
        writeLeShort(h, 20, 1); // PCM
        writeLeShort(h, 22, channels);
        writeLeInt(h, 24, sampleRate);
        writeLeInt(h, 28, byteRate);
        writeLeShort(h, 32, blockAlign);
        writeLeShort(h, 34, bitsPerSample);
        h[36] = 'd'; h[37] = 'a'; h[38] = 't'; h[39] = 'a';
        writeLeInt(h, 40, pcmDataBytes);
        return h;
    }

    private static void writeLeInt(byte[] buf, int off, int val) {
        buf[off] = (byte) (val & 0xFF);
        buf[off + 1] = (byte) ((val >> 8) & 0xFF);
        buf[off + 2] = (byte) ((val >> 16) & 0xFF);
        buf[off + 3] = (byte) ((val >> 24) & 0xFF);
    }

    private static void writeLeShort(byte[] buf, int off, int val) {
        buf[off] = (byte) (val & 0xFF);
        buf[off + 1] = (byte) ((val >> 8) & 0xFF);
    }

    public static int clampDurationSeconds(int seconds) {
        return Math.max(0, Math.min(MAX_SAMPLE_SECONDS, seconds));
    }

    /** Records up to 120 seconds (2 minutes) of 16kHz PCM16 mono audio into outWav. */
    // RECORD_AUDIO is requested before cloning starts; a revoked permission is caught below.
    @SuppressLint("MissingPermission")
    public void startRecording(final File outWav, final RecordListener listener) {
        if (!recording.compareAndSet(false, true)) return;
        lastRecordedSeconds = 0;
        new Thread(() -> {
            AudioRecord rec = null;
            int totalBytes = 0;
            String err = null;
            long startedMs = System.currentTimeMillis();
            int lastTickSec = -1;
            try {
                int minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                rec = new AudioRecord(MediaRecorder.AudioSource.MIC,
                        SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        Math.max(minBuf, 4096));
                try (FileOutputStream fos = new FileOutputStream(outWav)) {
                    fos.write(buildWavHeader(0, SAMPLE_RATE, CHANNELS, BITS_PER_SAMPLE));
                    rec.startRecording();
                    byte[] buf = new byte[3200]; // 100ms
                    int maxBytes = SAMPLE_RATE * CHANNELS * (BITS_PER_SAMPLE / 8) * MAX_SAMPLE_SECONDS;
                    while (recording.get() && totalBytes < maxBytes) {
                        int n = rec.read(buf, 0, Math.min(buf.length, maxBytes - totalBytes));
                        if (n > 0) {
                            fos.write(buf, 0, n);
                            totalBytes += n;
                        }
                        int sec = clampDurationSeconds((int) ((System.currentTimeMillis() - startedMs) / 1000L));
                        lastRecordedSeconds = sec;
                        if (sec != lastTickSec && listener != null) {
                            lastTickSec = sec;
                            listener.onTick(sec, MAX_SAMPLE_SECONDS);
                        }
                        if (sec >= MAX_SAMPLE_SECONDS) break;
                    }
                }
                try (RandomAccessFile raf = new RandomAccessFile(outWav, "rw")) {
                    raf.seek(0);
                    raf.write(buildWavHeader(totalBytes, SAMPLE_RATE, CHANNELS, BITS_PER_SAMPLE));
                }
            } catch (SecurityException se) {
                err = "Microphone permission is required to record a voice sample.";
            } catch (Throwable t) {
                err = t.getMessage();
            } finally {
                recording.set(false);
                if (rec != null) {
                    try { rec.stop(); } catch (Throwable ignored) {}
                    try { rec.release(); } catch (Throwable ignored) {}
                }
                if (listener != null) {
                    listener.onFinished(outWav, lastRecordedSeconds, err);
                }
            }
        }, "SourceHub-CloneRecorder").start();
    }

    public void stopRecording() {
        recording.set(false);
    }

    /** Builds the ElevenLabs TTS request JSON payload. */
    public static JSONObject buildElevenLabsTtsPayload(String text) throws Exception {
        JSONObject vs = new JSONObject()
                .put("stability", 0.45)
                .put("similarity_boost", 0.85)
                .put("style", 0.25)
                .put("use_speaker_boost", true);
        return new JSONObject()
                .put("text", text == null ? "" : text)
                .put("model_id", "eleven_multilingual_v2")
                .put("voice_settings", vs);
    }

    /** Builds the Local Termux XTTS-v2 / F5-TTS / Chatterbox /clone JSON payload. */
    public static JSONObject buildTermuxClonePayload(String name, byte[] wavBytes) throws Exception {
        return new JSONObject()
                .put("name", name == null || name.trim().isEmpty() ? "Custom Clone" : name.trim())
                .put("sample_wav_base64", Base64.getEncoder().encodeToString(wavBytes == null ? new byte[0] : wavBytes))
                .put("sample_rate", SAMPLE_RATE);
    }

    /** Builds the Local Termux /tts JSON payload for synthesizing speech in a cloned voice. */
    public static JSONObject buildTermuxTtsPayload(String voiceId, String text, String samplePath) throws Exception {
        return new JSONObject()
                .put("voice_id", voiceId == null ? "" : voiceId)
                .put("text", text == null ? "" : text)
                .put("speaker_wav", samplePath == null ? "" : samplePath);
    }

    /**
     * Clones a voice from the recorded/imported WAV sample using:
     *  1) ElevenLabs Instant Voice Cloning when elevenLabsKey is set;
     *  2) Otherwise Local Termux XTTS/F5-TTS/Chatterbox server at 127.0.0.1:8097/clone;
     *  3) Otherwise persists the WAV sample as a local custom voice profile ready for Termux/ElevenLabs.
     */
    public ClonedVoice cloneFromSample(String voiceName, File sampleWav, int durationSec, String elevenLabsKey) throws Exception {
        if (sampleWav == null || !sampleWav.exists() || sampleWav.length() < 44) {
            throw new IllegalArgumentException("Record or pick a valid WAV sample first.");
        }
        String cleanName = (voiceName == null || voiceName.trim().isEmpty()) ? "Kate Clone" : voiceName.trim();
        byte[] wavBytes = readFileBytes(sampleWav);

        // 1. ElevenLabs Instant Voice Cloning
        if (elevenLabsKey != null && !elevenLabsKey.trim().isEmpty()) {
            String remoteId = uploadToElevenLabs(elevenLabsKey.trim(), cleanName, sampleWav.getName(), wavBytes);
            ClonedVoice cv = new ClonedVoice("", cleanName, BACKEND_ELEVENLABS, remoteId, sampleWav.getAbsolutePath(), durationSec, System.currentTimeMillis());
            saveClone(cv);
            return cv;
        }

        // 2. Local Termux Neural Cloning Server (127.0.0.1:8097/clone)
        String termuxId = tryTermuxClone(cleanName, wavBytes);
        if (termuxId != null && !termuxId.isEmpty()) {
            ClonedVoice cv = new ClonedVoice("", cleanName, BACKEND_TERMUX_XTTS, termuxId, sampleWav.getAbsolutePath(), durationSec, System.currentTimeMillis());
            saveClone(cv);
            return cv;
        }

        // 3. Persist local sample profile so it is saved and selectable immediately
        ClonedVoice cv = new ClonedVoice("", cleanName, BACKEND_LOCAL_PROFILE, "", sampleWav.getAbsolutePath(), durationSec, System.currentTimeMillis());
        saveClone(cv);
        return cv;
    }

    private static String uploadToElevenLabs(String apiKey, String name, String fileName, byte[] wavBytes) throws Exception {
        String boundary = "----SourceHubClone" + System.currentTimeMillis();
        HttpURLConnection conn = (HttpURLConnection) new URL(ELEVENLABS_ADD_URL).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(45000);
        conn.setDoOutput(true);
        conn.setRequestProperty("xi-api-key", apiKey);
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

        try (OutputStream os = conn.getOutputStream()) {
            writeFormField(os, boundary, "name", name);
            writeFormField(os, boundary, "description", "SourceHub 2-minute instant voice clone");
            os.write(("--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"files\"; filename=\"" + fileName + "\"\r\n"
                    + "Content-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            os.write(wavBytes);
            os.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        }

        int code = conn.getResponseCode();
        String body = readStreamString(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
        if (code < 200 || code >= 300) {
            throw new IllegalStateException("ElevenLabs clone HTTP " + code + ": " + body);
        }
        String vid = new JSONObject(body).optString("voice_id", "");
        if (vid.isEmpty()) throw new IllegalStateException("ElevenLabs returned empty voice_id");
        return vid;
    }

    private static void writeFormField(OutputStream os, String boundary, String field, String value) throws Exception {
        os.write(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"" + field + "\"\r\n\r\n"
                + value + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    private static String tryTermuxClone(String name, byte[] wavBytes) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(TERMUX_CLONE_BASE + "/clone").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(1800);
            conn.setReadTimeout(20000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            byte[] body = buildTermuxClonePayload(name, wavBytes).toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) { os.write(body); }
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                String resp = readStreamString(conn.getInputStream());
                String id = new JSONObject(resp).optString("voice_id", "");
                return id.isEmpty() ? name : id;
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Throwable ignored) {}
        }
        return "";
    }

    /** Synthesizes speech using a saved ClonedVoice (ElevenLabs or Local Termux XTTS). Returns audio bytes or null. */
    public static byte[] synthesizeClonedSpeech(ClonedVoice voice, String text, String elevenLabsKey) {
        if (voice == null || text == null || text.trim().isEmpty()) return null;
        if (BACKEND_ELEVENLABS.equals(voice.backend) && !voice.remoteVoiceId.isEmpty()
                && elevenLabsKey != null && !elevenLabsKey.trim().isEmpty()) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(ELEVENLABS_TTS_BASE + voice.remoteVoiceId).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(30000);
                conn.setDoOutput(true);
                conn.setRequestProperty("xi-api-key", elevenLabsKey.trim());
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "audio/mpeg");
                byte[] body = buildElevenLabsTtsPayload(text).toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) { os.write(body); }
                if (conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
                    return readStreamBytes(conn.getInputStream());
                }
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
        // Try local Termux XTTS/F5-TTS/Chatterbox
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(TERMUX_CLONE_BASE + "/tts").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(1500);
            conn.setReadTimeout(20000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            byte[] body = buildTermuxTtsPayload(voice.remoteVoiceId.isEmpty() ? voice.name : voice.remoteVoiceId,
                    text, voice.sampleWavPath).toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) { os.write(body); }
            if (conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
                return readStreamBytes(conn.getInputStream());
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Throwable ignored) {}
        }
        return null;
    }

    public synchronized List<ClonedVoice> listClones() {
        List<ClonedVoice> out = new ArrayList<>();
        if (!storeFile.exists()) return out;
        try {
            String raw = new String(readFileBytes(storeFile), StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                ClonedVoice cv = ClonedVoice.fromJson(arr.optJSONObject(i));
                if (cv != null) out.add(cv);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public synchronized ClonedVoice findCloneById(String id) {
        if (id == null || id.trim().isEmpty()) return null;
        for (ClonedVoice cv : listClones()) {
            if (cv.id.equals(id.trim())) return cv;
        }
        return null;
    }

    public synchronized void saveClone(ClonedVoice cv) {
        List<ClonedVoice> all = listClones();
        List<ClonedVoice> updated = new ArrayList<>();
        boolean replaced = false;
        for (ClonedVoice existing : all) {
            if (existing.id.equals(cv.id)) {
                updated.add(cv);
                replaced = true;
            } else {
                updated.add(existing);
            }
        }
        if (!replaced) updated.add(0, cv);
        persist(updated);
    }

    public synchronized boolean deleteClone(String id) {
        List<ClonedVoice> all = listClones();
        List<ClonedVoice> updated = new ArrayList<>();
        boolean removed = false;
        for (ClonedVoice existing : all) {
            if (existing.id.equals(id)) {
                removed = true;
            } else {
                updated.add(existing);
            }
        }
        if (removed) persist(updated);
        return removed;
    }

    private void persist(List<ClonedVoice> list) {
        try {
            JSONArray arr = new JSONArray();
            for (ClonedVoice cv : list) arr.put(cv.toJson());
            try (FileOutputStream fos = new FileOutputStream(storeFile)) {
                fos.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {}
    }

    private static byte[] readFileBytes(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f)) {
            return readStreamBytes(fis);
        }
    }

    private static byte[] readStreamBytes(InputStream is) throws Exception {
        if (is == null) return new byte[0];
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
        return baos.toByteArray();
    }

    private static String readStreamString(InputStream is) throws Exception {
        return new String(readStreamBytes(is), StandardCharsets.UTF_8);
    }
}
