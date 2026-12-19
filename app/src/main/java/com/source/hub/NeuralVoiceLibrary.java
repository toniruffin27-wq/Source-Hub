package com.source.hub;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * GitHub-Sourced Natural Human Neural Voice Pack Installer & OfflineTts Synthesizer:
 * Downloads curated natural human Piper VITS & Kokoro neural TTS packs directly from official
 * k2-fsa/sherpa-onnx GitHub Releases (tts-models), extracts them to app-private storage,
 * and synthesizes natural human speech through the bundled arm64-v8a sherpa-onnx OfflineTts engine.
 */
public final class NeuralVoiceLibrary {

    public static final String RELEASE_BASE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/";

    public static final class VoicePack {
        public final String id;
        public final String displayName;
        public final String description;
        public final String languageTag;
        public final String archiveName;
        public final String kind; // "vits" or "kokoro"
        public final int defaultSpeakerId;

        public VoicePack(String id, String displayName, String description,
                         String languageTag, String archiveName, String kind, int defaultSpeakerId) {
            this.id = id;
            this.displayName = displayName;
            this.description = description;
            this.languageTag = languageTag;
            this.archiveName = archiveName;
            this.kind = kind;
            this.defaultSpeakerId = defaultSpeakerId;
        }

        public String downloadUrl() {
            return RELEASE_BASE + archiveName;
        }
    }

    public interface ProgressCallback {
        void onProgress(String status);
    }

    public static final List<VoicePack> CATALOG = Collections.unmodifiableList(Arrays.asList(
            new VoicePack("lessac-high", "Lessac (Natural US Warm)",
                    "Warm, clear studio-quality American feminine neural voice", "en-US",
                    "vits-piper-en_US-lessac-high.tar.bz2", "vits", 0),
            new VoicePack("amy-low", "Amy (Natural US Fast)",
                    "Light, friendly American feminine neural voice (compact fast download)", "en-US",
                    "vits-piper-en_US-amy-low.tar.bz2", "vits", 0),
            new VoicePack("ryan-high", "Ryan (Natural US Baritone)",
                    "Rich, calm, articulate American masculine neural voice", "en-US",
                    "vits-piper-en_US-ryan-high.tar.bz2", "vits", 0),
            new VoicePack("alba-medium", "Alba (Natural UK Warm)",
                    "Natural Scottish/British feminine neural voice", "en-GB",
                    "vits-piper-en_GB-alba-medium.tar.bz2", "vits", 0),
            new VoicePack("jenny-medium", "Jenny (Natural UK Expressive)",
                    "Expressive, crisp British feminine neural voice", "en-GB",
                    "vits-piper-en_GB-jenny_dioco-medium.tar.bz2", "vits", 0),
            new VoicePack("kokoro-en", "Kokoro Studio (Multi-Voice)",
                    "High-naturalness 11-speaker English studio neural voice pack", "en-US",
                    "kokoro-en-v0_19.tar.bz2", "kokoro", 0)
    ));

    private final File rootDir;
    private volatile OfflineTts loadedTts;
    private volatile String loadedPackId = "";
    private volatile AudioTrack activeTrack;
    private final AtomicBoolean stopRequested = new AtomicBoolean(false);

    public NeuralVoiceLibrary(File appFilesDir) {
        this.rootDir = new File(appFilesDir, "neural_voices");
        this.rootDir.mkdirs();
    }

    public static VoicePack findById(String id) {
        if (id == null || id.trim().isEmpty()) return null;
        for (VoicePack vp : CATALOG) {
            if (vp.id.equalsIgnoreCase(id.trim())) return vp;
        }
        return null;
    }

    public File packDir(String packId) {
        return new File(rootDir, packId);
    }

    public boolean isInstalled(String packId) {
        if (packId == null || packId.trim().isEmpty()) return false;
        File dir = packDir(packId);
        return findFirstByExtension(dir, ".onnx") != null && findFileNamed(dir, "tokens.txt") != null;
    }

    public synchronized boolean installPack(String packId, ProgressCallback cb) {
        VoicePack pack = findById(packId);
        if (pack == null) {
            if (cb != null) cb.onProgress("Unknown voice pack: " + packId);
            return false;
        }
        File targetDir = packDir(pack.id);
        targetDir.mkdirs();
        File tmpArchive = new File(rootDir, pack.id + ".tar.bz2.tmp");
        try {
            if (cb != null) cb.onProgress("Downloading " + pack.displayName + " from GitHub Releases...");
            HttpURLConnection conn = (HttpURLConnection) new URL(pack.downloadUrl()).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(120000);
            conn.setRequestProperty("User-Agent", "SourceHub/2.1.0");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                if (cb != null) cb.onProgress("Download failed (HTTP " + code + ")");
                conn.disconnect();
                return false;
            }
            long total = conn.getContentLengthLong();
            long readSoFar = 0;
            try (InputStream in = new BufferedInputStream(conn.getInputStream());
                 FileOutputStream out = new FileOutputStream(tmpArchive, false)) {
                byte[] buf = new byte[32768];
                int n;
                int lastPct = -1;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    readSoFar += n;
                    if (total > 0 && cb != null) {
                        int pct = (int) ((readSoFar * 100L) / total);
                        if (pct >= lastPct + 10) {
                            lastPct = pct;
                            cb.onProgress("Downloading " + pack.displayName + " (" + pct + "%)...");
                        }
                    }
                }
            }
            conn.disconnect();

            if (cb != null) cb.onProgress("Extracting " + pack.displayName + "...");
            extractTarBz2(tmpArchive, targetDir);
            tmpArchive.delete();

            boolean ok = isInstalled(pack.id);
            if (cb != null) cb.onProgress(ok ? "Installed " + pack.displayName + " — ready to preview or assign!"
                    : "Extraction completed but model files were incomplete.");
            return ok;
        } catch (Exception e) {
            tmpArchive.delete();
            if (cb != null) cb.onProgress("Install failed: " + e.getMessage());
            return false;
        }
    }

    public static void extractTarBz2(File archive, File destDir) throws Exception {
        destDir.mkdirs();
        String canonicalDest = destDir.getCanonicalPath() + File.separator;
        try (FileInputStream fis = new FileInputStream(archive);
             BufferedInputStream bis = new BufferedInputStream(fis);
             BZip2CompressorInputStream bzIn = new BZip2CompressorInputStream(bis);
             TarArchiveInputStream tarIn = new TarArchiveInputStream(bzIn)) {
            TarArchiveEntry entry;
            byte[] buf = new byte[16384];
            while ((entry = tarIn.getNextTarEntry()) != null) {
                File outFile = new File(destDir, entry.getName());
                if (!outFile.getCanonicalPath().startsWith(canonicalDest)) continue; // Zip-slip guard
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null) parent.mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(outFile, false)) {
                        int len;
                        while ((len = tarIn.read(buf)) > 0) fos.write(buf, 0, len);
                    }
                }
            }
        }
    }

    public synchronized boolean speakWithNeuralVoice(String packId, String text, float speed, Runnable onStart, Runnable onDone) {
        if (text == null || text.trim().isEmpty() || !isInstalled(packId)) return false;
        stopRequested.set(false);
        try {
            OfflineTts tts = ensureLoaded(packId);
            if (tts == null) return false;
            VoicePack pack = findById(packId);
            int sid = pack != null ? pack.defaultSpeakerId : 0;
            float clampedSpeed = BotVoiceSettings.clampSpeed(speed);
            if (onStart != null) onStart.run();
            GeneratedAudio audio = tts.generate(text.trim(), sid, clampedSpeed);
            if (stopRequested.get() || audio == null || audio.getSamples() == null || audio.getSamples().length == 0) {
                if (onDone != null) onDone.run();
                return false;
            }
            playFloatPcm(audio.getSamples(), audio.getSampleRate());
            if (onDone != null) onDone.run();
            return true;
        } catch (Throwable t) {
            if (onDone != null) onDone.run();
            return false;
        }
    }

    public void stopPlayback() {
        stopRequested.set(true);
        AudioTrack tr = activeTrack;
        if (tr != null) {
            try {
                tr.pause();
                tr.flush();
                tr.stop();
                tr.release();
            } catch (Throwable ignored) {}
            activeTrack = null;
        }
    }

    private OfflineTts ensureLoaded(String packId) {
        if (loadedTts != null && packId.equals(loadedPackId)) return loadedTts;
        release();
        File dir = packDir(packId);
        File onnx = findFirstByExtension(dir, ".onnx");
        File tokens = findFileNamed(dir, "tokens.txt");
        if (onnx == null || tokens == null) return null;
        File espeakData = findDirNamed(dir, "espeak-ng-data");
        File voicesBin = findFileNamed(dir, "voices.bin");
        VoicePack pack = findById(packId);

        OfflineTtsModelConfig modelCfg = new OfflineTtsModelConfig();
        modelCfg.setNumThreads(4);
        modelCfg.setDebug(false);
        modelCfg.setProvider("cpu");

        if (pack != null && "kokoro".equals(pack.kind) && voicesBin != null) {
            OfflineTtsKokoroModelConfig kokoro = new OfflineTtsKokoroModelConfig();
            kokoro.setModel(onnx.getAbsolutePath());
            kokoro.setVoices(voicesBin.getAbsolutePath());
            kokoro.setTokens(tokens.getAbsolutePath());
            if (espeakData != null) kokoro.setDataDir(espeakData.getAbsolutePath());
            modelCfg.setKokoro(kokoro);
        } else {
            OfflineTtsVitsModelConfig vits = new OfflineTtsVitsModelConfig();
            vits.setModel(onnx.getAbsolutePath());
            vits.setTokens(tokens.getAbsolutePath());
            if (espeakData != null) vits.setDataDir(espeakData.getAbsolutePath());
            modelCfg.setVits(vits);
        }

        OfflineTtsConfig cfg = new OfflineTtsConfig();
        cfg.setModel(modelCfg);
        loadedTts = new OfflineTts(null, cfg);
        loadedPackId = packId;
        return loadedTts;
    }

    private void playFloatPcm(float[] samples, int sampleRate) {
        int sr = sampleRate > 0 ? sampleRate : 22050;
        short[] pcm = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            float v = Math.max(-1f, Math.min(1f, samples[i]));
            pcm[i] = (short) (v * 32767f);
        }
        int minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int bufBytes = Math.max(minBuf * 2, 8192);
        AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build();
        activeTrack = track;
        try {
            track.play();
            int offset = 0;
            while (offset < pcm.length && !stopRequested.get()) {
                int chunk = Math.min(4096, pcm.length - offset);
                int written = track.write(pcm, offset, chunk);
                if (written <= 0) break;
                offset += written;
            }
            if (!stopRequested.get()) {
                track.stop();
            }
        } finally {
            try { track.release(); } catch (Throwable ignored) {}
            if (activeTrack == track) activeTrack = null;
        }
    }

    public synchronized void release() {
        stopPlayback();
        if (loadedTts != null) {
            try { loadedTts.release(); } catch (Throwable ignored) {}
            loadedTts = null;
            loadedPackId = "";
        }
    }

    private static File findFirstByExtension(File dir, String ext) {
        if (dir == null || !dir.isDirectory()) return null;
        File[] list = dir.listFiles();
        if (list == null) return null;
        for (File f : list) {
            if (f.isFile() && f.getName().endsWith(ext)) return f;
            if (f.isDirectory()) {
                File found = findFirstByExtension(f, ext);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static File findFileNamed(File dir, String name) {
        if (dir == null || !dir.isDirectory()) return null;
        File[] list = dir.listFiles();
        if (list == null) return null;
        for (File f : list) {
            if (f.isFile() && f.getName().equals(name)) return f;
            if (f.isDirectory()) {
                File found = findFileNamed(f, name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static File findDirNamed(File dir, String name) {
        if (dir == null || !dir.isDirectory()) return null;
        File[] list = dir.listFiles();
        if (list == null) return null;
        for (File f : list) {
            if (f.isDirectory() && f.getName().equals(name)) return f;
            if (f.isDirectory()) {
                File found = findDirNamed(f, name);
                if (found != null) return found;
            }
        }
        return null;
    }
}
