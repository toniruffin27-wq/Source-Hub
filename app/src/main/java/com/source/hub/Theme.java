package com.source.hub;

import android.graphics.Color;

/**
 * SourceHub v2.0.0 Final Approved V7 Visual Theme (ZERO BLUE — Velvety Matte Gold to Dark Matte Peach):
 * - 0.00: #D6B874 (velvety matte gold at top)
 * - 0.22: #DFC68E (warm matte champagne-gold)
 * - 0.42: #E7BF9C (light matte peach)
 * - 0.62: #DC9E74 (medium matte peach)
 * - 0.82: #C97B50 (deep warm matte peach)
 * - 1.00: #AE5B35 (rich dark matte peach at bottom)
 * - Engraved fine-line metallic gold: #7D5512 (deep), #A47620 (main), #E2BE62 (bright highlight).
 */
public final class Theme {
    public static final boolean ZERO_BLUE_V7 = true;
    public static final String[] V7_STOPS_HEX = {
            "#D6B874", "#DFC68E", "#E7BF9C", "#DC9E74", "#C97B50", "#AE5B35"
    };
    public static final String GOLD_DEEP_HEX = "#7D5512";
    public static final String GOLD_MAIN_HEX = "#A47620";
    public static final String GOLD_HIGHLIGHT_HEX = "#E2BE62";

    public final boolean night;
    public final int[] skyColors;
    public final float[] skyPositions;
    public final int hazeA, hazeB, shimmerTint, goldDeep, goldMain, goldHighlight;
    public final int headerBg, railBg, railStroke, cardBg, cardBgAlt, fieldBg, fieldStroke;
    public final int textPrimary, textSecondary, textOnAccent, accentGold, accentPeach;
    public final int pillBg, pillActiveBg, pillActiveText, dangerBg, dangerStroke, dangerText;
    public final int statusGreen, statusAmber, statusRed, statusBar;
    public final int userBubbleA, userBubbleB, assistantBubbleA, assistantBubbleB;

    private Theme(boolean night) {
        this.night = night;
        this.goldDeep = c(GOLD_DEEP_HEX);
        this.goldMain = c(GOLD_MAIN_HEX);
        this.goldHighlight = c(GOLD_HIGHLIGHT_HEX);
        if (!night) {
            skyColors = new int[]{
                    c("#D6B874"), c("#DFC68E"), c("#E7BF9C"), c("#DC9E74"), c("#C97B50"), c("#AE5B35")
            };
            skyPositions = new float[]{0.00f, 0.22f, 0.42f, 0.62f, 0.82f, 1.00f};
            hazeA = Color.argb(34, 226, 190, 98);
            hazeB = Color.argb(38, 174, 91, 53);
            shimmerTint = Color.argb(32, 223, 198, 142);
            headerBg = c("#F0F8F1E3");
            railBg = c("#F2F7EFE0");
            railStroke = c("#A47620");
            cardBg = c("#EEF8F2E6");
            cardBgAlt = c("#E8EFE1C6");
            fieldBg = c("#FAFBF7EE");
            fieldStroke = c("#A47620");
            textPrimary = c("#26190C");
            textSecondary = c("#5A4228");
            textOnAccent = Color.WHITE;
            accentGold = c("#A47620");
            accentPeach = c("#C97B50");
            pillBg = c("#F4F8F2E6");
            pillActiveBg = c("#A47620");
            pillActiveText = Color.WHITE;
            dangerBg = c("#FCEEE8");
            dangerStroke = c("#A83824");
            dangerText = c("#7C1F10");
            statusGreen = c("#1E7A46");
            statusAmber = c("#9E6210");
            statusRed = c("#A82C22");
            statusBar = c("#D6B874");
            userBubbleA = c("#A47620");
            userBubbleB = c("#7D5512");
            assistantBubbleA = c("#F7F8F2E6");
            assistantBubbleB = c("#EFE5D2");
        } else {
            // Nocturnal velvety espresso-gold to deep terracotta-peach (ZERO blue)
            skyColors = new int[]{
                    c("#2A2116"), c("#3A2C1B"), c("#4E3524"), c("#693E28"), c("#874A2D"), c("#AE5B35")
            };
            skyPositions = new float[]{0.00f, 0.22f, 0.44f, 0.65f, 0.84f, 1.00f};
            hazeA = Color.argb(34, 226, 190, 98);
            hazeB = Color.argb(40, 174, 91, 53);
            shimmerTint = Color.argb(32, 164, 118, 32);
            headerBg = c("#E4261D14");
            railBg = c("#E8231A12");
            railStroke = c("#E2BE62");
            cardBg = c("#DE2D2218");
            cardBgAlt = c("#D8392A1D");
            fieldBg = c("#E835271B");
            fieldStroke = c("#E2BE62");
            textPrimary = c("#F8F1E3");
            textSecondary = c("#E0CFAF");
            textOnAccent = c("#1E150B");
            accentGold = c("#E2BE62");
            accentPeach = c("#DC9E74");
            pillBg = c("#DA382A1D");
            pillActiveBg = c("#E2BE62");
            pillActiveText = c("#1E150B");
            dangerBg = c("#4A1E1B");
            dangerStroke = c("#E06652");
            dangerText = c("#FFDAD4");
            statusGreen = c("#4CD986");
            statusAmber = c("#E2BE62");
            statusRed = c("#FF7A6B");
            statusBar = c("#2A2116");
            userBubbleA = c("#E2BE62");
            userBubbleB = c("#A47620");
            assistantBubbleA = c("#E233261A");
            assistantBubbleB = c("#DA2A1F15");
        }
    }

    public static Theme of(boolean night) {
        return new Theme(night);
    }

    public static int c(String hex) {
        return Color.parseColor(hex);
    }
}
