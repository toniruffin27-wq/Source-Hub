package com.source.hub;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;

/**
 * 4K-sharp metallic gold-trimmed GradientDrawable with Apple-style roundness and inner catch-light.
 */
public class GoldTrim extends GradientDrawable {
    private static final float D = Resources.getSystem().getDisplayMetrics().density;
    private final Paint trim = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint hi = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF r = new RectF();
    private float strokePx;
    private float radiusPx;
    private int strokeColor;
    private boolean exact;
    private Shader shader;
    private int shW, shH;

    public GoldTrim() {
        super();
        init();
    }

    public GoldTrim(Orientation o, int[] colors) {
        super(o, colors);
        init();
    }

    private void init() {
        trim.setStyle(Paint.Style.STROKE);
        hi.setStyle(Paint.Style.STROKE);
        hi.setColor(StyleTokens.HIGHLIGHT);
    }

    public GoldTrim exactCorners() {
        exact = true;
        return this;
    }

    @Override
    public void setCornerRadius(float radius) {
        float px = exact || radius <= 0 ? radius : Math.max(radius, StyleTokens.radius(radius / D) * D);
        radiusPx = px;
        super.setCornerRadius(px);
    }

    @Override
    public void setStroke(int width, int color) {
        float reqDp = width <= 0 ? 0 : (width <= 1 ? 0.5f : width / D);
        strokePx = StyleTokens.trimDp(reqDp) * D;
        if (width > 0 && width <= 1) strokePx = Math.max(1f, StyleTokens.HAIRLINE_DP * D);
        strokeColor = color;
        shader = null;
        invalidateSelf();
    }

    @Override
    public void setStroke(int width, ColorStateList colors) {
        setStroke(width, colors == null ? 0 : colors.getDefaultColor());
    }

    @Override
    public void draw(Canvas c) {
        super.draw(c);
        if (strokePx <= 0 || ((strokeColor >>> 24) == 0)) return;
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        float h = strokePx / 2f;
        r.set(b.left + h, b.top + h, b.right - h, b.bottom - h);
        boolean oval = getShape() == OVAL;
        float rad = Math.max(0f, Math.min(radiusPx - h, Math.min(r.width(), r.height()) / 2f));
        trim.setStrokeWidth(strokePx);
        if (StyleTokens.isDanger(strokeColor)) {
            trim.setShader(null);
            trim.setColor(strokeColor);
        } else {
            if (shader == null || shW != b.width() || shH != b.height()) {
                shader = new LinearGradient(
                        b.left, b.top, b.left + b.width() * 0.4f, b.bottom,
                        StyleTokens.GOLD_STOPS, StyleTokens.GOLD_POSITIONS, Shader.TileMode.CLAMP);
                shW = b.width();
                shH = b.height();
            }
            trim.setShader(shader);
            trim.setColor(0xFFFFFFFF);
            trim.setAlpha(Math.round(255 * (getAlpha() / 255f)));
        }
        if (oval) c.drawOval(r, trim);
        else c.drawRoundRect(r, rad, rad, trim);

        float hw = Math.max(1f, StyleTokens.HIGHLIGHT_DP * D);
        if (strokePx >= 1.1f * D && !StyleTokens.isDanger(strokeColor)) {
            hi.setStrokeWidth(hw);
            r.inset(strokePx * 0.72f, strokePx * 0.72f);
            float hrad = Math.max(0f, rad - strokePx * 0.72f);
            if (oval) c.drawOval(r, hi);
            else c.drawRoundRect(r, hrad, hrad, hi);
        }
    }
}
