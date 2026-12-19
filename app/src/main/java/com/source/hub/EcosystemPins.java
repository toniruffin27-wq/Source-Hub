package com.source.hub;

import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Source ecosystem signing-certificate pins.
 * Trusts shared ecosystem key (74e8ddb4...0683) across SourceHub, SEVZ, Great Source AI, and SourceBots,
 * plus legacy SourceBots key (f449f737...cc18).
 */
public final class EcosystemPins {
    private EcosystemPins() {}

    public static final String CERT_SHARED = "74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683";
    public static final String CERT_SOURCEBOTS = "f449f737e0f64ec420e78c5b722640538e6855b3f8656b5958669f987cefcc18";

    public static final String SOURCEHUB = "com.source.hub";
    public static final String SEVZ = "com.sourceai.sevz";
    public static final String GSAI = "com.unfiltered.chat";
    public static final String SOURCEBOTS = "com.sourcebots.app";

    public static final Map<String, String> PINNED;
    static {
        Map<String, String> m = new HashMap<>();
        m.put(SOURCEHUB, CERT_SHARED);
        m.put(SEVZ, CERT_SHARED);
        m.put(GSAI, CERT_SHARED);
        m.put(SOURCEBOTS, CERT_SOURCEBOTS);
        PINNED = Collections.unmodifiableMap(m);
    }

    public static boolean pinned(String pkg, String sha256Hex) {
        if (pkg == null || sha256Hex == null) return false;
        String got = sha256Hex.toLowerCase(Locale.US).replace(":", "");
        String want = PINNED.get(pkg);
        if (want != null && want.equals(got)) return true;
        return SOURCEBOTS.equals(pkg) && CERT_SHARED.equals(got);
    }

    public static String sha256Hex(byte[] der) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(der);
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format(Locale.US, "%02x", x));
            return b.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
