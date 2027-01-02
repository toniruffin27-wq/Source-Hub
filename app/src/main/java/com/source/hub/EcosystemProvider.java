package com.source.hub;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;

import java.security.MessageDigest;
import java.util.Locale;

/**
 * Cert-pinned provider for the GitHub PAT already saved in Source Hub. Other Source apps can link
 * to it without copy/paste. Also protected by com.sourceai.permission.ECOSYSTEM_AUTH.
 */
public class EcosystemProvider extends ContentProvider {
    private static final String SHARED = "74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683";
    private static final String BOTS_OLD = "f449f737e0f64ec420e78c5b722640538e6855b3f8656b5958669f987cefcc18";
    private static final String[] SHARED_PKGS = {
            "com.sourceai.sevz", "com.unfiltered.chat", "com.source.hub", "com.sourcemusic.app"
    };

    @Override public boolean onCreate() { return true; }

    private void verifyCaller() {
        Context ctx = getContext();
        if (ctx == null) throw new SecurityException("No context");
        int uid = Binder.getCallingUid();
        if (uid == android.os.Process.myUid()) return;
        PackageManager pm = ctx.getPackageManager();
        String[] pkgs = pm.getPackagesForUid(uid);
        if (pkgs == null) throw new SecurityException("Unknown caller");
        for (String pkg : pkgs) {
            boolean shared = false;
            for (String p : SHARED_PKGS) if (p.equals(pkg)) shared = true;
            if (!shared && !"com.sourcebots.app".equals(pkg)) continue;
            try {
                if (certMatches(pm, pkg, shared)) return;
            } catch (Throwable ignored) {}
        }
        throw new SecurityException("Caller is not a pinned Source app");
    }

    private static boolean certMatches(PackageManager pm, String pkg, boolean shared) throws Exception {
        Signature[] sig;
        boolean multiple = false;
        if (Build.VERSION.SDK_INT >= 28) {
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
            if (pi.signingInfo == null) return false;
            multiple = pi.signingInfo.hasMultipleSigners();
            sig = multiple ? pi.signingInfo.getApkContentsSigners() : pi.signingInfo.getSigningCertificateHistory();
        } else {
            @SuppressWarnings("deprecation")
            PackageInfo old = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES);
            sig = old.signatures;
        }
        if (sig == null || sig.length == 0) return false;
        if (!multiple) sig = new Signature[]{sig[sig.length - 1]};
        for (Signature s : sig) {
            String hex = hex(s.toByteArray());
            boolean ok = shared ? SHARED.equals(hex) : ("com.sourcebots.app".equals(pkg)
                    && (SHARED.equals(hex) || BOTS_OLD.equals(hex)));
            if (!ok) return false;
        }
        return true;
    }

    private static String hex(byte[] data) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(data);
        StringBuilder b = new StringBuilder();
        for (byte x : d) b.append(String.format(Locale.US, "%02x", x));
        return b.toString();
    }

    private String localToken() {
        Context ctx = getContext();
        if (ctx == null) return "";
        try {
            String t = HubStore.vaultGet(ctx, "github-token");
            if (t != null && !t.trim().isEmpty()) return t.trim();
            VaultStore.VaultEntry e = new VaultStore(HubStore.hubDir(ctx), null).find("secret", "GitHub");
            return e == null ? "" : e.secretValue.trim();
        } catch (Throwable ignored) { return ""; }
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        verifyCaller();
        Bundle out = new Bundle();
        if ("ping".equals(method)) { out.putBoolean("ok", true); return out; }
        if ("githubToken".equals(method)) {
            String t = localToken();
            out.putBoolean("ok", !t.isEmpty());
            if (!t.isEmpty()) out.putString("token", t);
            return out;
        }
        out.putBoolean("ok", false);
        return out;
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        verifyCaller();
        return null;
    }
    @Override public String getType(Uri uri) { return "vnd.android.cursor.dir/vnd.sourcehub.ecosystem"; }
    @Override public Uri insert(Uri uri, ContentValues values) { verifyCaller(); return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { verifyCaller(); return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { verifyCaller(); return 0; }
}
