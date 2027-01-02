package com.source.hub;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Apple-grade Executive UI Factory for SourceHub v2.1.0:
 * - Zero blue; v7 velvety matte gold-to-peach palette + 1dp hairline metallic gold borders
 * - Refined sans-serif-medium / sans-serif typography with crisp letter spacing
 * - Subtle matte translucent panels letting the static engraved sacred geometry watermark breathe softly
 */
public final class LuxeUi {
    private static final Typeface SANS_MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface SANS_REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);

    private LuxeUi() {}

    public static int dp(Context c, float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, c.getResources().getDisplayMetrics()));
    }

    public static int translucentSurface(Theme t, int alphaDay, int alphaNight) {
        return t.night
                ? Color.argb(alphaNight, 36, 27, 20)
                : Color.argb(alphaDay, 250, 245, 235);
    }

    public static GoldTrim cardBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim();
        g.setColor(translucentSurface(t, 224, 218));
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_CARD_DP));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.accentGold);
        return g;
    }

    public static GoldTrim topBarBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim();
        g.exactCorners();
        g.setColor(translucentSurface(t, 236, 232));
        g.setCornerRadius(dp(c, 22f));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.accentGold);
        return g;
    }

    public static GoldTrim composerBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim();
        g.exactCorners();
        g.setColor(translucentSurface(t, 242, 236));
        g.setCornerRadius(dp(c, 28f));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.accentGold);
        return g;
    }

    public static GoldTrim userBubbleBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim(GradientDrawable.Orientation.TL_BR,
                new int[]{t.userBubbleA, t.userBubbleB});
        g.exactCorners();
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_BUBBLE_DP));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.goldHighlight);
        return g;
    }

    public static GoldTrim assistantBubbleBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim();
        g.exactCorners();
        g.setColor(translucentSurface(t, 232, 224));
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_BUBBLE_DP));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.accentGold);
        return g;
    }

    public static GoldTrim pillBg(Context c, Theme t, boolean active) {
        GoldTrim g = new GoldTrim();
        g.exactCorners();
        g.setColor(active ? t.pillActiveBg : translucentSurface(t, 215, 210));
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_BUTTON_DP));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.accentGold);
        return g;
    }

    public static GoldTrim circleBg(Context c, Theme t, int fillColor, int strokeColor) {
        GoldTrim g = new GoldTrim();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fillColor);
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), strokeColor);
        return g;
    }

    public static GoldTrim primaryButtonBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim(GradientDrawable.Orientation.TL_BR,
                new int[]{t.userBubbleA, t.userBubbleB});
        g.exactCorners();
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_BUTTON_DP));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.goldHighlight);
        return g;
    }

    public static GoldTrim dangerButtonBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim();
        g.exactCorners();
        g.setColor(t.night ? Color.parseColor("#5C2318") : Color.parseColor("#B53D2A"));
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_BUTTON_DP));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.dangerStroke);
        return g;
    }

    public static GoldTrim inputBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim();
        g.exactCorners();
        g.setColor(translucentSurface(t, 240, 228));
        g.setCornerRadius(dp(c, 14f));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.fieldStroke);
        return g;
    }

    public static LinearLayout card(Context c, Theme t) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(cardBg(c, t));
        int p = dp(c, 18);
        box.setPadding(p, p, p, p);
        box.setElevation(dp(c, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 12);
        box.setLayoutParams(lp);
        return box;
    }

    public static TextView heading(Context c, Theme t, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(t.textPrimary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f);
        tv.setTypeface(SANS_MEDIUM);
        tv.setLetterSpacing(-0.01f);
        tv.setPadding(0, 0, 0, dp(c, 8));
        return tv;
    }

    public static TextView subheading(Context c, Theme t, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(t.textPrimary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tv.setTypeface(SANS_MEDIUM);
        tv.setPadding(0, dp(c, 6), 0, dp(c, 4));
        return tv;
    }

    public static TextView body(Context c, Theme t, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(t.textSecondary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tv.setTypeface(SANS_REGULAR);
        tv.setLineSpacing(dp(c, 2.5f), 1.08f);
        // Free copy: long-press any information text to select and copy it.
        tv.setTextIsSelectable(true);
        return tv;
    }

    /** Small pill action used for Copy and Share on each chat message. */
    public static TextView actionChip(Context c, Theme t, String label, View.OnClickListener onClick) {
        TextView chip = new TextView(c);
        chip.setText(label);
        chip.setTextColor(t.textPrimary);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        chip.setTypeface(SANS_MEDIUM);
        chip.setBackground(pillBg(c, t, false));
        chip.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setOnClickListener(onClick);
        return chip;
    }

    public static TextView statusPill(Context c, Theme t, String text, int dotColor) {
        TextView tv = new TextView(c);
        tv.setText("●  " + text);
        tv.setTextColor(dotColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(SANS_MEDIUM);
        GoldTrim g = new GoldTrim();
        g.exactCorners();
        g.setColor(translucentSurface(t, 224, 214));
        g.setCornerRadius(dp(c, 999));
        g.setStroke(dp(c, StyleTokens.HAIRLINE_DP), t.accentGold);
        tv.setBackground(g);
        tv.setPadding(dp(c, 11), dp(c, 4), dp(c, 11), dp(c, 4));
        return tv;
    }

    public static Button goldButton(Context c, Theme t, String label, boolean primary, View.OnClickListener onClick) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        b.setTypeface(SANS_MEDIUM);
        b.setTextColor(primary ? t.textOnAccent : t.textPrimary);
        b.setBackground(primary ? primaryButtonBg(c, t) : pillBg(c, t, false));
        b.setPadding(dp(c, 14), dp(c, 9), dp(c, 14), dp(c, 9));
        b.setMinimumHeight(dp(c, 40));
        b.setStateListAnimator(null);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setOnClickListener(onClick);
        return b;
    }

    public static Button dangerButton(Context c, Theme t, String label, View.OnClickListener onClick) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        b.setTypeface(SANS_MEDIUM);
        b.setTextColor(Color.WHITE);
        b.setBackground(dangerButtonBg(c, t));
        b.setPadding(dp(c, 14), dp(c, 9), dp(c, 14), dp(c, 9));
        b.setMinimumHeight(dp(c, 40));
        b.setStateListAnimator(null);
        b.setOnClickListener(onClick);
        return b;
    }

    public static TextView iconCircleButton(Context c, Theme t, String symbol, int sizeDp, int fillColor, int textColor, int strokeColor, View.OnClickListener onClick) {
        TextView btn = new TextView(c);
        btn.setText(symbol);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        btn.setTypeface(SANS_MEDIUM);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(circleBg(c, t, fillColor, strokeColor));
        int sz = dp(c, sizeDp);
        btn.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        btn.setOnClickListener(onClick);
        return btn;
    }

    public static EditText field(Context c, Theme t, String hint) {
        EditText et = new EditText(c);
        et.setHint(hint);
        et.setHintTextColor(Color.argb(145, Color.red(t.textSecondary), Color.green(t.textSecondary), Color.blue(t.textSecondary)));
        et.setTextColor(t.textPrimary);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        et.setTypeface(SANS_REGULAR);
        et.setBackground(inputBg(c, t));
        et.setPadding(dp(c, 14), dp(c, 11), dp(c, 14), dp(c, 11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 8);
        et.setLayoutParams(lp);
        return et;
    }

    public static LinearLayout buttonRow(Context c, View... buttons) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(c, 6);
        rlp.bottomMargin = dp(c, 6);
        row.setLayoutParams(rlp);
        for (int i = 0; i < buttons.length; i++) {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) blp.leftMargin = dp(c, 8);
            row.addView(buttons[i], blp);
        }
        return row;
    }

    public static LinearLayout backHeader(Context c, Theme t, String title, View.OnClickListener onBack) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, dp(c, 2), 0, dp(c, 12));

        TextView backBtn = new TextView(c);
        backBtn.setText("‹ Back");
        backBtn.setTextColor(t.accentGold);
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        backBtn.setTypeface(SANS_MEDIUM);
        backBtn.setPadding(dp(c, 12), dp(c, 7), dp(c, 14), dp(c, 7));
        GoldTrim bg = new GoldTrim();
        bg.setColor(translucentSurface(t, 200, 195));
        bg.setCornerRadius(dp(c, 18f));
        bg.setStroke(dp(c, 1), t.accentGold);
        backBtn.setBackground(bg);
        backBtn.setOnClickListener(onBack);

        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.rightMargin = dp(c, 12);
        bar.addView(backBtn, bLp);

        TextView titleTv = new TextView(c);
        titleTv.setText(title);
        titleTv.setTextColor(t.textPrimary);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        titleTv.setTypeface(SANS_MEDIUM);
        titleTv.setLetterSpacing(-0.015f);
        bar.addView(titleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return bar;
    }

    public static LinearLayout settingsRow(Context c, Theme t, String title, String subtitle, String badge, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(cardBg(c, t));
        row.setElevation(dp(c, 1));
        row.setPadding(dp(c, 16), dp(c, 14), dp(c, 14), dp(c, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 8);
        row.setLayoutParams(lp);

        LinearLayout textCol = new LinearLayout(c);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView titleTv = new TextView(c);
        titleTv.setText(title);
        titleTv.setTextColor(t.textPrimary);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        titleTv.setTypeface(SANS_MEDIUM);
        titleTv.setLetterSpacing(-0.01f);
        textCol.addView(titleTv);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subTv = new TextView(c);
            subTv.setText(subtitle);
            subTv.setTextColor(t.textSecondary);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            subTv.setTypeface(SANS_REGULAR);
            subTv.setPadding(0, dp(c, 2), 0, 0);
            textCol.addView(subTv);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (badge != null && !badge.isEmpty()) {
            TextView bTv = new TextView(c);
            bTv.setText(badge);
            bTv.setTextColor(t.accentGold);
            bTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            bTv.setTypeface(SANS_MEDIUM);
            bTv.setPadding(dp(c, 8), 0, dp(c, 6), 0);
            row.addView(bTv);
        }

        TextView chev = new TextView(c);
        chev.setText("›");
        chev.setTextColor(t.accentGold);
        chev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        chev.setTypeface(SANS_REGULAR);
        chev.setPadding(dp(c, 4), 0, dp(c, 2), 0);
        row.addView(chev);

        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(onClick);
        return row;
    }

    public static LinearLayout fileAttachmentCard(Context c, Theme t, BridgeWebClient.FileAttachmentMeta meta,
                                                  View.OnClickListener onPrimary, View.OnClickListener onShare) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(cardBg(c, t));
        card.setElevation(dp(c, 2));
        card.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 8);
        card.setLayoutParams(lp);

        TextView nameTv = new TextView(c);
        nameTv.setText((meta.isApk() ? "📦 " : "📄 ") + meta.filename);
        nameTv.setTextColor(t.textPrimary);
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        nameTv.setTypeface(SANS_MEDIUM);
        card.addView(nameTv);

        TextView infoTv = new TextView(c);
        infoTv.setText(BridgeWebClient.formatFileSize(meta.bytes) + "  •  " + meta.contentType);
        infoTv.setTextColor(t.textSecondary);
        infoTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        infoTv.setPadding(0, dp(c, 2), 0, dp(c, 8));
        card.addView(infoTv);

        Button primary = goldButton(c, t, meta.isApk() ? "Install APK" : "Open File", true, onPrimary);
        Button share = goldButton(c, t, "Share", false, onShare);
        card.addView(buttonRow(c, primary, share));
        return card;
    }

}
