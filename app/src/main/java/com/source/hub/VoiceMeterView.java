package com.source.hub;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Real-Time Vibrating Executive Voice Meter:
 * Renders 7 crisp vertical metallic-gold equalizer bars (#7D5512 / #A47620 / #E2BE62)
 * driven smoothly by live microphone RMS amplitude (or gentle TTS playback pulse; flat/dimmed when muted).
 */
public final class VoiceMeterView extends View {
    public static final int BAR_COUNT = 7;

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private float targetLevel = 0f;
    private float smoothedLevel = 0f;
    private float phase = 0f;
    private boolean muted = false;
    private boolean speaking = false;
    private boolean activeCall = false;
    private Shader goldShader;
    private int shaderH = -1;

    private final Runnable animator = new Runnable() {
        @Override
        public void run() {
            if (!activeCall && smoothedLevel < 0.01f && !speaking) return;
            float goal = muted ? 0f : (speaking ? Math.max(targetLevel, 0.38f + 0.16f * (float) Math.sin(phase * 1.8)) : targetLevel);
            // Smooth spring/lerp decay
            float alpha = goal > smoothedLevel ? 0.45f : 0.22f;
            smoothedLevel += (goal - smoothedLevel) * alpha;
            if (smoothedLevel < 0.005f) smoothedLevel = 0f;
            phase += 0.32f;
            invalidate();
            if (activeCall || speaking || smoothedLevel > 0.01f) {
                postDelayed(this, 33L);
            }
        }
    };

    public VoiceMeterView(Context ctx) {
        super(ctx);
        barPaint.setStyle(Paint.Style.FILL);
    }

    public void setCallActive(boolean active) {
        this.activeCall = active;
        removeCallbacks(animator);
        if (active) {
            post(animator);
        } else {
            targetLevel = 0f;
            speaking = false;
            smoothedLevel = 0f;
            invalidate();
        }
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
        if (muted) {
            targetLevel = 0f;
            smoothedLevel = 0f;
        }
        invalidate();
    }

    public void setSpeaking(boolean speaking) {
        this.speaking = speaking;
        if (speaking && activeCall) {
            removeCallbacks(animator);
            post(animator);
        }
    }

    public void updateAmplitude(float rmsNormalized) {
        this.targetLevel = muted ? 0f : Math.max(0f, Math.min(1f, rmsNormalized));
        if (!activeCall && this.targetLevel > 0.01f) {
            activeCall = true;
            removeCallbacks(animator);
            post(animator);
        }
    }

    /**
     * Pure-Java RMS normalization helper (0.0 to 1.0), returning 0 when muted.
     */
    public static float normalizeRms(double rawRms, boolean muted) {
        if (muted || rawRms <= 120.0 || Double.isNaN(rawRms)) return 0f;
        double scaled = (rawRms - 120.0) / 3600.0;
        return (float) Math.max(0.0, Math.min(1.0, Math.pow(scaled, 0.72)));
    }

    /**
     * Pure-Java bar height computation for smooth, symmetric executive equalizer bars (0.14 to 1.0).
     */
    public static float[] computeBarHeights(float smoothedLevel, float phase, int barCount, boolean muted) {
        int n = Math.max(1, barCount);
        float[] heights = new float[n];
        if (muted) {
            for (int i = 0; i < n; i++) heights[i] = 0.14f;
            return heights;
        }
        float lvl = Math.max(0f, Math.min(1f, smoothedLevel));
        float mid = (n - 1) / 2f;
        for (int i = 0; i < n; i++) {
            float dist = Math.abs(i - mid) / Math.max(1f, mid);
            float envelope = 1.0f - (dist * 0.42f);
            float wave = 0.78f + 0.22f * (float) Math.sin(phase + i * 0.95f);
            float h = 0.16f + (lvl * envelope * wave * 0.84f);
            heights[i] = Math.max(0.14f, Math.min(1.0f, h));
        }
        return heights;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (goldShader == null || shaderH != h) {
            goldShader = new LinearGradient(0, 0, 0, h,
                    new int[]{0xFFE2BE62, 0xFFA47620, 0xFF7D5512},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            shaderH = h;
        }
        barPaint.setShader(goldShader);
        barPaint.setAlpha(muted ? 90 : (activeCall ? 245 : 140));

        float[] heights = computeBarHeights(smoothedLevel, phase, BAR_COUNT, muted);
        float gap = Math.max(2f, w * 0.065f);
        float totalGap = gap * (BAR_COUNT - 1);
        float barW = Math.max(2.5f, (w - totalGap) / BAR_COUNT);
        float radius = barW / 2f;

        for (int i = 0; i < BAR_COUNT; i++) {
            float barH = Math.max(barW, h * heights[i]);
            float left = i * (barW + gap);
            float top = (h - barH) / 2f;
            barRect.set(left, top, left + barW, top + barH);
            canvas.drawRoundRect(barRect, radius, radius, barPaint);
        }
    }
}
