package com.source.hub;

/**
 * Bundled offline sherpa-onnx 2.0.4 streaming Zipformer English model constants.
 * Google speech recognition is never used anywhere in SourceHub.
 */
public final class AsrPhrases {
    private AsrPhrases() {}

    public static final String ENGINE = "sherpa-onnx 2.0.4 (streaming Zipformer, offline arm64-v8a)";
    public static final String MODEL_ID = "sherpa-onnx-streaming-zipformer-en-kroko-2025-08-06";
    public static final String ASSET_DIR = "asr/" + MODEL_ID;
    public static final String MANIFEST_ASSET = "asr/MANIFEST.sha256";
    public static final int SAMPLE_RATE = 16000;
    public static final String[] REQUIRED = {"encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"};
}
