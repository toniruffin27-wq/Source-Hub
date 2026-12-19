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
 * High-DPI Apple-roundness + 4K metallic gold UI factory for SourceHub's multi-page native UI.
 */
public final class LuxeUi {
    private LuxeUi() {}

    public static int dp(Context c, float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, c.getResources().getDisplayMetrics()));
    }

    public static GoldTrim cardBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim();
        g.setColor(t.cardBg);
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_CARD_DP));
        g.setStroke(dp(c, StyleTokens.TRIM_DP), t.accentGold);
        return g;
    }

    public static GoldTrim pillBg(Context c, Theme t, boolean active) {
        GoldTrim g = new GoldTrim();
        g.setColor(active ? t.pillActiveBg : t.pillBg);
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_BUTTON_DP));
        g.setStroke(dp(c, StyleTokens.TRIM_DP), t.accentGold);
        return g;
    }

    public static GoldTrim primaryButtonBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim(GradientDrawable.Orientation.TL_BR,
                new int[]{t.userBubbleA, t.userBubbleB});
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_BUTTON_DP));
        g.setStroke(dp(c, StyleTokens.TRIM_DP), t.accentGold);
        return g;
    }

    public static GoldTrim dangerButtonBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim();
        g.setColor(t.dangerBg);
        g.setCornerRadius(dp(c, StyleTokens.RADIUS_BUTTON_DP));
        g.setStroke(dp(c, StyleTokens.TRIM_DP), t.dangerStroke);
        return g;
    }

    public static GoldTrim inputBg(Context c, Theme t) {
        GoldTrim g = new GoldTrim();
        g.setColor(t.fieldBg);
        g.setCornerRadius(dp(c, 16f));
        g.setStroke(dp(c, 1.25f), t.fieldStroke);
        return g;
    }

    public static LinearLayout card(Context c, Theme t) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(cardBg(c, t));
        int p = dp(c, 16);
        box.setPadding(p, p, p, p);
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
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tv.setTypeface(Typeface.SERIF, Typeface.BOLD);
        tv.setPadding(0, 0, 0, dp(c, 6));
        return tv;
    }

    public static TextView subheading(Context c, Theme t, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(t.textPrimary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTypeface(Typeface.SERIF, Typeface.BOLD);
        tv.setPadding(0, dp(c, 4), 0, dp(c, 4));
        return tv;
    }

    public static TextView body(Context c, Theme t, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(t.textSecondary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setLineSpacing(dp(c, 2), 1.05f);
        return tv;
    }

    public static TextView statusPill(Context c, Theme t, String text, int dotColor) {
        TextView tv = new TextView(c);
        tv.setText("●  " + text);
        tv.setTextColor(dotColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        GoldTrim g = new GoldTrim();
        g.exactCorners();
        g.setColor(t.pillBg);
        g.setCornerRadius(dp(c, 999));
        g.setStroke(dp(c, 1.0f), t.accentGold);
        tv.setBackground(g);
        tv.setPadding(dp(c, 12), dp(c, 5), dp(c, 12), dp(c, 5));
        return tv;
    }

    public static Button goldButton(Context c, Theme t, String label, boolean primary, View.OnClickListener onClick) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        b.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        b.setTextColor(primary ? t.textOnAccent : t.textPrimary);
        b.setBackground(primary ? primaryButtonBg(c, t) : pillBg(c, t, false));
        b.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        b.setMinimumHeight(dp(c, 42));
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
        b.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        b.setTextColor(t.dangerText);
        b.setBackground(dangerButtonBg(c, t));
        b.setPadding(dp(c, 14), dp(c, 9), dp(c, 14), dp(c, 9));
        b.setMinimumHeight(dp(c, 40));
        b.setOnClickListener(onClick);
        return b;
    }

    public static EditText field(Context c, Theme t, String hint) {
        EditText et = new EditText(c);
        et.setHint(hint);
        et.setHintTextColor(Color.argb(150, Color.red(t.textSecondary), Color.green(t.textSecondary), Color.blue(t.textSecondary)));
        et.setTextColor(t.textPrimary);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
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
}
