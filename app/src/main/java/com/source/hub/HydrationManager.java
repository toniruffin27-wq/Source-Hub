package com.source.hub;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Verifies the on-device sherpa-onnx streaming Zipformer model in app-private storage.
 * v2.3.0: the model comes from the on-demand download (AsrModelDownloader). Older builds that
 * still packed the model in APK assets are hydrated from assets on first launch.
 */
public final class HydrationManager {
    private HydrationManager() {}

    public static File modelDir(File filesDir) {
        return new File(filesDir, AsrPhrases.ASSET_DIR);
    }

    public static File stamp(File filesDir) {
        return new File(modelDir(filesDir), ".verified");
    }

    public static boolean isHydrated(File filesDir) {
        if (!stamp(filesDir).isFile()) return false;
        File dir = modelDir(filesDir);
        for (String req : AsrPhrases.REQUIRED) {
            File f = new File(dir, req);
            if (!f.isFile() || f.length() == 0) return false;
        }
        return true;
    }

    public static boolean hasBundledAssets(Context ctx) {
        if (ctx == null) return false;
        try (InputStream mi = ctx.getAssets().open(AsrPhrases.MANIFEST_ASSET)) {
            return mi.read() >= 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static synchronized boolean hydrateBlocking(Context ctx) {
        File filesDir = ctx.getFilesDir();
        if (isHydrated(filesDir)) return true;
        if (!hasBundledAssets(ctx)) return false;
        File destDir = modelDir(filesDir);
        destDir.mkdirs();
        AssetManager am = ctx.getAssets();
        try (InputStream mi = am.open(AsrPhrases.MANIFEST_ASSET);
             BufferedReader br = new BufferedReader(new InputStreamReader(mi, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] parts = line.split("\\s+");
                if (parts.length < 2) continue;
                String expectedSha = parts[0].toLowerCase(Locale.US);
                String rel = parts[1];
                File out = new File(destDir, rel);
                if (out.getParentFile() != null) out.getParentFile().mkdirs();
                if (!out.isFile() || !expectedSha.equals(sha256File(out))) {
                    try (InputStream in = am.open(AsrPhrases.ASSET_DIR + "/" + rel);
                         FileOutputStream fos = new FileOutputStream(out, false)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                    }
                    String actual = sha256File(out);
                    if (!expectedSha.equals(actual)) return false;
                }
            }
            try (FileOutputStream s = new FileOutputStream(stamp(filesDir), false)) {
                s.write("ok".getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String sha256File(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
