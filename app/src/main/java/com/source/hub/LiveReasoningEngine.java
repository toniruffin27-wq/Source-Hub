package com.source.hub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Live Real-Time Conversational Reasoning Engine:
 * - Streaming multi-turn conversational reasoning with sliding window + MemoryStore + Ecosystem state injection
 * - Sentence-level streaming TTS chunking + instant barge-in HTTP/TTS cancellation
 * - Multi-step ReAct / tool-calling loop wired into SourceHub's Executive Manager stack
 * - Multi-provider backend with seamless fallback:
 *     1. Cloud Frontier LLM (OpenRouter / OpenAI / Anthropic / Gemini) via streaming SSE
 *     2. Local Termux Ollama (/api/chat streaming NDJSON + /api/tags auto-discovery)
 *     3. On-Device Structured Fallback Reasoner (ExecutiveJudgmentEngine + Memory + AgentEngine)
 * - Exact warm, direct, clear conversational writing style + per-bot language support
 * - Multimodal attachments (inline text/code, base64 images for vision models, video/file metadata)
 * - Inline rich content link & image extraction + public image fetch fallback for "picture of ..." asks
 */
public final class LiveReasoningEngine {

    /** Zero-setup frontier cloud intelligence tier resolved live on Kate\'s Cloudflare Bridge. */
    public static final String DEFAULT_FRONTIER_MODEL = "source-frontier";
    public static final String FRONTIER_DISPLAY_NAME = "Source Frontier (bridged)";


    public enum ProviderMode {
        AUTO,
        CLOUD_FRONTIER,
        LOCAL_OLLAMA,
        ON_DEVICE
    }

    public enum CloudProvider {
        OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1/chat/completions", "anthropic/claude-haiku-4.5"),
        OPENAI("OpenAI", "https://api.openai.com/v1/chat/completions", "gpt-4o"),
        ANTHROPIC("Anthropic", "https://api.anthropic.com/v1/messages", "claude-sonnet-4-20250514"),
        GEMINI("Gemini", "https://generativelanguage.googleapis.com/v1beta/models/", "gemini-2.5-flash");

        public final String displayName;
        public final String defaultEndpoint;
        public final String defaultModel;

        CloudProvider(String displayName, String defaultEndpoint, String defaultModel) {
            this.displayName = displayName;
            this.defaultEndpoint = defaultEndpoint;
            this.defaultModel = defaultModel;
        }
    }

    public static final class Config {
        public final ProviderMode mode;
        public final CloudProvider cloudProvider;
        public final String cloudApiKey;
        public final String customModelOverride;
        public final String customOpenAiBaseUrl;
        public final String ollamaBaseUrl;
        public final String preferredOllamaModel;
        public final String botName;
        public final String voiceMode;
        public final String languageTag;
        public final boolean thinkMode;
        public final boolean deepSearch;
        public final String bridgeUrl;
        public final String bridgeClientSecret;

        public Config(ProviderMode mode, CloudProvider cloudProvider, String cloudApiKey, String customModelOverride, String customOpenAiBaseUrl, String ollamaBaseUrl, String preferredOllamaModel, String botName, String voiceMode, String languageTag) {
            this(mode, cloudProvider, cloudApiKey, customModelOverride, customOpenAiBaseUrl, ollamaBaseUrl, preferredOllamaModel, botName, voiceMode, languageTag, false, false,
                    CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET);
        }

        public Config(ProviderMode mode,
                      CloudProvider cloudProvider,
                      String cloudApiKey,
                      String customModelOverride,
                      String customOpenAiBaseUrl,
                      String ollamaBaseUrl,
                      String preferredOllamaModel,
                      String botName,
                      String voiceMode,
                      String languageTag,
                      boolean thinkMode,
                      boolean deepSearch) {
            this(mode, cloudProvider, cloudApiKey, customModelOverride, customOpenAiBaseUrl, ollamaBaseUrl, preferredOllamaModel, botName, voiceMode, languageTag, thinkMode, deepSearch,
                    CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET);
        }

        public Config(ProviderMode mode,
                      CloudProvider cloudProvider,
                      String cloudApiKey,
                      String customModelOverride,
                      String customOpenAiBaseUrl,
                      String ollamaBaseUrl,
                      String preferredOllamaModel,
                      String botName,
                      String voiceMode,
                      String languageTag,
                      boolean thinkMode,
                      boolean deepSearch,
                      String bridgeUrl,
                      String bridgeClientSecret) {
            this.mode = mode == null ? ProviderMode.AUTO : mode;
            this.cloudProvider = cloudProvider == null ? CloudProvider.OPENROUTER : cloudProvider;
            this.cloudApiKey = cloudApiKey == null ? "" : cloudApiKey.trim();
            this.customModelOverride = migrateRetiredModel(customModelOverride == null ? "" : customModelOverride.trim());
            this.customOpenAiBaseUrl = customOpenAiBaseUrl == null ? "" : customOpenAiBaseUrl.trim();
            this.ollamaBaseUrl = (ollamaBaseUrl == null || ollamaBaseUrl.trim().isEmpty())
                    ? OllamaClient.DEFAULT_BASE_URL : ollamaBaseUrl.trim().replaceAll("/+$", "");
            this.preferredOllamaModel = preferredOllamaModel == null ? "" : preferredOllamaModel.trim();
            this.botName = (botName == null || botName.trim().isEmpty()) ? "Eve" : botName.trim();
            this.voiceMode = (voiceMode == null || voiceMode.trim().isEmpty()) ? "Assistant" : voiceMode.trim();
            this.languageTag = (languageTag == null || languageTag.trim().isEmpty()) ? "en-US" : languageTag.trim();
            this.thinkMode = thinkMode;
            this.deepSearch = deepSearch;
            this.bridgeUrl = bridgeUrl == null ? "" : bridgeUrl.trim().replaceAll("/+$", "");
            this.bridgeClientSecret = bridgeClientSecret == null ? "" : bridgeClientSecret.trim();
        }

        /** v2.1.3: remap retired OpenRouter model IDs (HTTP 404) saved by earlier builds to live models. */
        public static String migrateRetiredModel(String model) {
            if (model == null) return "";
            String m = model.trim();
            if (("anthropic/" + "claude-sonnet" + "-4").equals(m)) return "anthropic/claude-haiku-4.5";
            if (("google/" + "gemini-2.5" + "-flash").equals(m)) return "google/gemini-2.5-flash-lite";
            return m;
        }

        public String effectiveCloudModel() {
            if (usesCloudBridge()) {
                return customModelOverride.isEmpty() ? DEFAULT_FRONTIER_MODEL : customModelOverride;
            }
            return customModelOverride.isEmpty() ? cloudProvider.defaultModel : customModelOverride;
        }

        public boolean hasCloudKey() {
            return !cloudApiKey.isEmpty();
        }

        public boolean hasCloudBridge() {
            return !bridgeUrl.isEmpty() && !bridgeClientSecret.isEmpty();
        }

        public boolean usesCloudBridge() {
            return !hasCloudKey() && hasCloudBridge();
        }

        public boolean hasAnyCloudAccess() {
            return hasCloudKey() || hasCloudBridge();
        }
    }

    public static final class VoiceTurnResult {
        public final boolean ok;
        public final String transcript;
        public final String audioBase64;
        public final String format;
        public final String voice;
        public final String model;
        public final String engine;
        public final String error;

        public VoiceTurnResult(boolean ok, String transcript, String audioBase64, String format,
                               String voice, String model, String engine, String error) {
            this.ok = ok;
            this.transcript = transcript == null ? "" : transcript;
            this.audioBase64 = audioBase64 == null ? "" : audioBase64;
            this.format = format == null ? "mp3" : format;
            this.voice = voice == null ? "coral" : voice;
            this.model = model == null ? "" : model;
            this.engine = engine == null ? "" : engine;
            this.error = error == null ? "" : error;
        }
    }

    public static final class ChatAttachment {
        public final String name;
        public final String mimeType;
        public final String localUriOrPath;
        public final String inlineTextContent;
        public final String base64Image;
        public final long sizeBytes;

        public ChatAttachment(String name, String mimeType, String localUriOrPath,
                              String inlineTextContent, String base64Image, long sizeBytes) {
            this.name = name == null ? "attachment" : name;
            this.mimeType = mimeType == null ? "application/octet-stream" : mimeType;
            this.localUriOrPath = localUriOrPath == null ? "" : localUriOrPath;
            this.inlineTextContent = inlineTextContent == null ? "" : inlineTextContent;
            this.base64Image = base64Image == null ? "" : base64Image;
            this.sizeBytes = sizeBytes;
        }

        public boolean isImage() {
            return mimeType.toLowerCase(Locale.US).startsWith("image/");
        }

        public boolean isVideo() {
            return mimeType.toLowerCase(Locale.US).startsWith("video/");
        }
    }

    public static final class Turn {
        public final String role;
        public final String content;

        public Turn(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    public interface ReasoningCallback {
        void onProviderSelected(String providerLabel, String modelLabel);
        void onToken(String token);
        void onSentence(String sentence);
        void onToolStep(String toolName, String observation);
    }

    public interface ToolExecutor {
        String executeTool(String toolName, JSONObject args);
    }

    public interface Transport {
        String streamCloud(Config cfg, String systemPrompt, List<Turn> history, String userPrompt,
                           List<ChatAttachment> attachments, AtomicBoolean cancelled,
                           SentenceChunker chunker, ReasoningCallback cb) throws Exception;

        List<String> discoverOllamaModels(String ollamaBaseUrl);

        String streamOllama(String ollamaBaseUrl, String model, String systemPrompt, List<Turn> history,
                            String userPrompt, AtomicBoolean cancelled,
                            SentenceChunker chunker, ReasoningCallback cb) throws Exception;
    }

    public static final class ReasoningResult {
        public final String finalReply;
        public final String providerUsed;
        public final String modelUsed;
        public final List<String> toolObservations;
        public final ExecutiveJudgmentEngine.Analysis judgment;
        public final String reasoningTrace;
        public final List<String> extractedLinks;
        public final String inlineImageUrl;
        public final boolean cancelled;

        public ReasoningResult(String finalReply,
                               String providerUsed,
                               String modelUsed,
                               List<String> toolObservations,
                               ExecutiveJudgmentEngine.Analysis judgment,
                               String reasoningTrace,
                               List<String> extractedLinks,
                               String inlineImageUrl,
                               boolean cancelled) {
            this.finalReply = finalReply == null ? "" : finalReply;
            this.providerUsed = providerUsed == null ? "ON_DEVICE_FALLBACK" : providerUsed;
            this.modelUsed = modelUsed == null ? "sourcehub-local" : modelUsed;
            this.toolObservations = Collections.unmodifiableList(toolObservations);
            this.judgment = judgment;
            this.reasoningTrace = reasoningTrace == null ? "" : reasoningTrace;
            this.extractedLinks = Collections.unmodifiableList(extractedLinks);
            this.inlineImageUrl = inlineImageUrl == null ? "" : inlineImageUrl;
            this.cancelled = cancelled;
        }
    }

    public static final class SentenceChunker {
        private final StringBuilder buf = new StringBuilder();
        private final List<String> emitted = new ArrayList<>();

        public List<String> feed(String token) {
            List<String> ready = new ArrayList<>();
            if (token == null || token.isEmpty()) return ready;
            buf.append(token);
            String s = buf.toString();
            int splitIdx = findSplitPoint(s);
            while (splitIdx > 0) {
                String chunk = s.substring(0, splitIdx).trim();
                if (!chunk.isEmpty()) {
                    ready.add(chunk);
                    emitted.add(chunk);
                }
                s = s.substring(splitIdx);
                splitIdx = findSplitPoint(s);
            }
            buf.setLength(0);
            buf.append(s);
            return ready;
        }

        public String flush() {
            String rem = buf.toString().trim();
            buf.setLength(0);
            if (!rem.isEmpty()) emitted.add(rem);
            return rem;
        }

        public List<String> getEmitted() {
            return Collections.unmodifiableList(emitted);
        }

        private static int findSplitPoint(String s) {
            if (s.length() < 16) return -1;
            for (int i = 14; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '\n') return i + 1;
                if (c == '.' || c == '!' || c == '?') {
                    boolean atEnd = (i == s.length() - 1);
                    boolean nextSpace = !atEnd && Character.isWhitespace(s.charAt(i + 1));
                    if (atEnd || nextSpace) {
                        if (c == '.' && i >= 1 && Character.isDigit(s.charAt(i - 1)) && !atEnd && Character.isDigit(s.charAt(i + 1))) {
                            continue;
                        }
                        return i + 1;
                    }
                }
            }
            return -1;
        }
    }

    private static final int MAX_REACT_STEPS = 4;
    private static final Pattern URL_PATTERN = Pattern.compile("(https?://[^\\s)\\]<>\"']+)");
    private static final Pattern IMAGE_URL_PATTERN = Pattern.compile("(https?://[^\\s)\\]<>\"']+\\.(?:png|jpg|jpeg|webp|gif)(?:\\?[^\\s)\\]<>\"']*)?)", Pattern.CASE_INSENSITIVE);

    private final ExecutiveJudgmentEngine judgmentEngine;
    private final MemoryStore memoryStore;
    private final CrossBotThreadStore threadStore;
    private final Transport transport;
    private final List<Turn> history = new ArrayList<>();
    private boolean planMode = false;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final AtomicReference<HttpURLConnection> activeConnection = new AtomicReference<>(null);

    public LiveReasoningEngine(ExecutiveJudgmentEngine judgmentEngine,
                               MemoryStore memoryStore,
                               CrossBotThreadStore threadStore) {
        this(judgmentEngine, memoryStore, threadStore, null);
    }

    public LiveReasoningEngine(ExecutiveJudgmentEngine judgmentEngine,
                               MemoryStore memoryStore,
                               CrossBotThreadStore threadStore,
                               Transport customTransport) {
        this.judgmentEngine = judgmentEngine;
        this.memoryStore = memoryStore;
        this.threadStore = threadStore;
        this.transport = customTransport != null ? customTransport : new HttpTransport(activeConnection);
    }

    /** Free Plan Mode: the model writes a plan and no tools are run. */
    public void setPlanMode(boolean on) {
        this.planMode = on;
    }

    public boolean isPlanMode() {
        return planMode;
    }

    public void cancelActiveStream() {
        cancelled.set(true);
        HttpURLConnection conn = activeConnection.getAndSet(null);
        if (conn != null) {
            try { conn.disconnect(); } catch (Throwable ignored) {}
        }
    }

    public boolean isCancelled() {
        return cancelled.get();
    }

    public synchronized void hydrateFromTranscript(List<ChatTranscriptStore.ChatMessage> messages) {
        history.clear();
        for (ConversationMemory.Line line : ConversationMemory.hydrate(messages)) {
            history.add(new Turn(line.role, line.text));
        }
    }

    public synchronized void noteExternalTurn(String role, String content) {
        if (content == null || content.trim().isEmpty()) return;
        history.add(new Turn(role == null ? "user" : role, content.trim()));
        ConversationMemory.trimToLiveCallWindow(history);
    }

    public synchronized List<Turn> getHistorySnapshot() {
        return new ArrayList<>(history);
    }

    public synchronized void clearHistory() {
        history.clear();
    }

    private void commitHistory(String user, String assistant, boolean interrupted) {
        String cleanUser = user == null ? "" : user.trim();
        String cleanAssistant = assistant == null ? "" : assistant.trim();
        synchronized (this) {
            if (interrupted) {
                List<Turn> prior = new ArrayList<>(history);
                List<ConversationMemory.Line> priorLines = new ArrayList<>();
                for (Turn t : prior) priorLines.add(new ConversationMemory.Line(t.role, t.content));
                history.clear();
                for (ConversationMemory.Line line : ConversationMemory.preserveBargeIn(priorLines, cleanUser, cleanAssistant)) {
                    history.add(new Turn(line.role, line.text));
                }
                return;
            }
            if (cleanUser.isEmpty() || cleanAssistant.isEmpty()) return;
            history.add(new Turn("user", cleanUser));
            history.add(new Turn("assistant", cleanAssistant));
            ConversationMemory.trimToLiveCallWindow(history);
        }
    }

    public ReasoningResult reasonAndRespond(String userInput,
                                            boolean fromVoice,
                                            Config cfg,
                                            ExecutiveJudgmentEngine.ContextSnapshot ctxSnap,
                                            List<ChatAttachment> attachments,
                                            ToolExecutor toolExecutor,
                                            ReasoningCallback callback) {
        cancelled.set(false);
        String cleanInput = userInput == null ? "" : userInput.trim();
        List<ChatAttachment> safeAttachments = attachments == null ? Collections.emptyList() : attachments;
        StringBuilder trace = new StringBuilder();
        List<String> toolObservations = new ArrayList<>();

        ExecutiveJudgmentEngine.Analysis analysis = judgmentEngine.analyze(cleanInput, fromVoice, ctxSnap);
        trace.append(analysis.toTraceString());

        if (analysis.posture == ExecutiveJudgmentEngine.ActionPosture.BLOCK) {
            emitWholeReply(analysis.summary, callback);
            return new ReasoningResult(analysis.summary, "JUDGMENT_POLICY", "executive-judgment",
                    toolObservations, analysis, trace.toString(),
                    extractLinks(analysis.summary), "", false);
        }

        if (!planMode && analysis.posture == ExecutiveJudgmentEngine.ActionPosture.CONFIRM_SPOKEN_ONCE) {
            emitWholeReply(analysis.spokenConfirmationPrompt, callback);
            return new ReasoningResult(analysis.spokenConfirmationPrompt, "JUDGMENT_CONFIRM", "executive-judgment",
                    toolObservations, analysis, trace.toString(),
                    Collections.emptyList(), "", false);
        }

        String inlineImageUrl = "";
        String videoPrompt = planMode ? "" : extractVideoPrompt(cleanInput);
        if (!videoPrompt.isEmpty() && toolExecutor != null) {
            try {
                String vidResult = toolExecutor.executeTool("generate_video", new JSONObject().put("prompt", videoPrompt).put("request", cleanInput));
                if (vidResult != null && !vidResult.trim().isEmpty()) {
                    toolObservations.add("generate_video(" + videoPrompt + ") -> " + vidResult.trim());
                    trace.append("\nVideo Job: ").append(vidResult.trim());
                    if (callback != null) callback.onToolStep("generate_video", vidResult.trim());
                }
            } catch (Exception ignored) {}
        }

        String imageQuery = !planMode && videoPrompt.isEmpty() ? extractImageQuery(cleanInput) : "";
        if (!imageQuery.isEmpty()) {
            try {
                String imgResult = "";
                if (toolExecutor != null) {
                    imgResult = toolExecutor.executeTool("generate_image",
                            new JSONObject().put("query", imageQuery).put("request", cleanInput));
                }
                if (imgResult == null || !(imgResult.startsWith("http://") || imgResult.startsWith("https://") || imgResult.startsWith("data:image/"))) {
                    WebSearchAndImageClient.ImageResult webImg = WebSearchAndImageClient.fetchWebImage(imageQuery);
                    if (webImg.ok) imgResult = webImg.imageUrl;
                }
                if (imgResult != null && (imgResult.startsWith("http://") || imgResult.startsWith("https://") || imgResult.startsWith("data:image/"))) {
                    inlineImageUrl = imgResult.trim();
                    toolObservations.add("web_image(" + imageQuery + ") -> " + (inlineImageUrl.startsWith("data:") ? "inline-studio-image" : inlineImageUrl));
                    trace.append("\nInline Image: ").append(inlineImageUrl.startsWith("data:") ? "SourceHub Cloud Studio Image" : inlineImageUrl);
                    if (callback != null) callback.onToolStep("web_image", "Image ready");
                }
            } catch (Exception ignored) {}
        }

        String webSearchQuery = (videoPrompt.isEmpty() && imageQuery.isEmpty())
                ? WebSearchAndImageClient.extractWebSearchQuery(cleanInput) : "";
        List<SearchSource> liveWebSources = Collections.emptyList();
        if (!webSearchQuery.isEmpty() || cfg.deepSearch) {
            String q = !webSearchQuery.isEmpty() ? webSearchQuery : cleanInput;
            if (callback != null) callback.onToolStep("web_search", "Searching live web for " + q);
            liveWebSources = WebSearchAndImageClient.searchWeb(q, cfg.bridgeUrl, cfg.bridgeClientSecret, 5);
            if (!liveWebSources.isEmpty()) {
                toolObservations.add("web_search(" + q + ") -> " + liveWebSources.size() + " live sources");
                trace.append("\nLive Web Search: ").append(liveWebSources.size()).append(" source(s) for ").append(q);
            }
        }

        String enrichedUserPrompt = buildEnrichedUserPrompt(cleanInput, safeAttachments, analysis, inlineImageUrl);
        if (!liveWebSources.isEmpty()) {
            enrichedUserPrompt += formatDeepSearchContext(liveWebSources);
        }
        String systemPrompt = buildSystemPrompt(cfg, analysis);

        String providerUsed = "ON_DEVICE_FALLBACK";
        String modelUsed = "sourcehub-local";
        String finalReply = "";
        String workingPrompt = enrichedUserPrompt;

        for (int step = 0; step < MAX_REACT_STEPS; step++) {
            if (cancelled.get()) break;

            BackendAttempt attempt = invokeBackendsWithFallback(cfg, systemPrompt, workingPrompt, safeAttachments, callback);
            providerUsed = attempt.provider;
            modelUsed = attempt.model;
            finalReply = attempt.reply;

            if (cancelled.get()) break;

            JSONObject toolCall = extractToolCallJson(finalReply);
            if (!planMode && toolCall != null && toolExecutor != null && step < MAX_REACT_STEPS - 1) {
                String toolName = toolCall.optString("tool", "").trim();
                JSONObject args = toolCall.optJSONObject("args");
                if (args == null) args = new JSONObject();
                if (!toolName.isEmpty()) {
                    String obs = toolExecutor.executeTool(toolName, args);
                    if (obs == null) obs = "Tool returned no output.";
                    toolObservations.add(toolName + " -> " + obs);
                    trace.append("\nReAct Step ").append(step + 1).append(" [").append(toolName).append("]: ").append(obs);
                    if (callback != null) callback.onToolStep(toolName, obs);
                    workingPrompt = enrichedUserPrompt
                            + "\n\nTool executed: " + toolName
                            + "\nTool observation: " + obs
                            + "\nNow give Kate your final, warm, direct conversational reply based on this real observation.";
                    continue;
                }
            }
            break;
        }

        if (!cancelled.get() && (finalReply == null || finalReply.trim().isEmpty())) {
            providerUsed = "ON_DEVICE_FALLBACK";
            modelUsed = "sourcehub-executive-local";
            finalReply = buildOnDeviceFallbackReply(cleanInput, analysis, safeAttachments, toolExecutor, toolObservations, inlineImageUrl, cfg);
            emitWholeReply(finalReply, callback);
        }

        finalReply = sanitizeConversationalReply(finalReply);

        if (inlineImageUrl.isEmpty()) {
            Matcher im = IMAGE_URL_PATTERN.matcher(finalReply);
            if (im.find()) inlineImageUrl = im.group(1);
        }

        if (!cleanInput.isEmpty()) {
            commitHistory(cleanInput, finalReply, cancelled.get());
        }

        trace.append("\nBackend: ").append(providerUsed).append(" (").append(modelUsed).append(")");
        return new ReasoningResult(finalReply, providerUsed, modelUsed, toolObservations, analysis,
                trace.toString(), extractLinks(finalReply), inlineImageUrl, cancelled.get());
    }

    private static final class BackendAttempt {
        final String provider;
        final String model;
        final String reply;

        BackendAttempt(String provider, String model, String reply) {
            this.provider = provider;
            this.model = model;
            this.reply = reply == null ? "" : reply;
        }
    }

    private BackendAttempt invokeBackendsWithFallback(Config cfg,
                                                      String systemPrompt,
                                                      String userPrompt,
                                                      List<ChatAttachment> attachments,
                                                      ReasoningCallback callback) {
        List<Turn> histSnapshot = getHistorySnapshot();

        boolean tryCloud = (cfg.mode == ProviderMode.AUTO || cfg.mode == ProviderMode.CLOUD_FRONTIER) && cfg.hasAnyCloudAccess();
        if (tryCloud && !cancelled.get()) {
            String providerTag = cfg.usesCloudBridge() ? "CLOUD_BRIDGE" : ("CLOUD_" + cfg.cloudProvider.name());
            String providerLabel = cfg.usesCloudBridge() ? "SourceHub Cloud Bridge" : cfg.cloudProvider.displayName;
            String model = cfg.effectiveCloudModel();
            if (callback != null) callback.onProviderSelected(providerLabel, model);
            try {
                SentenceChunker chunker = new SentenceChunker();
                String out = transport.streamCloud(cfg, systemPrompt, histSnapshot, userPrompt, attachments, cancelled, chunker, callback);
                if (!out.trim().isEmpty()) {
                    return new BackendAttempt(providerTag, model, out.trim());
                }
            } catch (Exception ignored) {}
        }

        boolean tryOllama = (cfg.mode == ProviderMode.AUTO || cfg.mode == ProviderMode.LOCAL_OLLAMA);
        if (tryOllama && !cancelled.get()) {
            try {
                List<String> models = transport.discoverOllamaModels(cfg.ollamaBaseUrl);
                String chosen = pickStrongestLocalModel(models, cfg.preferredOllamaModel);
                if (callback != null) callback.onProviderSelected("Local Ollama", chosen);
                SentenceChunker chunker = new SentenceChunker();
                String out = transport.streamOllama(cfg.ollamaBaseUrl, chosen, systemPrompt, histSnapshot, userPrompt, cancelled, chunker, callback);
                if (!out.trim().isEmpty()) {
                    return new BackendAttempt("LOCAL_OLLAMA", chosen, out.trim());
                }
            } catch (Exception ignored) {}
        }

        return new BackendAttempt("ON_DEVICE_FALLBACK", "sourcehub-executive-local", "");
    }

    public static String pickStrongestLocalModel(List<String> available, String preferred) {
        if (preferred != null && !preferred.trim().isEmpty()) {
            if (available == null || available.isEmpty() || available.contains(preferred.trim())) {
                return preferred.trim();
            }
        }
        if (available != null && !available.isEmpty()) {
            String[] priority = {"deepseek-r1", "qwen2.5", "llama3.3", "llama3.2", "llama3.1", "llama3", "mistral", "gemma"};
            for (String p : priority) {
                for (String m : available) {
                    if (m.toLowerCase(Locale.US).contains(p)) return m;
                }
            }
            return available.get(0);
        }
        return "llama3.2";
    }

    public String buildSystemPrompt(Config cfg, ExecutiveJudgmentEngine.Analysis analysis) {
        String langName = VoiceProsody.languageNameForTag(cfg.languageTag);
        StringBuilder sb = new StringBuilder();
        sb.append("You are ").append(cfg.botName).append(", Kate's autonomous executive partner inside SourceHub on her Samsung Galaxy Tab S11.\n");
        sb.append("Conversational style rules:\n");
        sb.append("- Warm, direct, real-time back-and-forth tone: speak like a sharp, warm human friend and partner in ").append(langName).append(" using natural contractions and plain spoken sentences.\n");
        sb.append("- Zero scripted, help-desk, or robotic openers ('As an AI...', 'Certainly!', 'Here is a summary:', or bullet-dumping during casual chat). Match Kate's length and energy.\n");
        sb.append("- Continuous multi-turn memory & follow-through: remember what Kate just said, apply her corrections immediately without repeating mistakes, and naturally follow up on unfinished threads.\n");
        sb.append("- Executive judgment & autonomy: reason step-by-step on novel or complex requests, execute reversible steps directly without asking unnecessary permission, and pause for one crisp spoken confirmation ONLY before destructive, external-send, payment, or account actions.\n");
        sb.append("- Smooth live pacing & zero walkie-talkie feel: avoid reading raw markdown symbols or long raw URLs aloud; keep spoken replies conversational and well-paced.\n");
        sb.append("- Be rigorously honest: never claim a missing key, offline server, or unlinked tool succeeded.\n");
        sb.append("- Active voice mode: ").append(cfg.voiceMode).append(" — ")
          .append(VoiceProsody.MODES.getOrDefault(cfg.voiceMode, "")).append("\n");
        sb.append("- Reply language: ").append(langName).append(" (").append(cfg.languageTag).append(").\n");
        if (cfg.thinkMode) sb.append("- Think Mode is ON: carefully reason step-by-step about tradeoffs, edge cases, and verification before answering.\n");
        if (cfg.deepSearch) sb.append("- DeepSearch is ON: synthesize live web search findings with clickable source links.\n");
        if (planMode) sb.append("- PLAN MODE IS ON: research and reply with a clear implementation plan only. List steps, files or settings involved, risks, and how to verify the result. Do not call tools, edit files, push code, send messages, buy anything, or change settings. End by asking Kate to approve the plan or turn Plan Mode off.\n");
        sb.append("- If you need to invoke a SourceHub tool before answering, reply with ONLY JSON: ")
          .append("{\"tool_call\":{\"tool\":\"<name>\",\"args\":{...}}}.\n");
        sb.append("- Available tools: self_heal_repo, ecosystem_app_pipeline, create_new_app, build_order_plan, ")
          .append("spec_contradiction_scan, memory_search, memory_save, cloud_computer_exec, cloud_webhook_post, ")
          .append("cloud_status, termux_run, vault_lookup, skills_match, routines_list, web_fetch, browser_hands, web_download, github_research, mcp_call, ecosystem_broadcast, generate_image, generate_video.\n");
        sb.append("- You HAVE live web search, live web image fetching (rendered inline directly inside Kate's chat bubbles), Studio/Kokoro/Google voices, Termux/Ollama local models, encrypted Vault, Pages, Routines, Skills, Browser Hands, and Connectors. NEVER claim you cannot browse the web, search the web, or fetch/show images.\n");
        sb.append("- For on-demand web browsing use web_fetch({url}); for clicking/tapping/touching/filling/downloading on a page use browser_hands({url, actions}); for direct file downloads posted into chat use web_download({url, filename}); for finding open-source GitHub repos to add a capability use github_research({query}).\n");

        sb.append(ConversationMemory.memorySyncBlock(memoryStore == null ? null : memoryStore.list()));
        if (analysis != null && !analysis.relevantMemories.isEmpty()) {
            sb.append("\nRelevant long-term memory facts:\n");
            for (String m : analysis.relevantMemories) sb.append("- ").append(m).append("\n");
        }
        if (threadStore != null) {
            List<CrossBotThreadStore.Entry> recent = threadStore.getAllRecent(4);
            if (!recent.isEmpty()) {
                sb.append("\nRecent ecosystem activity:\n");
                for (CrossBotThreadStore.Entry m : recent) {
                    sb.append("- [").append(m.botId).append("] ").append(m.text).append("\n");
                }
            }
        }
        return sb.toString();
    }

    public static String buildAttachmentContext(List<ChatAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("\n\nAttached files from Kate:\n");
        for (ChatAttachment a : attachments) {
            sb.append("- ").append(a.name).append(" (").append(a.mimeType).append(", ").append(a.sizeBytes).append(" bytes)");
            if (!a.inlineTextContent.isEmpty()) {
                String excerpt = a.inlineTextContent.length() > 3000
                        ? a.inlineTextContent.substring(0, 3000) + "... [truncated]"
                        : a.inlineTextContent;
                sb.append("\n  Content:\n").append(excerpt);
            } else if (a.isImage()) {
                sb.append(" [Image attached").append(a.base64Image.isEmpty() ? "" : ", base64 ready for vision").append("]");
            } else if (a.isVideo()) {
                sb.append(" [Video attached at ").append(a.localUriOrPath).append("]");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private String buildEnrichedUserPrompt(String cleanInput,
                                           List<ChatAttachment> attachments,
                                           ExecutiveJudgmentEngine.Analysis analysis,
                                           String inlineImageUrl) {
        StringBuilder sb = new StringBuilder(cleanInput);
        sb.append(buildAttachmentContext(attachments));
        if (!analysis.honestBlockers.isEmpty()) {
            sb.append("\n\nSystem note (honest blockers detected): ").append(String.join(" ", analysis.honestBlockers));
        }
        if (!inlineImageUrl.isEmpty()) {
            sb.append("\n\n[SourceHub Live Web Image Result — ALREADY FETCHED AND DISPLAYED INLINE IN KATE'S CHAT]: ")
              .append(inlineImageUrl)
              .append("\nConfirm warmly and concisely that you pulled this image from the web and displayed it right in Kate's chat. Never say you cannot fetch images.");
        }
        return sb.toString();
    }

    private String buildOnDeviceFallbackReply(String cleanInput,
                                              ExecutiveJudgmentEngine.Analysis analysis,
                                              List<ChatAttachment> attachments,
                                              ToolExecutor toolExecutor,
                                              List<String> toolObservations,
                                              String inlineImageUrl,
                                              Config cfg) {
        if (!planMode && toolExecutor != null && !analysis.subSteps.isEmpty()) {
            for (ExecutiveJudgmentEngine.SubStep step : analysis.subSteps) {
                if (!"live_reasoning".equals(step.toolHint) && !"generate_image".equals(step.toolHint)) {
                    try {
                        JSONObject args = new JSONObject().put("request", step.description);
                        if ("create_new_app".equals(step.toolHint)) {
                            args.put("name", ExecutiveJudgmentEngine.extractAppName(cleanInput));
                        }
                        String obs = toolExecutor.executeTool(step.toolHint, args);
                        if (obs != null && !obs.trim().isEmpty()) {
                            toolObservations.add(step.toolHint + " -> " + obs);
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        if (!toolObservations.isEmpty()) return String.join("\n", toolObservations);
        if (!inlineImageUrl.isEmpty()) return "I pulled that picture up right here in the chat for you.";
        if (!analysis.honestBlockers.isEmpty()) return "I can't finish that automatically yet because " + String.join(" ", analysis.honestBlockers);

        StringBuilder reply = new StringBuilder();
        if (!attachments.isEmpty()) {
            reply.append("I received your ").append(attachments.size()).append(" attachment")
                 .append(attachments.size() == 1 ? "" : "s").append(" (").append(attachments.get(0).name).append("). ");
        }
        if (!analysis.learnedPreferences.isEmpty()) {
            reply.append("I saved that preference to your memory. ");
        }
        if (analysis.subSteps.size() >= 2) {
            reply.append("I mapped out ").append(analysis.subSteps.size()).append(" steps for this: ");
            for (int i = 0; i < analysis.subSteps.size(); i++) {
                if (i > 0) reply.append("; ");
                reply.append(i + 1).append(") ").append(analysis.subSteps.get(i).description);
            }
            reply.append(". ");
        } else {
            reply.append("No cloud or local model answered, so this is a scripted offline note. ");
        }
        reply.append("For full live frontier reasoning, add an OpenRouter, OpenAI, Anthropic, or Gemini key in Settings, or start Ollama in Termux.");
        return "Offline note (template): " + reply;
    }

    public static JSONObject extractToolCallJson(String text) {
        if (text == null) return null;
        String trimmed = text.trim();
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try {
            JSONObject obj = new JSONObject(trimmed.substring(start, end + 1));
            if (obj.has("tool_call")) return obj.optJSONObject("tool_call");
            JSONArray arr = obj.optJSONArray("tool_calls");
            if (arr != null && arr.length() > 0) return arr.optJSONObject(0);
        } catch (Exception ignored) {}
        return null;
    }

    public static List<String> extractLinks(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        Set<String> seen = new LinkedHashSet<>();
        Matcher m = URL_PATTERN.matcher(text);
        while (m.find()) {
            String u = m.group(1).replaceAll("[.,;:!?]+$", "");
            if (seen.add(u)) out.add(u);
        }
        return out;
    }


    public static String extractVideoPrompt(String text) {
        if (text == null) return "";
        String t = text.trim();
        String low = t.toLowerCase(Locale.US);
        if (low.matches(".*\\b(make|create|generate|render|produce)\\s+(me\\s+)?(a\\s+)?(short\\s+)?video(\\s+with\\s+sound)?\\b.*")) {
            String cleaned = t.replaceAll("(?i)^.*\\bvideo(\\s+with\\s+sound)?(\\s+(of|about|for|showing))?\\s*", "").trim();
            return cleaned.isEmpty() ? t : cleaned;
        }
        return "";
    }

    public static String extractVideoUrl(String text) {
        if (text == null) return "";
        for (String link : extractLinks(text)) {
            if (link.toLowerCase(Locale.US).contains(".mp4")) return link;
        }
        return "";
    }

    public static JSONObject buildImaginePayload(String prompt) throws Exception {
        return new JSONObject().put("prompt", prompt == null ? "" : prompt.trim());
    }

    public static String parseImagineResponse(String jsonStr) {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return "";
        try {
            JSONObject o = new JSONObject(jsonStr);
            if (!o.optBoolean("ok", false)) return "";
            String url = o.optString("imageUrl", "").trim();
            if (!url.isEmpty()) return url;
            String b64 = o.optString("imageBase64", "").trim();
            if (!b64.isEmpty()) return "data:image/jpeg;base64," + b64;
        } catch (Exception ignored) {}
        return "";
    }

    public static String generateBridgeImage(String prompt, String bridgeUrl, String clientSecret) {
        if (prompt == null || prompt.trim().isEmpty()) return "";
        String base = (bridgeUrl == null || bridgeUrl.trim().isEmpty())
                ? CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL : bridgeUrl.trim().replaceAll("/+$", "");
        String sec = (clientSecret == null || clientSecret.trim().isEmpty())
                ? CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET : clientSecret.trim();
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(base + "/ai/imagine").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(60000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("User-Agent", "SourceHub/2.1.1");
            conn.setRequestProperty(CloudServices.BRIDGE_CLIENT_HEADER, sec);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(buildImaginePayload(prompt).toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                return parseImagineResponse(sb.toString());
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return "";
    }

    public static JSONObject buildVoiceTurnPayload(String voiceOrBotName,
                                                   String languageTag,
                                                   String systemPrompt,
                                                   List<Turn> history,
                                                   String userPrompt) throws Exception {
        String studioVoice = VoiceEngine.mapToStudioVoice(voiceOrBotName);
        String langName = VoiceProsody.localeForTag(languageTag).getDisplayLanguage(Locale.US);
        if (langName == null || langName.trim().isEmpty()) langName = "English";
        JSONArray msgs = new JSONArray();
        if (history != null) {
            int start = Math.max(0, history.size() - 8);
            for (int i = start; i < history.size(); i++) {
                Turn t = history.get(i);
                msgs.put(new JSONObject().put("role", t.role).put("content", t.content));
            }
        }
        if (userPrompt != null && !userPrompt.trim().isEmpty()) {
            msgs.put(new JSONObject().put("role", "user").put("content", userPrompt.trim()));
        }
        return new JSONObject()
                .put("model", "openai/gpt-audio")
                .put("voice", studioVoice)
                .put("language", langName)
                .put("systemPrompt", systemPrompt == null ? "" : systemPrompt)
                .put("messages", msgs);
    }

    public static VoiceTurnResult parseVoiceTurnResponse(String jsonStr) {
        if (jsonStr == null || jsonStr.trim().isEmpty()) {
            return new VoiceTurnResult(false, "", "", "mp3", "coral", "", "", "Empty response");
        }
        try {
            JSONObject o = new JSONObject(jsonStr);
            boolean ok = o.optBoolean("ok", false);
            return new VoiceTurnResult(
                    ok,
                    o.optString("transcript", ""),
                    o.optString("audioBase64", ""),
                    o.optString("format", "mp3"),
                    o.optString("voice", "coral"),
                    o.optString("model", ""),
                    o.optString("engine", ""),
                    o.optString("error", ""));
        } catch (Exception e) {
            return new VoiceTurnResult(false, "", "", "mp3", "coral", "", "", e.getMessage());
        }
    }

    public VoiceTurnResult requestVoiceTurn(Config cfg,
                                            String userPrompt,
                                            String voiceName,
                                            String languageTag,
                                            String systemPrompt) {
        if (cfg == null || !cfg.hasCloudBridge()) {
            return new VoiceTurnResult(false, "", "", "mp3", VoiceEngine.mapToStudioVoice(voiceName), "", "", "Cloud bridge not configured");
        }
        cancelled.set(false);
        HttpURLConnection conn = null;
        try {
            JSONObject payload = buildVoiceTurnPayload(voiceName, languageTag, systemPrompt, getHistorySnapshot(), userPrompt);
            conn = (HttpURLConnection) new URL(cfg.bridgeUrl + "/ai/voice-turn").openConnection();
            activeConnection.set(conn);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(45000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("User-Agent", "SourceHub/2.1.1");
            conn.setRequestProperty(CloudServices.BRIDGE_CLIENT_HEADER, cfg.bridgeClientSecret);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            if (cancelled.get()) {
                return new VoiceTurnResult(false, "", "", "mp3", VoiceEngine.mapToStudioVoice(voiceName), "", "", "Cancelled");
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
            VoiceTurnResult res = parseVoiceTurnResponse(sb.toString());
            if (!cancelled.get() && res.ok && !res.transcript.isEmpty()) {
                commitHistory(userPrompt, res.transcript, false);
            } else if (cancelled.get()) {
                commitHistory(userPrompt, res.transcript, true);
            }
            return res;
        } catch (Exception e) {
            return new VoiceTurnResult(false, "", "", "mp3", VoiceEngine.mapToStudioVoice(voiceName), "", "", e.getMessage());
        } finally {
            activeConnection.compareAndSet(conn, null);
            if (conn != null) conn.disconnect();
        }
    }

    public static String extractImageQuery(String text) {
        return WebSearchAndImageClient.extractImageQuery(text);
    }


    public static final class SearchSource {
        public final String title;
        public final String url;
        public final String snippet;

        public SearchSource(String title, String url, String snippet) {
            this.title = title == null ? "" : title;
            this.url = url == null ? "" : url;
            this.snippet = snippet == null ? "" : snippet;
        }
    }

    public static List<SearchSource> runLiveDeepSearch(String query, int maxSources) {
        List<SearchSource> sources = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) return sources;
        int limit = Math.max(1, Math.min(8, maxSources));
        try {
            String encoded = URLEncoder.encode(query.trim(), "UTF-8");
            URL url = new URL("https://en.wikipedia.org/w/api.php?action=query&list=search&format=json&srlimit=" + limit + "&srsearch=" + encoded);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(6500);
            conn.setRequestProperty("User-Agent", WebSearchAndImageClient.USER_AGENT);
            if (conn.getResponseCode() == 200) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                JSONObject root = new JSONObject(sb.toString());
                JSONObject q = root.optJSONObject("query");
                JSONArray arr = q != null ? q.optJSONArray("search") : null;
                if (arr != null) {
                    for (int i = 0; i < arr.length() && sources.size() < limit; i++) {
                        JSONObject item = arr.getJSONObject(i);
                        String title = item.optString("title", "");
                        String snip = item.optString("snippet", "").replaceAll("<[^>]+>", "");
                        String pageUrl = "https://en.wikipedia.org/wiki/" + title.replace(" ", "_");
                        sources.add(new SearchSource(title, pageUrl, snip));
                    }
                }
            }
            conn.disconnect();
        } catch (Exception ignored) {}
        return sources;
    }

    public static String formatDeepSearchContext(List<SearchSource> sources) {
        if (sources == null || sources.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("\n\nLive DeepSearch Sources (" + sources.size() + "):\n");
        for (int i = 0; i < sources.size(); i++) {
            SearchSource src = sources.get(i);
            sb.append(i + 1).append(". ").append(src.title).append(" — ").append(src.url);
            if (!src.snippet.isEmpty()) sb.append("\n   ").append(src.snippet);
            sb.append("\n");
        }
        return sb.toString();
    }

    public static String fetchPublicImageUrl(String query) {
        WebSearchAndImageClient.ImageResult res = WebSearchAndImageClient.fetchWebImage(query);
        return res.ok ? res.imageUrl : "";
    }

    public static String sanitizeConversationalReply(String reply) {
        if (reply == null) return "";
        String s = reply.trim();
        s = s.replaceFirst("(?i)^(here is a summary:?|certainly!?|of course!?|as an ai[^.]*\\.)\\s*", "");
        return s.trim();
    }

    private static void emitWholeReply(String text, ReasoningCallback cb) {
        if (cb == null || text == null || text.trim().isEmpty()) return;
        SentenceChunker chunker = new SentenceChunker();
        for (String s : chunker.feed(text)) cb.onSentence(s);
        String rem = chunker.flush();
        if (!rem.isEmpty()) cb.onSentence(rem);
    }

    private static final class HttpTransport implements Transport {
        private final AtomicReference<HttpURLConnection> activeRef;

        HttpTransport(AtomicReference<HttpURLConnection> activeRef) {
            this.activeRef = activeRef;
        }

        @Override
        public String streamCloud(Config cfg, String systemPrompt, List<Turn> history, String userPrompt,
                                  List<ChatAttachment> attachments, AtomicBoolean cancelled,
                                  SentenceChunker chunker, ReasoningCallback cb) throws Exception {
            if (cfg.usesCloudBridge()) {
                return streamOpenAiCompatible(cfg, systemPrompt, history, userPrompt, attachments, cancelled, chunker, cb);
            }
            switch (cfg.cloudProvider) {
                case ANTHROPIC:
                    return streamAnthropic(cfg, systemPrompt, history, userPrompt, attachments, cancelled, chunker, cb);
                case GEMINI:
                    return streamGemini(cfg, systemPrompt, history, userPrompt, attachments, cancelled, chunker, cb);
                case OPENAI:
                case OPENROUTER:
                default:
                    return streamOpenAiCompatible(cfg, systemPrompt, history, userPrompt, attachments, cancelled, chunker, cb);
            }
        }

        private String streamOpenAiCompatible(Config cfg, String systemPrompt, List<Turn> history, String userPrompt,
                                              List<ChatAttachment> attachments, AtomicBoolean cancelled,
                                              SentenceChunker chunker, ReasoningCallback cb) throws Exception {
            String endpoint = cfg.usesCloudBridge()
                    ? (cfg.bridgeUrl + "/ai/chat")
                    : ((cfg.cloudProvider == CloudProvider.OPENAI && !cfg.customOpenAiBaseUrl.isEmpty())
                        ? cfg.customOpenAiBaseUrl : cfg.cloudProvider.defaultEndpoint);
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", systemPrompt));
            for (Turn t : history) {
                msgs.put(new JSONObject().put("role", t.role).put("content", t.content));
            }

            JSONArray multi = new JSONArray();
            boolean hasVisionImage = false;
            multi.put(new JSONObject().put("type", "text").put("text", userPrompt));
            for (ChatAttachment a : attachments) {
                if (a.isImage() && !a.base64Image.isEmpty()) {
                    hasVisionImage = true;
                    multi.put(new JSONObject()
                            .put("type", "image_url")
                            .put("image_url", new JSONObject().put("url", "data:" + a.mimeType + ";base64," + a.base64Image)));
                }
            }
            msgs.put(new JSONObject().put("role", "user").put("content", hasVisionImage ? multi : userPrompt));

            JSONObject payload = new JSONObject()
                    .put("model", cfg.effectiveCloudModel())
                    .put("stream", true)
                    .put("messages", msgs);

            HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
            activeRef.set(conn);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(45000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("User-Agent", "SourceHub/2.1.1");
            if (cfg.usesCloudBridge()) {
                conn.setRequestProperty(CloudServices.BRIDGE_CLIENT_HEADER, cfg.bridgeClientSecret);
            } else {
                conn.setRequestProperty("Authorization", "Bearer " + cfg.cloudApiKey);
                if (cfg.cloudProvider == CloudProvider.OPENROUTER) {
                    conn.setRequestProperty("X-Title", "SourceHub");
                }
            }
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }

            StringBuilder full = new StringBuilder();
            if (conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while (!cancelled.get() && (line = br.readLine()) != null) {
                        if (!line.startsWith("data:")) continue;
                        String data = line.substring(5).trim();
                        if (data.isEmpty() || "[DONE]".equals(data)) break;
                        try {
                            JSONObject chunk = new JSONObject(data);
                            JSONArray choices = chunk.optJSONArray("choices");
                            if (choices != null && choices.length() > 0) {
                                JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                                if (delta != null) {
                                    String tok = delta.optString("content", "");
                                    if (!tok.isEmpty()) emitToken(tok, full, chunker, cb);
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                }
                if (!cancelled.get()) flushRemaining(chunker, cb);
            }
            activeRef.compareAndSet(conn, null);
            conn.disconnect();
            return full.toString().trim();
        }

        private String streamAnthropic(Config cfg, String systemPrompt, List<Turn> history, String userPrompt,
                                       List<ChatAttachment> attachments, AtomicBoolean cancelled,
                                       SentenceChunker chunker, ReasoningCallback cb) throws Exception {
            JSONArray msgs = new JSONArray();
            for (Turn t : history) {
                msgs.put(new JSONObject().put("role", t.role).put("content", t.content));
            }
            msgs.put(new JSONObject().put("role", "user").put("content", userPrompt));
            JSONObject payload = new JSONObject()
                    .put("model", cfg.effectiveCloudModel())
                    .put("max_tokens", 1024)
                    .put("stream", true)
                    .put("system", systemPrompt)
                    .put("messages", msgs);

            HttpURLConnection conn = (HttpURLConnection) new URL(CloudProvider.ANTHROPIC.defaultEndpoint).openConnection();
            activeRef.set(conn);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(45000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("x-api-key", cfg.cloudApiKey);
            conn.setRequestProperty("anthropic-version", "2023-06-01");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }

            StringBuilder full = new StringBuilder();
            if (conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while (!cancelled.get() && (line = br.readLine()) != null) {
                        if (!line.startsWith("data:")) continue;
                        String data = line.substring(5).trim();
                        if (data.isEmpty()) continue;
                        try {
                            JSONObject chunk = new JSONObject(data);
                            JSONObject delta = chunk.optJSONObject("delta");
                            if (delta != null && "text_delta".equals(delta.optString("type"))) {
                                String tok = delta.optString("text", "");
                                if (!tok.isEmpty()) emitToken(tok, full, chunker, cb);
                            }
                        } catch (Exception ignored) {}
                    }
                }
                if (!cancelled.get()) flushRemaining(chunker, cb);
            }
            activeRef.compareAndSet(conn, null);
            conn.disconnect();
            return full.toString().trim();
        }

        private String streamGemini(Config cfg, String systemPrompt, List<Turn> history, String userPrompt,
                                    List<ChatAttachment> attachments, AtomicBoolean cancelled,
                                    SentenceChunker chunker, ReasoningCallback cb) throws Exception {
            String urlStr = CloudProvider.GEMINI.defaultEndpoint + cfg.effectiveCloudModel()
                    + ":streamGenerateContent?alt=sse&key=" + URLEncoder.encode(cfg.cloudApiKey, "UTF-8");
            JSONArray contents = new JSONArray();
            for (Turn t : history) {
                String gRole = "assistant".equals(t.role) ? "model" : "user";
                contents.put(new JSONObject().put("role", gRole)
                        .put("parts", new JSONArray().put(new JSONObject().put("text", t.content))));
            }
            contents.put(new JSONObject().put("role", "user")
                    .put("parts", new JSONArray().put(new JSONObject().put("text", userPrompt))));
            JSONObject payload = new JSONObject()
                    .put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", systemPrompt))))
                    .put("contents", contents);

            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            activeRef.set(conn);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(45000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }

            StringBuilder full = new StringBuilder();
            if (conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while (!cancelled.get() && (line = br.readLine()) != null) {
                        if (!line.startsWith("data:")) continue;
                        String data = line.substring(5).trim();
                        if (data.isEmpty()) continue;
                        try {
                            JSONObject chunk = new JSONObject(data);
                            JSONArray cands = chunk.optJSONArray("candidates");
                            if (cands != null && cands.length() > 0) {
                                JSONObject content = cands.getJSONObject(0).optJSONObject("content");
                                JSONArray parts = content != null ? content.optJSONArray("parts") : null;
                                if (parts != null && parts.length() > 0) {
                                    String tok = parts.getJSONObject(0).optString("text", "");
                                    if (!tok.isEmpty()) emitToken(tok, full, chunker, cb);
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                }
                if (!cancelled.get()) flushRemaining(chunker, cb);
            }
            activeRef.compareAndSet(conn, null);
            conn.disconnect();
            return full.toString().trim();
        }

        @Override
        public List<String> discoverOllamaModels(String ollamaBaseUrl) {
            return new OllamaClient(ollamaBaseUrl, "", "").discoverModels();
        }

        @Override
        public String streamOllama(String ollamaBaseUrl, String model, String systemPrompt, List<Turn> history,
                                   String userPrompt, AtomicBoolean cancelled,
                                   SentenceChunker chunker, ReasoningCallback cb) throws Exception {
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", systemPrompt));
            for (Turn t : history) {
                msgs.put(new JSONObject().put("role", t.role).put("content", t.content));
            }
            msgs.put(new JSONObject().put("role", "user").put("content", userPrompt));
            JSONObject payload = new JSONObject()
                    .put("model", model)
                    .put("stream", true)
                    .put("messages", msgs);

            HttpURLConnection conn = (HttpURLConnection) new URL(ollamaBaseUrl + "/api/chat").openConnection();
            activeRef.set(conn);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(3500);
            conn.setReadTimeout(45000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }

            StringBuilder full = new StringBuilder();
            if (conn.getResponseCode() == 200) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while (!cancelled.get() && (line = br.readLine()) != null) {
                        if (line.trim().isEmpty()) continue;
                        JSONObject chunk = new JSONObject(line);
                        JSONObject msg = chunk.optJSONObject("message");
                        if (msg != null) {
                            String tok = msg.optString("content", "");
                            if (!tok.isEmpty()) emitToken(tok, full, chunker, cb);
                        }
                        if (chunk.optBoolean("done", false)) break;
                    }
                }
                if (!cancelled.get()) flushRemaining(chunker, cb);
            }
            activeRef.compareAndSet(conn, null);
            conn.disconnect();
            return full.toString().trim();
        }

        private static void emitToken(String tok, StringBuilder full, SentenceChunker chunker, ReasoningCallback cb) {
            full.append(tok);
            if (cb != null) cb.onToken(tok);
            for (String sentence : chunker.feed(tok)) {
                if (cb != null) cb.onSentence(sentence);
            }
        }

        private static void flushRemaining(SentenceChunker chunker, ReasoningCallback cb) {
            String rem = chunker.flush();
            if (!rem.isEmpty() && cb != null) cb.onSentence(rem);
        }
    }
}
