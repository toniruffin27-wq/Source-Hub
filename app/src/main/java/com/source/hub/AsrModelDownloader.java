package com.source.hub;

import android.content.Context;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v2.3.0: the streaming Zipformer speech model is no longer packed in the APK.
 * It is downloaded on demand from the pinned GitHub release, checked against the pinned
 * SHA-256 and unpacked into app-private storage. The APK keeps only the sherpa-onnx engine.
 */
public final class AsrModelDownloader {
    private AsrModelDownloader() {}

    public interface Progress {
        void onProgress(int percent, long doneBytes, long totalBytes);
    }

    public static final String PART_NAME = "asr-model.part";
    public static final String TAR_NAME = "asr-model.tar.bz2";

    public static boolean modelReady(Context ctx) {
        return ctx != null && HydrationManager.isHydrated(ctx.getFilesDir());
    }

    public static String statusLine(Context ctx) {
        if (ctx == null) return "Voice model not downloaded";
        if (!OfflineAsr.engineBundled()) return "Speech engine library is missing from this build";
        if (HydrationManager.isHydrated(ctx.getFilesDir())) return "READY (on-device sherpa-onnx Zipformer verified)";
        return "Voice model not downloaded (about 70 MB). Voice input uses the system speech dialog until you download it.";
    }

    static boolean matchesPinnedSha(String sha256) {
        return sha256 != null && AsrPhrases.MODEL_SHA256.equalsIgnoreCase(sha256.trim());
    }

    /**
     * Downloads, verifies and unpacks the model. Blocking: call from a worker thread.
     * Returns true only when the model is verified and ready in app-private storage.
     */
    public static boolean download(Context ctx, Progress progress) {
        if (ctx == null) return false;
        Context app = ctx.getApplicationContext();
        File filesDir = app.getFilesDir();
        if (HydrationManager.isHydrated(filesDir)) {
            if (progress != null) progress.onProgress(100, 1, 1);
            return true;
        }
        File part = new File(app.getCacheDir(), PART_NAME);
        File tar = new File(app.getCacheDir(), TAR_NAME);
        HttpURLConnection conn = null;
        try {
            URL url = new URL(AsrPhrases.MODEL_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(30_000);
            conn.setReadTimeout(60_000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "SourceHub/" + BuildConfig.VERSION_NAME);
            conn.connect();
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + code);
            long total = conn.getContentLengthLong();
            if (progress != null) progress.onProgress(0, 0, total);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            long done = 0;
            int lastPct = -1;
            try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(part)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    md.update(buf, 0, n);
                    done += n;
                    if (total > 0) {
                        int pct = (int) Math.min(99L, done * 100L / total);
                        if (pct != lastPct) {
                            lastPct = pct;
                            if (progress != null) progress.onProgress(pct, done, total);
                        }
                    }
                }
            }
            String sha = hex(md.digest());
            if (!matchesPinnedSha(sha)) {
                part.delete();
                return false;
            }
            if (tar.exists()) tar.delete();
            if (!part.renameTo(tar)) throw new IOException("Could not keep the download");
            extract(tar, filesDir, progress);
            tar.delete();
            boolean ok = HydrationManager.isHydrated(filesDir);
            if (ok && progress != null) progress.onProgress(100, done, total > 0 ? total : done);
            return ok;
        } catch (Throwable t) {
            part.delete();
            tar.delete();
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void extract(File tarBz2, File filesDir, Progress progress) throws Exception {
        File asrDir = new File(filesDir, "asr");
        File destDir = HydrationManager.modelDir(filesDir);
        File staging = new File(filesDir, "asr-staging");
        deleteTree(staging);
        if (!staging.mkdirs()) throw new IOException("Could not create model folder");
        String prefix = AsrPhrases.MODEL_ID + "/";
        int found = 0;
        try (InputStream fin = new FileInputStream(tarBz2);
             BZip2CompressorInputStream bz = new BZip2CompressorInputStream(new BufferedInputStream(fin));
             TarArchiveInputStream tar = new TarArchiveInputStream(bz)) {
            TarArchiveEntry e;
            while ((e = tar.getNextTarEntry()) != null) {
                if (e.isDirectory()) continue;
                String name = e.getName().replace('\\', '/');
                if (!name.startsWith(prefix)) continue;
                String file = name.substring(prefix.length());
                if (!allowed(file)) continue;
                File out = new File(staging, file);
                try (FileOutputStream fos = new FileOutputStream(out, false)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = tar.read(buf)) > 0) fos.write(buf, 0, n);
                }
                found++;
                if (progress != null) progress.onProgress(99, found, AsrPhrases.REQUIRED.length);
            }
        }
        for (String req : AsrPhrases.REQUIRED) {
            File f = new File(staging, req);
            if (!f.isFile() || f.length() == 0) throw new IOException("Missing model file " + req);
        }
        List<String> lines = new ArrayList<>();
        for (String req : AsrPhrases.REQUIRED) {
            lines.add(HydrationManager.sha256File(new File(staging, req)) + "  " + req);
        }
        if (!asrDir.isDirectory() && !asrDir.mkdirs()) throw new IOException("Could not create asr folder");
        deleteTree(destDir);
        if (!staging.renameTo(destDir)) throw new IOException("Could not move model into place");
        try (FileOutputStream m = new FileOutputStream(new File(asrDir, "MANIFEST.sha256"), false)) {
            StringBuilder sb = new StringBuilder();
            for (String line : lines) sb.append(line).append('\n');
            m.write(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        try (FileOutputStream s = new FileOutputStream(HydrationManager.stamp(filesDir), false)) {
            s.write("ok".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private static boolean allowed(String file) {
        if (file.isEmpty() || file.contains("/") || file.contains("\\")) return false;
        for (String req : AsrPhrases.REQUIRED) if (req.equals(file)) return true;
        return false;
    }

    static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteTree(k);
        }
        f.delete();
    }

    static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    /** Reads all bytes from a stream (small helper kept package-visible for tests). */
    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }
}
