package com.source.hub;

import android.content.Context;

import com.k2fsa.sherpa.onnx.EndpointConfig;
import com.k2fsa.sherpa.onnx.EndpointRule;
import com.k2fsa.sherpa.onnx.FeatureConfig;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineRecognizer;
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OnlineRecognizerResult;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig;

import java.io.File;

/**
 * arm64-v8a sherpa-onnx 2.0.4 streaming Zipformer offline speech recognizer.
 * v2.3.0: the engine ships in the APK; the model is downloaded on demand.
 * Feeds 16 kHz mono PCM and emits live word-by-word partial & final transcripts.
 */
public final class OfflineAsr {
    private static volatile OnlineRecognizer recognizer;
    private static volatile String loadError = "";
    private OnlineStream stream;
    private final StringBuilder committed = new StringBuilder();

    public static boolean engineBundled() {
        try {
            Class.forName("com.k2fsa.sherpa.onnx.OnlineRecognizer");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String lastError() {
        return loadError == null ? "" : loadError;
    }

    public static synchronized boolean load(Context ctx) {
        if (recognizer != null) return true;
        try {
            if (!HydrationManager.isHydrated(ctx.getFilesDir()) && !HydrationManager.hydrateBlocking(ctx.getApplicationContext())) {
                loadError = "Offline voice model is not downloaded. Open Settings > Offline Speech & Diagnostics to download it.";
                return false;
            }
            File d = HydrationManager.modelDir(ctx.getFilesDir());
            FeatureConfig feat = new FeatureConfig();
            feat.setSampleRate(AsrPhrases.SAMPLE_RATE);
            feat.setFeatureDim(80);

            OnlineTransducerModelConfig transducer = new OnlineTransducerModelConfig();
            transducer.setEncoder(new File(d, "encoder.onnx").getAbsolutePath());
            transducer.setDecoder(new File(d, "decoder.onnx").getAbsolutePath());
            transducer.setJoiner(new File(d, "joiner.onnx").getAbsolutePath());

            OnlineModelConfig modelConfig = new OnlineModelConfig();
            modelConfig.setTransducer(transducer);
            modelConfig.setTokens(new File(d, "tokens.txt").getAbsolutePath());
            modelConfig.setNumThreads(2);
            modelConfig.setProvider("cpu");
            modelConfig.setModelType("zipformer2");

            EndpointConfig ep = new EndpointConfig();
            ep.setRule1(new EndpointRule(false, 2.4f, 0f));
            ep.setRule2(new EndpointRule(true, 1.2f, 0f));
            ep.setRule3(new EndpointRule(false, 0f, 20f));

            OnlineRecognizerConfig cfg = new OnlineRecognizerConfig();
            cfg.setFeatConfig(feat);
            cfg.setModelConfig(modelConfig);
            cfg.setEndpointConfig(ep);
            cfg.setEnableEndpoint(true);
            cfg.setDecodingMethod("greedy_search");

            recognizer = new OnlineRecognizer(null, cfg);
            loadError = "";
            return true;
        } catch (Throwable t) {
            loadError = String.valueOf(t.getMessage());
            return false;
        }
    }

    public synchronized void startUtterance() {
        committed.setLength(0);
        if (stream != null) {
            try { stream.release(); } catch (Throwable ignored) {}
            stream = null;
        }
        if (recognizer != null) {
            stream = recognizer.createStream("");
        }
    }

    public synchronized String acceptPcm(short[] pcm, int len) {
        if (recognizer == null || stream == null || pcm == null || len <= 0) return committed.toString();
        float[] samples = new float[len];
        for (int i = 0; i < len; i++) samples[i] = pcm[i] / 32768.0f;
        stream.acceptWaveform(samples, AsrPhrases.SAMPLE_RATE);
        while (recognizer.isReady(stream)) {
            recognizer.decode(stream);
        }
        OnlineRecognizerResult res = recognizer.getResult(stream);
        String partial = res == null || res.getText() == null ? "" : res.getText().trim();
        if (recognizer.isEndpoint(stream)) {
            if (!partial.isEmpty()) {
                if (committed.length() > 0) committed.append(' ');
                committed.append(partial);
            }
            recognizer.reset(stream);
            return committed.toString().trim();
        }
        if (committed.length() == 0) return partial;
        if (partial.isEmpty()) return committed.toString().trim();
        return (committed.toString().trim() + " " + partial).trim();
    }

    public synchronized String finishUtterance() {
        if (recognizer == null || stream == null) return committed.toString().trim();
        stream.inputFinished();
        while (recognizer.isReady(stream)) {
            recognizer.decode(stream);
        }
        OnlineRecognizerResult res = recognizer.getResult(stream);
        String tail = res == null || res.getText() == null ? "" : res.getText().trim();
        if (!tail.isEmpty()) {
            if (committed.length() > 0) committed.append(' ');
            committed.append(tail);
        }
        try { stream.release(); } catch (Throwable ignored) {}
        stream = null;
        return committed.toString().trim();
    }
}
