package com.source.hub;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;

/** Reads the GitHub PAT already saved by another Source app through its cert-pinned provider. */
final class EcosystemTokens {
    private EcosystemTokens() {}

    static String githubTokenFromPeers(Context context) {
        String[] authorities = {"com.unfiltered.chat.ecosystem", "com.sourcebots.app.ecosystem"};
        for (String authority : authorities) {
            try {
                Bundle b = context.getContentResolver().call(
                        Uri.parse("content://" + authority), "githubToken", null, null);
                if (b == null || !b.getBoolean("ok", false)) continue;
                String t = b.getString("token", "");
                if (t != null && !t.trim().isEmpty()) return t.trim();
            } catch (Throwable ignored) {}
        }
        return "";
    }
}
