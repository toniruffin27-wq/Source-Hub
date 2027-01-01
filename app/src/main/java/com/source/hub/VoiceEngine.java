package com.source.hub;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.media.PlaybackParams;
import android.util.Base64;
import java.io.File;
import java.io.FileOutputStream;
import android.media.audiofx.AcousticEchoCanceler;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Full-duplex live voice call engine for Eve & all SourceHub bots:
 * - Zero Google SpeechRecognizer (uses bundled arm64-v8a sherpa-onnx streaming Zipformer via OfflineAsr)
 * - Real AudioRecord + AcousticEchoCanceler + EnergyVad instant barge-in + live mic RMS amplitude metering
 * - Per-bot voice, talking speed (0.75x-1.50x), and language selection
 * - Live Mute toggle synced with LiveCallService foreground notification
 */
public final class VoiceEngine {

    public interface Listener {
        void onState(String state);
        void onPartialTranscript(String partial);
        void onFinalTranscript(String finalText);
        void onBargeIn();
        void onAmplitude(float rmsNormalized);
        void onSpeakingChanged(boolean isSpeaking);
        void onError(String message);
    }

    private final Context ctx;
    private final Listener listener;
    private final OfflineAsr asr = new OfflineAsr();
    private final EnergyVad vad = new EnergyVad();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean speaking = new AtomicBoolean(false);
    private final AtomicBoolean muted = new AtomicBoolean(false);
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;
    private volatile VoiceProsody.VoiceProfile voiceProfile = VoiceProsody.findVoice("Eve");
    private volatile String mode = "Assistant";
    private volatile float speedMultiplier = 1.0f;
    private volatile String languageTag = "en-US";
    private volatile String neuralVoiceId = "";
    private volatile NeuralVoiceLibrary neuralLibrary;
    private final java.util.concurrent.ExecutorService ttsExec = java.util.concurrent.Executors.newSingleThreadExecutor();
    private Thread captureThread;
    private volatile MediaPlayer studioPlayer;
    private final AtomicBoolean studioMeterRunning = new AtomicBoolean(false);
    private volatile Runnable onBargeInCancelHook;
    /** v2.1.4: optional Kokoro / Google Cloud output router (null = Studio Cloud Voices as before). */
    public interface AltOutput { boolean speak(String text, boolean flushFirst); }
    private volatile AltOutput altOutput;
    private final AtomicBoolean altSpeaking = new AtomicBoolean(false);

    public VoiceEngine(Context ctx, Listener listener) {
        this.ctx = ctx.getApplicationContext();
        this.listener = listener;
        initTts();
    }

    private void initTts() {
        tts = new TextToSpeech(ctx, status -> {
            ttsReady = (status == TextToSpeech.SUCCESS);
            if (ttsReady) {
                try { tts.setLanguage(VoiceProsody.localeForTag(languageTag)); } catch (Throwable ignored) {}
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {
                        speaking.set(true);
                        if (listener != null) listener.onSpeakingChanged(true);
                    }
                    @Override public void onDone(String utteranceId) {
                        speaking.set(false);
                        if (listener != null) listener.onSpeakingChanged(false);
                    }
                    @Override public void onError(String utteranceId) {
                        speaking.set(false);
                        if (listener != null) listener.onSpeakingChanged(false);
                    }
                });
            }
        });
    }

    public static String mapToStudioVoice(String botOrVoiceName) {
        if (botOrVoiceName == null) return "coral";
        switch (botOrVoiceName.trim().toLowerCase(Locale.US)) {
            case "ara":
            case "sevz":
            case "shimmer":
                return "shimmer";
            case "rex":
            case "sourcebots":
            case "ash":
                return "ash";
            case "sal":
            case "sage":
                return "sage";
            case "leo":
            case "gsai":
            case "great source ai":
            case "ballad":
                return "ballad";
            case "una":
            case "verse":
                return "verse";
            case "eve":
            case "coral":
            default:
                return "coral";
        }
    }

    public void setAltOutput(AltOutput out) {
        this.altOutput = out;
    }

    /** Starts playback of already-synthesized audio bytes (MP3 or WAV). */
    public void playAudioBytes(byte[] bytes, String ext, Runnable onStart, Runnable onDone) {
        if (bytes == null || bytes.length < 44) {
            if (onDone != null) onDone.run();
            return;
        }
        playStudioAudioBase64(Base64.encodeToString(bytes, Base64.NO_WRAP), onStart, onDone);
    }

    public void setOnBargeInCancelHook(Runnable hook) {
        this.onBargeInCancelHook = hook;
    }

    public String getVoiceName() {
        return voiceProfile != null ? voiceProfile.name : "Eve";
    }

    public float getSpeed() {
        return speedMultiplier;
    }

    public String getLanguageTag() {
        return languageTag;
    }

    public void playStudioAudioBase64(String base64Mp3, Runnable onStart, Runnable onDone) {
        if (base64Mp3 == null || base64Mp3.trim().isEmpty()) {
            if (onDone != null) onDone.run();
            return;
        }
        stopSpeaking();
        ttsExec.submit(() -> {
            File tmp = null;
            try {
                byte[] bytes = Base64.decode(base64Mp3.trim(), Base64.DEFAULT);
                tmp = new File(ctx.getCacheDir(), "studio_turn_" + System.currentTimeMillis() + ".mp3");
                try (FileOutputStream fos = new FileOutputStream(tmp)) {
                    fos.write(bytes);
                }
                final File playedFile = tmp;
                MediaPlayer mp = new MediaPlayer();
                mp.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build());
                mp.setDataSource(playedFile.getAbsolutePath());
                mp.prepare();
                if (Build.VERSION.SDK_INT >= 23) {
                    try {
                        PlaybackParams pp = mp.getPlaybackParams();
                        pp.setSpeed(BotVoiceSettings.clampSpeed(speedMultiplier));
                        mp.setPlaybackParams(pp);
                    } catch (Throwable ignored) {}
                }
                studioPlayer = mp;
                speaking.set(true);
                studioMeterRunning.set(true);
                if (listener != null) listener.onSpeakingChanged(true);
                if (onStart != null) onStart.run();

                mp.setOnCompletionListener(player -> {
                    studioMeterRunning.set(false);
                    speaking.set(false);
                    try { player.release(); } catch (Throwable ignored) {}
                    if (studioPlayer == player) studioPlayer = null;
                    try { playedFile.delete(); } catch (Throwable ignored) {}
                    if (listener != null) {
                        listener.onSpeakingChanged(false);
                        listener.onAmplitude(0f);
                    }
                    if (onDone != null) onDone.run();
                });
                mp.setOnErrorListener((player, what, extra) -> {
                    studioMeterRunning.set(false);
                    speaking.set(false);
                    try { player.release(); } catch (Throwable ignored) {}
                    if (studioPlayer == player) studioPlayer = null;
                    try { playedFile.delete(); } catch (Throwable ignored) {}
                    if (listener != null) {
                        listener.onSpeakingChanged(false);
                        listener.onAmplitude(0f);
                    }
                    if (onDone != null) onDone.run();
                    return true;
                });

                mp.start();
                Thread meterThread = new Thread(() -> {
                    double phase = 0.0;
                    while (studioMeterRunning.get() && speaking.get()) {
                        MediaPlayer cur = studioPlayer;
                        if (cur == null) break;
                        try {
                            if (!cur.isPlaying()) break;
                        } catch (Throwable ignored) { break; }
                        phase += 0.42;
                        float level = (float) (0.42 + 0.30 * Math.abs(Math.sin(phase)) + 0.14 * Math.abs(Math.cos(phase * 1.7)));
                        if (listener != null) listener.onAmplitude(Math.min(0.95f, level));
                        try { Thread.sleep(65); } catch (InterruptedException e) { break; }
                    }
                }, "SourceHub-StudioMeter");
                meterThread.start();
            } catch (Throwable t) {
                studioMeterRunning.set(false);
                speaking.set(false);
                if (tmp != null) { try { tmp.delete(); } catch (Throwable ignored) {} }
                if (listener != null) listener.onSpeakingChanged(false);
                if (onDone != null) onDone.run();
            }
        });
    }

    public void setNeuralLibrary(NeuralVoiceLibrary lib) {
        this.neuralLibrary = lib;
    }

    public void applyBotSettings(BotVoiceSettings.BotConfig cfg) {
        if (cfg == null) return;
        setVoice(cfg.voiceName);
        setSpeed(cfg.speed);
        setLanguageTag(cfg.languageTag);
        this.neuralVoiceId = cfg.neuralVoiceId == null ? "" : cfg.neuralVoiceId;
    }

    public void setVoice(String name) {
        voiceProfile = VoiceProsody.findVoice(name);
    }

    public void setMode(String mode) {
        if (mode != null && !mode.trim().isEmpty()) this.mode = mode.trim();
    }

    public void setSpeed(float speed) {
        this.speedMultiplier = BotVoiceSettings.clampSpeed(speed);
    }

    public void setLanguageTag(String tag) {
        if (tag != null && !tag.trim().isEmpty()) {
            this.languageTag = tag.trim();
            if (ttsReady && tts != null) {
                try { tts.setLanguage(VoiceProsody.localeForTag(this.languageTag)); } catch (Throwable ignored) {}
            }
        }
    }

    public void setMuted(boolean m) {
        muted.set(m);
        if (m && listener != null) {
            listener.onAmplitude(0f);
            listener.onState("Muted (Live Call Active)");
        } else if (!m && running.get() && listener != null) {
            listener.onState("Listening live");
        }
    }

    public boolean isMuted() {
        return muted.get();
    }

    public boolean isRunning() {
        return running.get();
    }

    public boolean isSpeaking() {
        return speaking.get();
    }

    /** v2.1.4: stops current audio only (no barge-in cancel hook), used when a new spoken reply starts. */
    public void stopAudioOnly() {
        studioMeterRunning.set(false);
        speaking.set(false);
        MediaPlayer mp = studioPlayer;
        studioPlayer = null;
        if (mp != null) {
            try { if (mp.isPlaying()) mp.stop(); } catch (Throwable ignored) {}
            try { mp.release(); } catch (Throwable ignored) {}
        }
        if (neuralLibrary != null) neuralLibrary.stopPlayback();
        if (tts != null) {
            try { tts.stop(); } catch (Throwable ignored) {}
        }
    }

    public void stopSpeaking() {
        studioMeterRunning.set(false);
        speaking.set(false);
        Runnable cancelHook = onBargeInCancelHook;
        if (cancelHook != null) {
            try { cancelHook.run(); } catch (Throwable ignored) {}
        }
        MediaPlayer mp = studioPlayer;
        studioPlayer = null;
        if (mp != null) {
            try { if (mp.isPlaying()) mp.stop(); } catch (Throwable ignored) {}
            try { mp.release(); } catch (Throwable ignored) {}
        }
        if (listener != null) listener.onSpeakingChanged(false);
        if (neuralLibrary != null) neuralLibrary.stopPlayback();
        if (tts != null) {
            try { tts.stop(); } catch (Throwable ignored) {}
        }
    }

    public void speakStreamingChunk(String text, boolean flushFirst) {
        if (text == null || text.trim().isEmpty()) return;
        AltOutput alt = altOutput;
        if (alt != null) {
            try {
                if (alt.speak(text.trim(), flushFirst)) return;
            } catch (Throwable ignored) {}
        }
        speakDefaultChunk(text, flushFirst);
    }

    /** Studio / neural-pack / built-in path used before v2.1.4 and as the last fallback. */
    public void speakDefaultChunk(String text, boolean flushFirst) {
        if (text == null || text.trim().isEmpty()) return;
        if (neuralLibrary != null && !neuralVoiceId.isEmpty() && neuralLibrary.isInstalled(neuralVoiceId)) {
            if (flushFirst) neuralLibrary.stopPlayback();
            final String chunk = text.trim();
            final String packId = neuralVoiceId;
            final float spd = speedMultiplier;
            ttsExec.submit(() -> neuralLibrary.speakWithNeuralVoice(packId, chunk, spd,
                    () -> { speaking.set(true); if (listener != null) listener.onSpeakingChanged(true); },
                    () -> { speaking.set(false); if (listener != null) listener.onSpeakingChanged(false); }));
            return;
        }
        if (!ttsReady || tts == null) return;
        Locale lang = "en-US".equals(languageTag) ? VoiceProsody.detectLanguage(text) : VoiceProsody.localeForTag(languageTag);
        try { tts.setLanguage(lang); } catch (Throwable ignored) {}
        float[] pr = VoiceProsody.modulateProsody(voiceProfile, mode, text, speedMultiplier);
        tts.setPitch(pr[0]);
        tts.setSpeechRate(pr[1]);
        Bundle params = new Bundle();
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
        tts.speak(text.trim(), flushFirst ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, params, UUID.randomUUID().toString());
    }

    public void startLiveCall() {
        if (running.getAndSet(true)) return;
        muted.set(false);
        captureThread = new Thread(this::captureLoop, "SourceHub-LiveVoice");
        captureThread.start();
    }

    public void stopLiveCall() {
        running.set(false);
        muted.set(false);
        stopSpeaking();
        if (listener != null) listener.onAmplitude(0f);
    }

    public static float computeNormalizedRms(short[] frame, int len) {
        if (frame == null || len <= 0) return 0f;
        int n = Math.min(frame.length, len);
        double sumSq = 0.0;
        for (int i = 0; i < n; i++) {
            double v = frame[i];
            sumSq += v * v;
        }
        double rms = Math.sqrt(sumSq / n);
        return VoiceMeterView.normalizeRms(rms, false);
    }

    private void captureLoop() {
        if (Build.VERSION.SDK_INT >= 23 && ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            running.set(false);
            if (listener != null) listener.onError("Microphone permission required for live voice.");
            return;
        }
        if (listener != null) listener.onState("Loading offline Zipformer ASR...");
        if (!OfflineAsr.load(ctx)) {
            running.set(false);
            if (listener != null) listener.onError(OfflineAsr.lastError().isEmpty() ? "Offline voice model is not downloaded. Open Settings > Offline Speech & Diagnostics to download it." : OfflineAsr.lastError());
            return;
        }

        int minBuf = AudioRecord.getMinBufferSize(
                AsrPhrases.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int bufBytes = Math.max(minBuf * 2, 6400);
        AudioRecord rec = null;
        AcousticEchoCanceler aec = null;
        try {
            rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    AsrPhrases.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufBytes);
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                running.set(false);
                if (listener != null) listener.onError("AudioRecord initialization failed.");
                return;
            }
            if (AcousticEchoCanceler.isAvailable()) {
                aec = AcousticEchoCanceler.create(rec.getAudioSessionId());
                if (aec != null) aec.setEnabled(true);
            }
            rec.startRecording();
            asr.startUtterance();
            vad.reset();
            if (listener != null) listener.onState("Listening live");

            short[] frame = new short[1600]; // 100ms at 16kHz
            String lastPartial = "";
            while (running.get()) {
                int read = rec.read(frame, 0, frame.length);
                if (read <= 0) continue;

                if (muted.get()) {
                    if (listener != null) listener.onAmplitude(0f);
                    continue;
                }

                float rmsNorm = computeNormalizedRms(frame, read);
                if (listener != null) listener.onAmplitude(rmsNorm);

                long now = System.currentTimeMillis();
                if (speaking.get() && vad.isBargeIn(frame, read)) {
                    stopSpeaking();
                    asr.startUtterance();
                    vad.reset();
                    if (listener != null) {
                        listener.onBargeIn();
                        listener.onState("Barge-in — listening");
                    }
                }

                EnergyVad.TurnState st = vad.feed(frame, read, now);
                String partial = asr.acceptPcm(frame, read);
                if (partial != null && !partial.equals(lastPartial)) {
                    lastPartial = partial;
                    if (listener != null) listener.onPartialTranscript(partial);
                }

                if (st == EnergyVad.TurnState.END_OF_TURN) {
                    String fin = asr.finishUtterance();
                    if (!fin.isEmpty() && listener != null) {
                        listener.onFinalTranscript(fin);
                    }
                    lastPartial = "";
                    asr.startUtterance();
                    vad.reset();
                }
            }
        } catch (Throwable t) {
            if (listener != null) listener.onError("Voice loop error: " + t.getMessage());
        } finally {
            running.set(false);
            if (aec != null) { try { aec.release(); } catch (Throwable ignored) {} }
            if (rec != null) { try { rec.stop(); rec.release(); } catch (Throwable ignored) {} }
            if (listener != null) {
                listener.onAmplitude(0f);
                listener.onState("Voice standby");
            }
        }
    }

    public void shutdown() {
        stopLiveCall();
        ttsExec.shutdownNow();
        if (neuralLibrary != null) neuralLibrary.release();
        if (tts != null) {
            try { tts.shutdown(); } catch (Throwable ignored) {}
        }
    }
}
