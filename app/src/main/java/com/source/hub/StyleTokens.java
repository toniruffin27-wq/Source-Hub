package com.source.hub;

/**
 * V7 Engraved Metallic Gold (#7D5512 / #A47620 / #E2BE62) & Apple-style roundness tokens for Tab S11.
 */
public final class StyleTokens {
    private StyleTokens() {}

    public static final int[] GOLD_STOPS = {
            0xFFE2BE62, 0xFFA47620, 0xFF7D5512, 0xFFE2BE62
    };
    public static final float[] GOLD_POSITIONS = {0f, 0.36f, 0.72f, 1f};
    public static final int HIGHLIGHT = 0x66E2BE62;
    public static final float RADIUS_CARD_DP = 20f;
    public static final float RADIUS_BUTTON_DP = 22f;
    public static final float RADIUS_PILL_DP = 999f;
    public static final float TRIM_DP = 1.4f;
    public static final float HAIRLINE_DP = 1.0f;
    public static final float HIGHLIGHT_DP = 0.75f;

    public static float radius(float reqDp) {
        return Math.max(16f, reqDp);
    }

    public static float trimDp(float reqDp) {
        if (reqDp <= 0f) return 0f;
        return Math.max(HAIRLINE_DP, Math.min(2.0f, reqDp));
    }

    public static boolean isDanger(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return r > 170 && g < 100 && b < 90;
    }
}
