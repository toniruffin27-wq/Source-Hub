package com.source.hub;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/**
 * Final Approved V7 Wallpaper (ZERO BLUE, CRISP STATIC FINE-LINE ENGRAVED GOLD SACRED GEOMETRY):
 * - Velvety matte gold (#D6B874 -> #DFC68E) -> light-to-dark matte peach (#E7BF9C -> #DC9E74 -> #C97B50 -> #AE5B35).
 * - Crisp static fine-line engraved metallic gold (#7D5512 / #A47620 / #E2BE62) sacred geometry on every page:
 *   Sri Yantra centerpiece (9 interlocking triangles + 16/8-petal lotus + Bindu),
 *   19-circle Flower of Life, Metatron's Cube, 3D Star Tetrahedron (Merkaba),
 *   3D Icosahedron, and Seed of Life (static, zero rotation).
 */
public final class Backdrop extends View {
    public static final boolean HAS_STATIC_ENGRAVED_GEOMETRY = true;

    private Theme theme;
    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint goldMain = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint goldFine = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint goldHi = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Path triPath = new Path();
    private Shader skyShader, goldShader;
    private int lastW, lastH;

    public Backdrop(Context context, Theme theme) {
        super(context);
        this.theme = theme;
        goldMain.setStyle(Paint.Style.STROKE);
        goldMain.setStrokeWidth(1.55f);
        goldFine.setStyle(Paint.Style.STROKE);
        goldFine.setStrokeWidth(0.95f);
        goldHi.setStyle(Paint.Style.STROKE);
        goldHi.setStrokeWidth(0.85f);
    }

    public void setTheme(Theme t) {
        this.theme = t;
        lastW = 0;
        lastH = 0;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (w != lastW || h != lastH || skyShader == null) {
            lastW = w;
            lastH = h;
            skyShader = new LinearGradient(0, 0, 0, h,
                    theme.skyColors, theme.skyPositions, Shader.TileMode.CLAMP);
            goldShader = new LinearGradient(0, 0, 0, h,
                    new int[]{theme.goldDeep, theme.goldMain, theme.goldHighlight},
                    new float[]{0f, 0.50f, 1f}, Shader.TileMode.CLAMP);
            goldMain.setShader(goldShader);
            goldFine.setShader(goldShader);
            goldHi.setColor(theme.goldHighlight);
        }

        skyPaint.setShader(skyShader);
        canvas.drawRect(0, 0, w, h, skyPaint);

        goldMain.setAlpha(theme.night ? 105 : 96);
        goldFine.setAlpha(theme.night ? 78 : 70);
        goldHi.setAlpha(theme.night ? 64 : 52);

        float minDim = Math.min(w, h);
        // 1. Centerpiece Sri Yantra (9 interlocking triangles + 16/8-petal lotus + Bindu)
        drawSriYantra(canvas, w * 0.58f, h * 0.48f, minDim * 0.24f);
        // 2. 19-Circle Flower of Life (upper-left)
        drawFlowerOfLife19(canvas, w * 0.18f, h * 0.22f, minDim * 0.14f);
        // 3. Metatron's Cube (upper-right)
        drawMetatronsCube(canvas, w * 0.86f, h * 0.20f, minDim * 0.13f);
        // 4. 3D Star Tetrahedron / Merkaba (lower-left)
        drawStarTetrahedron(canvas, w * 0.20f, h * 0.80f, minDim * 0.14f);
        // 5. 3D Icosahedron (lower-right)
        drawIcosahedron(canvas, w * 0.85f, h * 0.80f, minDim * 0.13f);
        // 6. Seed of Life (lower-center accent)
        drawSeedOfLife(canvas, w * 0.52f, h * 0.86f, minDim * 0.08f);
    }

    private void drawSriYantra(Canvas canvas, float cx, float cy, float r) {
        canvas.drawCircle(cx, cy, r, goldMain);
        canvas.drawCircle(cx, cy, r * 0.88f, goldFine);
        canvas.drawCircle(cx, cy, r * 0.76f, goldFine);
        // 16-petal outer lotus & 8-petal inner lotus rings
        for (int i = 0; i < 16; i++) {
            double a = Math.toRadians(i * 22.5);
            canvas.drawLine(cx + (float) (Math.cos(a) * r * 0.88f), cy + (float) (Math.sin(a) * r * 0.88f),
                    cx + (float) (Math.cos(a) * r), cy + (float) (Math.sin(a) * r), goldFine);
        }
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45.0);
            canvas.drawLine(cx + (float) (Math.cos(a) * r * 0.76f), cy + (float) (Math.sin(a) * r * 0.76f),
                    cx + (float) (Math.cos(a) * r * 0.88f), cy + (float) (Math.sin(a) * r * 0.88f), goldHi);
        }
        // 4 upward + 5 downward interlocking triangles (9 total)
        for (float sc : new float[]{0.74f, 0.58f, 0.42f, 0.25f}) {
            drawEquilateralTriangle(canvas, cx, cy, r * sc, true, goldMain);
        }
        for (float sc : new float[]{0.72f, 0.56f, 0.40f, 0.27f, 0.14f}) {
            drawEquilateralTriangle(canvas, cx, cy, r * sc, false, goldFine);
        }
        canvas.drawCircle(cx, cy, Math.max(2.5f, r * 0.025f), goldMain);
    }

    private void drawFlowerOfLife19(Canvas canvas, float cx, float cy, float r) {
        float cr = r * 0.30f;
        canvas.drawCircle(cx, cy, r, goldFine);
        canvas.drawCircle(cx, cy, cr, goldMain);
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(i * 60.0);
            canvas.drawCircle(cx + (float) (Math.cos(a) * cr), cy + (float) (Math.sin(a) * cr), cr, goldFine);
        }
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(i * 30.0);
            float dist = (i % 2 == 0) ? (cr * 2.0f) : (cr * 1.732f);
            canvas.drawCircle(cx + (float) (Math.cos(a) * dist), cy + (float) (Math.sin(a) * dist), cr, goldFine);
        }
    }

    private void drawSeedOfLife(Canvas canvas, float cx, float cy, float r) {
        float cr = r * 0.48f;
        canvas.drawCircle(cx, cy, r, goldHi);
        canvas.drawCircle(cx, cy, cr, goldMain);
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(i * 60.0);
            canvas.drawCircle(cx + (float) (Math.cos(a) * cr), cy + (float) (Math.sin(a) * cr), cr, goldFine);
        }
    }

    private void drawMetatronsCube(Canvas canvas, float cx, float cy, float r) {
        float[] px = new float[13];
        float[] py = new float[13];
        px[0] = cx; py[0] = cy;
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(i * 60.0 - 90.0);
            px[1 + i] = cx + (float) (Math.cos(a) * r * 0.48f);
            py[1 + i] = cy + (float) (Math.sin(a) * r * 0.48f);
            px[7 + i] = cx + (float) (Math.cos(a) * r * 0.96f);
            py[7 + i] = cy + (float) (Math.sin(a) * r * 0.96f);
        }
        for (int i = 0; i < 13; i++) {
            canvas.drawCircle(px[i], py[i], r * 0.14f, goldFine);
        }
        for (int i = 0; i < 6; i++) {
            int n = (i + 1) % 6;
            canvas.drawLine(px[7 + i], py[7 + i], px[7 + n], py[7 + n], goldMain);
            canvas.drawLine(px[1 + i], py[1 + i], px[1 + n], py[1 + n], goldFine);
            canvas.drawLine(px[7 + i], py[7 + i], px[7 + (i + 2) % 6], py[7 + (i + 2) % 6], goldFine);
            canvas.drawLine(px[7 + i], py[7 + i], px[0], py[0], goldFine);
        }
    }

    private void drawStarTetrahedron(Canvas canvas, float cx, float cy, float r) {
        drawEquilateralTriangle(canvas, cx, cy, r, true, goldMain);
        drawEquilateralTriangle(canvas, cx, cy, r, false, goldMain);
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(-90 + i * 120);
            canvas.drawLine(cx, cy, cx + (float) (Math.cos(a) * r), cy + (float) (Math.sin(a) * r), goldFine);
            double b = Math.toRadians(90 + i * 120);
            canvas.drawLine(cx, cy, cx + (float) (Math.cos(b) * r), cy + (float) (Math.sin(b) * r), goldHi);
        }
        canvas.drawCircle(cx, cy, r * 0.50f, goldFine);
    }

    private void drawIcosahedron(Canvas canvas, float cx, float cy, float r) {
        float[] ox = new float[6], oy = new float[6], ix = new float[6], iy = new float[6];
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(i * 60.0 - 90.0);
            ox[i] = cx + (float) (Math.cos(a) * r);
            oy[i] = cy + (float) (Math.sin(a) * r);
            ix[i] = cx + (float) (Math.cos(a + Math.PI / 6.0) * r * 0.52f);
            iy[i] = cy + (float) (Math.sin(a + Math.PI / 6.0) * r * 0.52f);
        }
        for (int i = 0; i < 6; i++) {
            int n = (i + 1) % 6;
            canvas.drawLine(ox[i], oy[i], ox[n], oy[n], goldMain);
            canvas.drawLine(ix[i], iy[i], ix[n], iy[n], goldFine);
            canvas.drawLine(ox[i], oy[i], ix[i], iy[i], goldFine);
            canvas.drawLine(ox[i], oy[i], ix[(i + 5) % 6], iy[(i + 5) % 6], goldHi);
        }
        drawEquilateralTriangle(canvas, cx, cy, r * 0.52f, true, goldMain);
    }

    private void drawEquilateralTriangle(Canvas canvas, float cx, float cy, float r, boolean up, Paint p) {
        triPath.reset();
        float startDeg = up ? -90f : 90f;
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(startDeg + i * 120f);
            float x = cx + (float) (Math.cos(a) * r);
            float y = cy + (float) (Math.sin(a) * r);
            if (i == 0) triPath.moveTo(x, y);
            else triPath.lineTo(x, y);
        }
        triPath.close();
        canvas.drawPath(triPath, p);
    }
}
