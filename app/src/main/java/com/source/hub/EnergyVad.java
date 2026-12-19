package com.source.hub;

/**
 * Pure-Java Energy VAD + Instant Barge-In & Natural Pause Detector (700ms soft pause / 1200ms end-of-turn).
 */
public final class EnergyVad {
    public static final int SOFT_PAUSE_MS = 700;
    public static final int END_OF_TURN_MS = 1200;
    public static final double SPEECH_RMS_THRESHOLD = 0.018;
    public static final double BARGE_IN_RMS_THRESHOLD = 0.032;

    private boolean speaking = false;
    private long lastSpeechMs = 0L;

    public static double rms(short[] pcm, int len) {
        if (pcm == null || len <= 0) return 0.0;
        int n = Math.min(len, pcm.length);
        double sum = 0.0;
        for (int i = 0; i < n; i++) {
            double v = pcm[i] / 32768.0;
            sum += v * v;
        }
        return Math.sqrt(sum / n);
    }

    public boolean isBargeIn(short[] pcm, int len) {
        return rms(pcm, len) >= BARGE_IN_RMS_THRESHOLD;
    }

    public enum TurnState { SILENCE, SPEAKING, SOFT_PAUSE, END_OF_TURN }

    public TurnState feed(short[] pcm, int len, long nowMs) {
        double level = rms(pcm, len);
        if (level >= SPEECH_RMS_THRESHOLD) {
            speaking = true;
            lastSpeechMs = nowMs;
            return TurnState.SPEAKING;
        }
        if (!speaking) return TurnState.SILENCE;
        long silence = nowMs - lastSpeechMs;
        if (silence >= END_OF_TURN_MS) {
            speaking = false;
            return TurnState.END_OF_TURN;
        }
        if (silence >= SOFT_PAUSE_MS) {
            return TurnState.SOFT_PAUSE;
        }
        return TurnState.SPEAKING;
    }

    public void reset() {
        speaking = false;
        lastSpeechMs = 0L;
    }
}
