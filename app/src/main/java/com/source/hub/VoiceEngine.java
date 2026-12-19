package com.source.hub;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Full-duplex live voice call engine for Eve:
 * - Zero Google SpeechRecognizer (uses bundled arm64-v8a sherpa-onnx streaming Zipformer via OfflineAsr)
 * - Real AudioRecord + AcousticEchoCanceler + EnergyVad instant barge-in
 * - Natural pause handling (700ms soft / 1200ms end-of-turn)
 * - Sentence-by-sentence streaming TTS with dynamic prosody & automatic language switching
 */
public final class VoiceEngine {

    public interface Listener {
        void onState(String state);
        void onPartialTranscript(String partial);
        void onFinalTranscript(String finalText);
        void onBargeIn();
        void onError(String message);
    }

    private final Context ctx;
    private final Listener listener;
    private final OfflineAsr asr = new OfflineAsr();
    private final EnergyVad vad = new EnergyVad();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean speaking = new AtomicBoolean(false);
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;
    private volatile VoiceProsody.VoiceProfile voiceProfile = VoiceProsody.findVoice("Eve");
    private volatile String mode = "Assistant";
    private Thread captureThread;

    public VoiceEngine(Context ctx, Listener listener) {
        this.ctx = ctx.getApplicationContext();
        this.listener = listener;
        initTts();
    }

    private void initTts() {
        tts = new TextToSpeech(ctx, status -> {
            ttsReady = (status == TextToSpeech.SUCCESS);
            if (ttsReady) {
                tts.setLanguage(Locale.US);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) { speaking.set(true); }
                    @Override public void onDone(String utteranceId) { speaking.set(false); }
                    @Override public void onError(String utteranceId) { speaking.set(false); }
                });
            }
        });
    }

    public void setVoice(String name) {
        voiceProfile = VoiceProsody.findVoice(name);
    }

    public void setMode(String mode) {
        if (mode != null && !mode.trim().isEmpty()) this.mode = mode.trim();
    }

    public boolean isRunning() {
        return running.get();
    }

    public void stopSpeaking() {
        speaking.set(false);
        if (tts != null) {
            try { tts.stop(); } catch (Throwable ignored) {}
        }
    }

    public void speakStreamingChunk(String text, boolean flushFirst) {
        if (!ttsReady || tts == null || text == null || text.trim().isEmpty()) return;
        Locale lang = VoiceProsody.detectLanguage(text);
        try { tts.setLanguage(lang); } catch (Throwable ignored) {}
        float[] pr = VoiceProsody.modulateProsody(voiceProfile, mode, text);
        tts.setPitch(pr[0]);
        tts.setSpeechRate(pr[1]);
        Bundle params = new Bundle();
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
        tts.speak(text.trim(), flushFirst ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, params, UUID.randomUUID().toString());
    }

    public void startLiveCall() {
        if (running.getAndSet(true)) return;
        captureThread = new Thread(this::captureLoop, "SourceHub-LiveVoice");
        captureThread.start();
    }

    public void stopLiveCall() {
        running.set(false);
        stopSpeaking();
    }

    private void captureLoop() {
        if (Build.VERSION.SDK_INT >= 23 && ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            running.set(false);
            listener.onError("Microphone permission required for live voice.");
            return;
        }
        listener.onState("Loading offline Zipformer ASR...");
        if (!OfflineAsr.load(ctx)) {
            running.set(false);
            listener.onError("Offline ASR not ready: " + OfflineAsr.lastError());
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
                listener.onError("AudioRecord initialization failed.");
                return;
            }
            if (AcousticEchoCanceler.isAvailable()) {
                aec = AcousticEchoCanceler.create(rec.getAudioSessionId());
                if (aec != null) aec.setEnabled(true);
            }
            rec.startRecording();
            asr.startUtterance();
            vad.reset();
            listener.onState("Listening live (Zero-Tap • Offline Zipformer • AEC Barge-In)");

            short[] frame = new short[1600]; // 100ms at 16kHz
            String lastPartial = "";
            while (running.get()) {
                int read = rec.read(frame, 0, frame.length);
                if (read <= 0) continue;
                long now = System.currentTimeMillis();

                if (speaking.get() && vad.isBargeIn(frame, read)) {
                    stopSpeaking();
                    asr.startUtterance();
                    vad.reset();
                    listener.onBargeIn();
                    listener.onState("Barge-in detected — listening...");
                }

                EnergyVad.TurnState st = vad.feed(frame, read, now);
                String partial = asr.acceptPcm(frame, read);
                if (partial != null && !partial.equals(lastPartial)) {
                    lastPartial = partial;
                    listener.onPartialTranscript(partial);
                }

                if (st == EnergyVad.TurnState.END_OF_TURN) {
                    String fin = asr.finishUtterance();
                    if (!fin.isEmpty()) {
                        listener.onFinalTranscript(fin);
                    }
                    lastPartial = "";
                    asr.startUtterance();
                    vad.reset();
                }
            }
        } catch (Throwable t) {
            listener.onError("Voice loop error: " + t.getMessage());
        } finally {
            running.set(false);
            if (aec != null) { try { aec.release(); } catch (Throwable ignored) {} }
            if (rec != null) { try { rec.stop(); rec.release(); } catch (Throwable ignored) {} }
            listener.onState("Voice standby");
        }
    }

    public void shutdown() {
        stopLiveCall();
        if (tts != null) {
            try { tts.shutdown(); } catch (Throwable ignored) {}
        }
    }
}
