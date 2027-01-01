package com.source.hub;

/**
 * Offline sherpa-onnx 2.0.4 streaming Zipformer English model constants.
 * v2.3.0: the model is downloaded on demand (SHA-256 pinned), not packed in the APK.
 * The platform speech dialog is used only as the no-download fallback.
 */
public final class AsrPhrases {
    private AsrPhrases() {}

    public static final String ENGINE = "sherpa-onnx 2.0.4 (streaming Zipformer, offline arm64-v8a)";
    public static final String MODEL_ID = "sherpa-onnx-streaming-zipformer-en-kroko-2025-08-06";
    public static final String ASSET_DIR = "asr/" + MODEL_ID;
    public static final String MANIFEST_ASSET = "asr/MANIFEST.sha256";
    public static final int SAMPLE_RATE = 16000;
    public static final String[] REQUIRED = {"encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"};
    public static final String MODEL_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/" + MODEL_ID + ".tar.bz2";
    public static final String MODEL_SHA256 = "c8676e5ff9ac2a85296e53ee0fd4d5fb1db6770e7a7647166eeafe349ade6834";
}
