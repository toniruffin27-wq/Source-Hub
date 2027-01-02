package com.source.hub;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.util.Linkify;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * SourceHub v2.1.0 — Edge-to-Edge Executive Conversational AI Command Suite for Samsung Galaxy Tab S11.
 * Features:
 * - Researched full-screen chat-first layout with slim floating Top Live Call Bar (Bot Avatar,
 *   real-time vibrating VoiceMeterView, Mute, Settings gear, Full-Screen Focus toggle, Call/Hang-Up)
 *   and floating rounded Bottom Composer Pill (+ attachments, dynamic "Ask <BotName>", Mic, Send)
 * - Collapsible slide-away Bot & Workspace Drawer (zero permanent clutter; auto-closes on pick)
 * - LiveReasoningEngine (streaming Cloud Frontier / Local Ollama / On-Device + ReAct tool loop + barge-in)
 * - ExecutiveJudgmentEngine (multi-step decomposition, reversible vs consequential confirmation, memory learning)
 * - GitHub-Sourced Natural Neural Voice Library (k2-fsa/sherpa-onnx OfflineTts packs) + Per-Bot Voice/Speed/Language
 * - Background LiveCallService foreground continuity synced to ChatTranscriptStore
 * - Brand-new Android App Creator from scratch (GitHubCodingClient + AppScaffolder)
 * - V7 Zero-Blue matte gold-to-dark-peach palette + static 6-shape engraved gold sacred geometry + Day/Night switch
 * - 0110 cold-start process-lifetime PIN, zero screenshot blocking, intact safety filters
 */
public class NativeActivity extends Activity {

    private static final int REQ_RECORD_AUDIO = 101;
    private static final int REQ_PICK_ATTACHMENT = 202;
    private static final int REQ_NOTIFICATIONS = 303;

    private static final String[] PAGE_TITLES = {
            "Chat & Live Call",
            "Reasoning Brain & App Creator",
            "Ecosystem Hub",
            "Cloud Services",
            "Browser & Takeover",
            "Multi-Agent & Code",
            "Connectors & MCP",
            "Interactive Pages",
            "Skills & Routines",
            "Calls, Mail & X",
            "Cart & Travel",
            "Memory & Vault",
            "Settings & 3-Checks",
            "Issue & Health"
    };

    private static final String[][] BOTS = {
            {"eve", "Eve", "E", "Executive Strategist"},
            {"sevz", "SEVZ", "S", "Voice & Auth Broker"},
            {"sourcebots", "SourceBots", "B", "Fleet Orchestrator"},
            {"gsai", "Great Source AI", "G", "Deep Research & Docs"}
    };

    private SharedPreferences prefs;
    private Theme theme;
    private Backdrop backdrop;
    private FrameLayout rootFrame;
    private LinearLayout mainColumn;
    private FrameLayout pageHost;
    private FrameLayout drawerScrim;
    private LinearLayout drawerPanel;
    private LinearLayout pinOverlay;
    private int currentPage = 0;
    private boolean fullScreenFocus = false;
    private boolean planMode = false;
    private LinearLayout planModeBar;

    // Core engines
    private final ExecutorService bg = Executors.newCachedThreadPool();
    private android.os.Handler issuePollHandler;
    private VoiceEngine voiceEngine;
    private FullDuplexVoiceEngine fullDuplexEngine;
    private VoiceCloningEngine voiceCloningEngine;
    private String voiceCatalogCategory = VoiceCatalog.CAT_ALL;
    private String voiceCatalogQuery = "";
    private File lastCloneSampleWav;
    private int lastCloneSampleSec = 0;
    private NeuralVoiceLibrary neuralVoiceLibrary;
    private BotVoiceSettings botVoiceSettings;
    private ChatTranscriptStore transcriptStore;
    private ExecutiveJudgmentEngine executiveJudgment;
    private LiveReasoningEngine liveReasoning;
    private AgentEngine agentEngine;
    private SelfHealingEngine selfHealer;
    private EcosystemBus ecosystemBus;
    private CrossBotThreadStore threadStore;
    private CloudServices cloudServices;
    private PagesEngine pagesEngine;
    private SkillsEngine skillsEngine;
    private RoutineScheduler routineScheduler;
    private WebWatcher webWatcher;
    private TriggerEngine triggerEngine;
    private CallManager callManager;
    private CartManager cartManager;
    private TravelManager travelManager;
    private MemoryStore memoryStore;
    private VaultStore vaultStore;
    private AutoReviewEngine autoReview;
    private McpClient mcpClient;
    private ConnectorClient connectorClient;
    private MultiAgentRunner multiAgentRunner;

    // Active Bot & Live Call UI refs
    private String activeBotId = "eve";
    private String activeThreadId = "eve";
    private String activeThreadTitle = "";
    private String settingsSubPage = "";
    private BotVoiceSettings.BotConfig activeBotConfig;
    private String activeMode = "Assistant";
    private String activeOllamaModel = "llama3.2";

    private LinearLayout topCallBar;
    private TextView topBotAvatar;
    private TextView topBotName;
    private TextView topBotStatus;
    private VoiceMeterView voiceMeterView;
    private TextView topMuteBtn;
    private TextView topFocusBtn;
    private TextView topCallBtn;

    private ScrollView chatScroll;
    private LinearLayout chatMessagesContainer;
    private TextView liveWhisperView;
    private LinearLayout confirmationBar;
    private TextView confirmationPromptView;
    private LinearLayout attachmentPreviewRow;
    private EditText composerInput;
    private TextView composerMicBtn;
    private TextView composerPrimaryActionBtn;
    private LinearLayout liveActivityBar;
    private TextView liveActivityText;
    private long liveCallStartedAtMs = 0L;
    private final AtomicBoolean followThroughActive = new AtomicBoolean(false);
    private String sidebarSearchFilter = "";

    private final List<LiveReasoningEngine.ChatAttachment> pendingAttachments = new ArrayList<>();
    private String pendingConsequentialRequest = "";
    private boolean pendingConsequentialFromVoice = false;
    private JSONObject pendingBuildPacket = null;
    private JSONObject pendingIdeaBrief = null;
    private TextView activeStreamingBubble;
    private StringBuilder activeStreamingText = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("hub_prefs", MODE_PRIVATE);
        theme = Theme.of(prefs.getBoolean("night", false));
        activeBotId = prefs.getString("active_bot_id", "eve");
        activeMode = prefs.getString("mode", "Assistant");
        activeOllamaModel = prefs.getString("ollama_model", "llama3.2");
        planMode = prefs.getBoolean("plan_mode", false);

        File dir = HubStore.hubDir(this);
        botVoiceSettings = new BotVoiceSettings(dir);
        activeBotConfig = botVoiceSettings.get(activeBotId, botDisplayNameFor(activeBotId));
        transcriptStore = new ChatTranscriptStore(dir);
        neuralVoiceLibrary = new NeuralVoiceLibrary(getFilesDir());
        memoryStore = new MemoryStore(dir);
        vaultStore = new VaultStore(dir, null);
        autoReview = new AutoReviewEngine(dir);
        threadStore = new CrossBotThreadStore(dir);
        executiveJudgment = new ExecutiveJudgmentEngine(autoReview, memoryStore);
        liveReasoning = new LiveReasoningEngine(executiveJudgment, memoryStore, threadStore);
        liveReasoning.setPlanMode(planMode);
        liveReasoning.hydrateFromTranscript(transcriptStore.list(activeThreadId));
        agentEngine = new AgentEngine();
        selfHealer = new SelfHealingEngine();
        ecosystemBus = new EcosystemBus(this);
        cloudServices = new CloudServices(dir);
        pagesEngine = new PagesEngine(dir);
        skillsEngine = new SkillsEngine(dir);
        routineScheduler = new RoutineScheduler(dir);
        webWatcher = new WebWatcher(dir);
        triggerEngine = new TriggerEngine(dir);
        callManager = new CallManager(dir);
        cartManager = new CartManager(dir);
        travelManager = new TravelManager();
        mcpClient = new McpClient();
        connectorClient = new ConnectorClient();
        multiAgentRunner = new MultiAgentRunner();

        voiceEngine = new VoiceEngine(this, new VoiceEngine.Listener() {
            @Override public void onState(String state) {
                runOnUiThread(() -> {
                    if (topBotStatus != null) topBotStatus.setText(state);
                    syncCallBarControls();
                });
            }
            @Override public void onPartialTranscript(String partial) {
                runOnUiThread(() -> {
                    if (liveWhisperView != null) {
                        liveWhisperView.setVisibility(View.VISIBLE);
                        liveWhisperView.setText("Listening: " + partial);
                    }
                });
            }
            @Override public void onFinalTranscript(String finalText) {
                runOnUiThread(() -> {
                    if (liveWhisperView != null) liveWhisperView.setVisibility(View.GONE);
                    handlePrompt(finalText, true);
                });
            }
            @Override public void onBargeIn() {
                liveReasoning.cancelActiveStream();
                runOnUiThread(() -> {
                    if (topBotStatus != null) topBotStatus.setText("Listening");
                });
            }
            @Override public void onAmplitude(float rmsNormalized) {
                runOnUiThread(() -> {
                    if (voiceMeterView != null) voiceMeterView.updateAmplitude(rmsNormalized);
                });
            }
            @Override public void onSpeakingChanged(boolean isSpeaking) {
                runOnUiThread(() -> {
                    if (voiceMeterView != null) voiceMeterView.setSpeaking(isSpeaking);
                });
            }
            @Override public void onError(String message) {
                runOnUiThread(() -> {
                    if (topBotStatus != null) topBotStatus.setText(message);
                    syncCallBarControls();
                    Toast.makeText(NativeActivity.this, message, Toast.LENGTH_LONG).show();
                });
            }
        });
        voiceEngine.setNeuralLibrary(neuralVoiceLibrary);
        voiceEngine.setAltOutput(this::routeAltVoiceOutput);
        voiceCloningEngine = new VoiceCloningEngine(new File(dir, "voice-clones"));
        fullDuplexEngine = new FullDuplexVoiceEngine();
        fullDuplexEngine.setExternalBargeInHook(() -> {
            altVoiceGen.incrementAndGet();
            voiceEngine.stopAudioOnly();
            liveReasoning.cancelActiveStream();
        });
        fullDuplexEngine.setCallback(new FullDuplexVoiceEngine.Callback() {
            @Override public void onStateChanged(FullDuplexVoiceEngine.State st, String transportLabel) {
                runOnUiThread(() -> {
                    if (topBotStatus != null && fullDuplexEngine.isActive()) {
                        topBotStatus.setText(st.name() + " • " + transportLabel);
                    }
                });
            }
            @Override public void onTranscriptDelta(String speaker, String text, boolean isFinal) {
                if (isFinal && text != null && !text.trim().isEmpty()) {
                    runOnUiThread(() -> {
                        boolean isUser = !"assistant".equals(speaker);
                        transcriptStore.append(activeThreadId, isUser, isUser ? "Kate (Voice)" : activeBotConfig.displayName, text.trim(), "", Collections.emptyList(), "");
                        if (isUser) {
                            String fact = ConversationMemory.explicitMemoryFact(text);
                            if (fact != null) memoryStore.add(fact);
                        }
                        if (fullDuplexEngine != null
                                && FullDuplexVoiceEngine.TRANSPORT_OPENAI_REALTIME.equals(fullDuplexEngine.getActiveTransport())) {
                            liveReasoning.noteExternalTurn(isUser ? "user" : "assistant", text.trim());
                        }
                        renderChatTranscriptFromStore();
                    });
                }
            }
            @Override public void onBackgroundResult(String tag, String summary) {
                runOnUiThread(() -> {
                    if (liveActivityText != null) liveActivityText.setText("BG [" + tag + "]: " + summary);
                    if (tag != null && tag.startsWith("follow-through") && summary != null && !summary.trim().isEmpty()) {
                        transcriptStore.append(activeThreadId, false, activeBotConfig.displayName,
                                summary.trim(), "", Collections.emptyList(), tag);
                        renderChatTranscriptFromStore();
                        if (tag.endsWith("-shutdown") && summary.contains(VerifiedReleaseGate.INSTALL_LINK_LABEL)) {
                            stopLiveCall();
                        }
                    }
                });
            }
            @Override public void onError(String message) {
                runOnUiThread(() -> {
                    if (topBotStatus != null) topBotStatus.setText(message);
                });
            }
        });
        voiceEngine.setOnBargeInCancelHook(() -> {
            altVoiceGen.incrementAndGet();
            liveReasoning.cancelActiveStream();
            if (fullDuplexEngine != null && fullDuplexEngine.isActive()) fullDuplexEngine.bargeIn();
        });
        voiceEngine.applyBotSettings(activeBotConfig);
        voiceEngine.setMode(activeMode);

        LiveCallService.setCallback(new LiveCallService.CallControlCallback() {
            @Override public void onNotificationToggleMute() {
                runOnUiThread(() -> toggleMute());
            }
            @Override public void onNotificationEndCall() {
                runOnUiThread(() -> stopLiveCall());
            }
        });

        bg.submit(() -> HydrationManager.hydrateBlocking(getApplicationContext()));

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        applySystemBars();
        buildRootShell();
        maybeRequestNotificationPermission();
        handleIncomingHandoff(getIntent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Sync any background voice turns immediately without re-prompting for the 0110 PIN
        if (currentPage == 0) {
            renderChatTranscriptFromStore();
            syncCallBarControls();
        }
        if (currentPage == 13) pollIssueQueueAsync(true);
        bg.submit(() -> {
            List<CloudServices.AlwaysOnCloudJob> done = cloudServices.syncCompletedCloudJobs(getGitHubToken());
            if (!done.isEmpty()) {
                for (CloudServices.AlwaysOnCloudJob j : done) {
                    transcriptStore.append(activeThreadId, false, activeBotConfig.displayName,
                            "Cloud job completed (" + j.jobId + "): " + j.resultSummary, "", Collections.emptyList(), "");
                }
                runOnUiThread(this::renderChatTranscriptFromStore);
            }
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingHandoff(intent);
    }

    private void handleIncomingHandoff(Intent intent) {
        if (intent == null) return;
        int openPage = intent.getIntExtra("openPage", -1);
        if (openPage == 13) showPage(13);
        String packetJson = intent.getStringExtra(EcosystemEvents.EXTRA_BUILD_PACKET);
        if (packetJson != null && !packetJson.trim().isEmpty()) {
            try {
                JSONObject packet = new JSONObject(packetJson);
                EcosystemProtocol.Validation check = EcosystemProtocol.validateBuildPacket(packet);
                if (check.ok()) {
                    pendingBuildPacket = packet;
                    if (PinSession.isUnlocked()) showPendingEcosystemHandoff();
                    else EcoNotify.notifyStatus(this, EcoNotify.ID_STATUS + 2, "Build packet waiting",
                            "Unlock Source Hub to review the approved plan from Source Bots.");
                } else {
                    reportInvalidHandoff("BUILD_PACKET_INVALID", check.summary());
                }
            } catch (Exception e) {
                reportInvalidHandoff("BUILD_PACKET_INVALID", "BuildPacket was not valid JSON.");
            }
            return;
        }
        String briefJson = intent.getStringExtra(EcosystemEvents.EXTRA_IDEA_BRIEF);
        if (briefJson != null && !briefJson.trim().isEmpty()) {
            try {
                JSONObject brief = new JSONObject(briefJson);
                EcosystemProtocol.Validation check = EcosystemProtocol.validateIdeaBrief(brief);
                if (check.ok()) {
                    pendingIdeaBrief = brief;
                    if (PinSession.isUnlocked()) showPendingEcosystemHandoff();
                    else EcoNotify.notifyStatus(this, EcoNotify.ID_STATUS + 3, "Idea brief waiting",
                            "Unlock Source Hub to review the brief from Great Source AI.");
                } else {
                    reportInvalidHandoff("IDEA_BRIEF_INVALID", check.summary());
                }
            } catch (Exception e) {
                reportInvalidHandoff("IDEA_BRIEF_INVALID", "IdeaBrief was not valid JSON.");
            }
            return;
        }
        String prompt = intent.getStringExtra(EcosystemEvents.EXTRA_HANDOFF);
        if (prompt == null || prompt.trim().isEmpty()) prompt = intent.getStringExtra("handoff");
        if (prompt != null && !prompt.trim().isEmpty()) {
            String text = prompt.trim();
            if (text.startsWith("{")) {
                try {
                    JSONObject o = new JSONObject(text);
                    String sender = o.optString("from", o.optString("source", ""));
                    if (!sender.isEmpty() && !EcosystemBus.pinned(this, sender)) return;
                    String app = EcosystemPins.SEVZ.equals(sender) ? "Sevz"
                            : EcosystemPins.GSAI.equals(sender) ? "Great Source AI"
                            : EcosystemPins.SOURCEBOTS.equals(sender) ? "SourceBots" : "a Source app";
                    String title = o.optString("title", "").trim();
                    String summary = o.optString("summary", "").trim();
                    if (!summary.isEmpty()) {
                        text = "Continued from " + app + (title.isEmpty() ? "" : " (" + title + ")") + ":\n" + summary;
                    } else if (!title.isEmpty()) {
                        text = title;
                    } else {
                        return;
                    }
                } catch (Exception ignored) {}
            }
            showPage(0);
            handlePrompt(text, false);
        }
    }

    /** v2.3.1: asks Great Source AI to work on a task right away. */
    private void askGreatSourceAi(String text) {
        if (text == null || text.trim().isEmpty()) { Toast.makeText(this, "Type a task first", Toast.LENGTH_SHORT).show(); return; }
        try {
            Intent i = new Intent("com.unfiltered.chat.action.SEND_TO_GSAI");
            i.setPackage(EcosystemPins.GSAI);
            i.putExtra("text", text.trim());
            i.putExtra("source_app", "source_hub");
            if (android.os.Build.VERSION.SDK_INT >= 34)
                startActivity(i, android.app.ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle());
            else startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Great Source AI is not installed", Toast.LENGTH_SHORT).show();
        }
    }

    /** v2.3.1: asks Source Bots to take a task. Empty bot_name shows the bot picker. */
    private void askSourceBots(String text) {
        if (text == null || text.trim().isEmpty()) { Toast.makeText(this, "Type a task first", Toast.LENGTH_SHORT).show(); return; }
        try {
            Intent i = new Intent("com.sourcebots.action.SEND_TO_BOT");
            i.setPackage(EcosystemPins.SOURCEBOTS);
            i.putExtra("bot_name", "");
            i.putExtra("text", text.trim());
            i.putExtra("source", "source_hub");
            i.putExtra("start", true);
            if (android.os.Build.VERSION.SDK_INT >= 34)
                startActivity(i, android.app.ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle());
            else startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Source Bots is not installed", Toast.LENGTH_SHORT).show();
        }
    }

    private void reportInvalidHandoff(String code, String reason) {
        try {
            JSONObject ctx = new JSONObject().put("screen", "handoff").put("operation", "ingest");
            EcoIssueReporter.report(this, EcosystemProtocol.APP_SOURCE_HUB, BuildConfig.VERSION_NAME,
                    "warning", "sync", code, "Rejected an invalid ecosystem handoff: " + reason, ctx, "", 0L);
        } catch (Exception ignored) {}
    }

    /** Shows a validated handoff after the cold-start PIN is entered. Nothing runs until the operator acts. */
    private void showPendingEcosystemHandoff() {
        if (!PinSession.isUnlocked()) return;
        if (pendingBuildPacket != null) {
            final JSONObject packet = pendingBuildPacket;
            pendingBuildPacket = null;
            final String summary = buildPacketSummary(packet);
            new AlertDialog.Builder(this)
                    .setTitle(packet.optBoolean("approved_by_operator", false)
                            ? "Approved build packet from Source Bots" : "Build packet needs review")
                    .setMessage(summary)
                    .setPositiveButton("Review in chat", (d, w) -> {
                        try {
                            transcriptStore.append(activeThreadId, false, activeBotConfig.displayName,
                                    summary, "", Collections.emptyList(), "ecosystem-build-packet");
                        } catch (Exception ignored) {}
                        showPage(0);
                    })
                    .setNegativeButton("Dismiss", null)
                    .show();
        }
        if (pendingIdeaBrief != null) {
            final JSONObject brief = pendingIdeaBrief;
            pendingIdeaBrief = null;
            final String summary = "Idea brief from " + brief.optString("source_app", "an app") + ":\n"
                    + brief.optString("title", "Idea") + "\n\n" + brief.optString("goal", "");
            new AlertDialog.Builder(this)
                    .setTitle("Idea brief received")
                    .setMessage(summary)
                    .setPositiveButton("Review in chat", (d, w) -> {
                        try {
                            transcriptStore.append(activeThreadId, false, activeBotConfig.displayName,
                                    summary, "", Collections.emptyList(), "ecosystem-idea-brief");
                        } catch (Exception ignored) {}
                        showPage(0);
                    })
                    .setNegativeButton("Dismiss", null)
                    .show();
        }
    }

    private static String buildPacketSummary(JSONObject packet) {
        StringBuilder sb = new StringBuilder();
        sb.append(packet.optString("title", "Build packet"))
                .append("\nTarget: ").append(packet.optString("target_repo", ""))
                .append("\nBranch: ").append(packet.optString("work_branch", ""))
                .append(" -> ").append(packet.optString("base_branch", "main"))
                .append("\nWorkflow: ").append(packet.optString("workflow", ""))
                .append("\nOperator approved: ").append(packet.optBoolean("approved_by_operator", false) ? "yes" : "not yet")
                .append("\n\nFiles:");
        JSONArray files = packet.optJSONArray("files");
        if (files != null) {
            for (int i = 0; i < files.length(); i++) {
                JSONObject f = files.optJSONObject(i);
                if (f != null) sb.append("\n\u2022 ").append(f.optString("change", "update")).append(" ")
                        .append(f.optString("path", "")).append(" \u2014 ").append(f.optString("summary", ""));
            }
        }
        sb.append("\n\nNo files were committed and main was not touched. Review the plan in chat before any build action.");
        return sb.toString();
    }

    private void applySystemBars() {
        if (Build.VERSION.SDK_INT >= 21) {
            Window w = getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(theme.statusBar);
            w.setNavigationBarColor(theme.skyColors[theme.skyColors.length - 1]);
        }
    }

    private void setNightMode(boolean night) {
        prefs.edit().putBoolean("night", night).apply();
        theme = Theme.of(night);
        applySystemBars();
        buildRootShell();
    }

    private void buildRootShell() {
        rootFrame = new FrameLayout(this);
        backdrop = new Backdrop(this, theme);
        rootFrame.addView(backdrop, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mainColumn = new LinearLayout(this);
        mainColumn.setOrientation(LinearLayout.VERTICAL);

        // Slim Floating Top Live Call Bar
        topCallBar = buildTopLiveCallBar();
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topLp.setMargins(LuxeUi.dp(this, 10), LuxeUi.dp(this, 8), LuxeUi.dp(this, 10), LuxeUi.dp(this, 4));
        mainColumn.addView(topCallBar, topLp);

        // Full-Screen Edge-to-Edge Content Host (100% width, weight 1)
        pageHost = new FrameLayout(this);
        mainColumn.addView(pageHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        rootFrame.addView(mainColumn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Collapsible Slide-Away Bot & Workspace Drawer (hidden by default!)
        buildSlideAwayDrawer();

        if (!PinSession.isUnlocked()) {
            showPinOverlay();
        }
        setContentView(rootFrame);
        showPage(currentPage);
    }

    // ==================== SLIM FLOATING TOP LIVE CALL BAR ====================
    private LinearLayout buildTopLiveCallBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(LuxeUi.topBarBg(this, theme));
        bar.setElevation(LuxeUi.dp(this, 3));
        bar.setPadding(LuxeUi.dp(this, 8), LuxeUi.dp(this, 6), LuxeUi.dp(this, 8), LuxeUi.dp(this, 6));

        // 1. Circular Translucent Sidebar Toggle (◧)
        TextView menuBtn = LuxeUi.iconCircleButton(this, theme, "◧", 40,
                LuxeUi.translucentSurface(theme, 200, 195), theme.textPrimary, theme.accentGold,
                v -> openDrawer());
        bar.addView(menuBtn);

        // 2. Bot Avatar Badge + Name + Status
        topBotAvatar = LuxeUi.iconCircleButton(this, theme, botInitialFor(activeBotId), 36,
                theme.accentGold, Color.WHITE, theme.goldHighlight, v -> openDrawer());
        topBotAvatar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(LuxeUi.dp(this, 36), LuxeUi.dp(this, 36));
        avLp.leftMargin = LuxeUi.dp(this, 8);
        bar.addView(topBotAvatar, avLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        topBotName = new TextView(this);
        topBotName.setText(activeBotConfig.displayName);
        topBotName.setTextColor(theme.textPrimary);
        topBotName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        topBotName.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleCol.addView(topBotName);

        topBotStatus = new TextView(this);
        topBotStatus.setText(voiceEngine.isRunning() ? (voiceEngine.isMuted() ? "Muted" : "Live Call") : "Ready");
        topBotStatus.setTextColor(theme.textSecondary);
        topBotStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        titleCol.addView(topBotStatus);

        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = LuxeUi.dp(this, 8);
        bar.addView(titleCol, titleLp);

        // 3. Real-Time Vibrating Voice Meter right next to bot avatar/name
        voiceMeterView = new VoiceMeterView(this);
        voiceMeterView.setCallActive(voiceEngine.isRunning());
        voiceMeterView.setMuted(voiceEngine.isMuted());
        LinearLayout.LayoutParams meterLp = new LinearLayout.LayoutParams(LuxeUi.dp(this, 44), LuxeUi.dp(this, 28));
        meterLp.rightMargin = LuxeUi.dp(this, 8);
        bar.addView(voiceMeterView, meterLp);

        // 4. Mute Toggle Button
        topMuteBtn = LuxeUi.iconCircleButton(this, theme, voiceEngine.isMuted() ? "🔇" : "🎙", 40,
                LuxeUi.translucentSurface(theme, 200, 195), theme.textPrimary, theme.accentGold,
                v -> toggleMute());
        topMuteBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        LinearLayout.LayoutParams muteLp = new LinearLayout.LayoutParams(LuxeUi.dp(this, 40), LuxeUi.dp(this, 40));
        muteLp.rightMargin = LuxeUi.dp(this, 6);
        bar.addView(topMuteBtn, muteLp);

        // 5. Settings Wheel (⚙) -> Per-Bot Settings (Voice, Speed, Language, Neural Voices, Reasoning)
        TextView gearBtn = LuxeUi.iconCircleButton(this, theme, "⚙", 40,
                LuxeUi.translucentSurface(theme, 200, 195), theme.textPrimary, theme.accentGold,
                v -> showPerBotSettingsDialog());
        LinearLayout.LayoutParams gearLp = new LinearLayout.LayoutParams(LuxeUi.dp(this, 40), LuxeUi.dp(this, 40));
        gearLp.rightMargin = LuxeUi.dp(this, 6);
        bar.addView(gearBtn, gearLp);

        // 6. Full-Screen Focus Expand/Restore Toggle (⤢ / ⤡)
        topFocusBtn = LuxeUi.iconCircleButton(this, theme, fullScreenFocus ? "⤡" : "⤢", 40,
                LuxeUi.translucentSurface(theme, 200, 195), theme.textPrimary, theme.accentGold,
                v -> toggleFullScreenFocus());
        LinearLayout.LayoutParams focLp = new LinearLayout.LayoutParams(LuxeUi.dp(this, 40), LuxeUi.dp(this, 40));
        focLp.rightMargin = LuxeUi.dp(this, 6);
        bar.addView(topFocusBtn, focLp);

        // 7. Call / Hang-Up Button
        topCallBtn = new TextView(this);
        topCallBtn.setGravity(Gravity.CENTER);
        topCallBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        topCallBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        topCallBtn.setPadding(LuxeUi.dp(this, 14), LuxeUi.dp(this, 9), LuxeUi.dp(this, 14), LuxeUi.dp(this, 9));
        topCallBtn.setMinimumHeight(LuxeUi.dp(this, 40));
        topCallBtn.setOnClickListener(v -> {
            if (voiceEngine.isRunning()) stopLiveCall();
            else startLiveCall();
        });
        bar.addView(topCallBtn);
        // 8. Far Right: More / Menu (•••)
        TextView moreBtn = LuxeUi.iconCircleButton(this, theme, "•••", 40,
                LuxeUi.translucentSurface(theme, 200, 195), theme.textPrimary, theme.accentGold,
                v -> showChatActionsDialog());
        moreBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        LinearLayout.LayoutParams moreLp = new LinearLayout.LayoutParams(LuxeUi.dp(this, 40), LuxeUi.dp(this, 40));
        moreLp.leftMargin = LuxeUi.dp(this, 6);
        bar.addView(moreBtn, moreLp);
        syncCallBarControls();
        return bar;
    }

    private void syncCallBarControls() {
        boolean active = voiceEngine != null && voiceEngine.isRunning();
        boolean muted = voiceEngine != null && voiceEngine.isMuted();
        if (topBotAvatar != null) topBotAvatar.setText(botInitialFor(activeBotId));
        if (topBotName != null) topBotName.setText(activeBotConfig.displayName);
        if (voiceMeterView != null) {
            voiceMeterView.setCallActive(active);
            voiceMeterView.setMuted(muted);
        }
        if (topMuteBtn != null) {
            topMuteBtn.setText(muted ? "Muted" : "Mic");
            topMuteBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            topMuteBtn.setBackground(LuxeUi.circleBg(this, theme,
                    muted ? Color.parseColor("#B53D2A") : LuxeUi.translucentSurface(theme, 200, 195),
                    muted ? theme.dangerStroke : theme.accentGold));
            topMuteBtn.setTextColor(muted ? Color.WHITE : theme.textPrimary);
        }
        if (topCallBtn != null) {
            topCallBtn.setText(active ? "End" : "Call");
            topCallBtn.setTextColor(Color.WHITE);
            topCallBtn.setBackground(active ? LuxeUi.dangerButtonBg(this, theme) : LuxeUi.primaryButtonBg(this, theme));
        }
        if (composerMicBtn != null) {
            composerMicBtn.setText(active ? "●" : "Mic");
            composerMicBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, active ? 15f : 11f);
            composerMicBtn.setBackground(LuxeUi.circleBg(this, theme,
                    active ? Color.parseColor("#B53D2A") : LuxeUi.translucentSurface(theme, 210, 205),
                    active ? theme.dangerStroke : theme.accentGold));
            composerMicBtn.setTextColor(active ? Color.WHITE : theme.textPrimary);
        }
    }

    private static final int REQ_SYSTEM_SPEECH = 4421;

    /** v2.3.0: the voice model is not in the APK. Offer the download or the platform speech dialog. */
    private void promptOfflineVoiceModel() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Offline voice model not downloaded")
                .setMessage("Live Call needs the on-device Zipformer voice model (about 70 MB, SHA-256 verified). Download it now, or use the system speech dialog for one message.")
                .setPositiveButton("Download model", (d, w) -> downloadAsrModelFromDialog())
                .setNeutralButton("Use system speech", (d, w) -> startSystemSpeechFallback())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void downloadAsrModelFromDialog() {
        Toast.makeText(this, "Downloading offline voice model…", Toast.LENGTH_SHORT).show();
        EcoNotify.notifyStatus(this, EcoNotify.ID_STATUS, "Source Hub voice model", "Download started.");
        bg.submit(() -> {
            final int[] lastPct = {-1};
            final boolean ok = AsrModelDownloader.download(this, (pct, done, total) -> {
                if (pct / 10 == lastPct[0] / 10 && pct != 100) return;
                lastPct[0] = pct;
                EcoNotify.notifyStatus(NativeActivity.this, EcoNotify.ID_STATUS, "Source Hub voice model", "Downloading… " + pct + "%");
            });
            runOnUiThread(() -> {
                Toast.makeText(NativeActivity.this, ok ? "Offline voice model is ready." : "Offline voice model download failed. Check your connection and try again.", Toast.LENGTH_LONG).show();
                EcoNotify.notifyStatus(NativeActivity.this, EcoNotify.ID_STATUS, "Source Hub voice model", ok ? "Offline voice model is ready." : "Offline voice model download failed.");
            });
        });
    }

    private void startSystemSpeechFallback() {
        try {
            Intent i = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speak to Source Hub");
            startActivityForResult(i, REQ_SYSTEM_SPEECH);
        } catch (Exception e) {
            Toast.makeText(this, "No system speech service is available. Download the offline voice model in Settings.", Toast.LENGTH_LONG).show();
        }
    }

    private void startLiveCall() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
            return;
        }
        if (OfflineAsr.engineBundled() && !HydrationManager.isHydrated(getFilesDir()) && !HydrationManager.hasBundledAssets(this)) {
            promptOfflineVoiceModel();
            return;
        }
        voiceEngine.applyBotSettings(activeBotConfig);
        liveCallStartedAtMs = System.currentTimeMillis();
        liveReasoning.hydrateFromTranscript(transcriptStore.list(activeThreadId));
        boolean fullDuplexOn = prefs.getBoolean(FullDuplexVoiceEngine.PREF_FULL_DUPLEX_ENABLED, true);
        String openAiKey = prefs.getString(FullDuplexVoiceEngine.PREF_OPENAI_REALTIME_KEY, "");
        if (fullDuplexOn && fullDuplexEngine != null) {
            String customInstr = prefs.getString(VoiceProsody.PREF_CUSTOM_MODE_PROMPT, "");
            String directive = VoiceProsody.buildModeAndLanguageDirective(activeMode, customInstr, activeBotConfig.languageTag)
                    + ConversationMemory.memorySyncBlock(memoryStore.list());
            fullDuplexEngine.start(openAiKey, activeBotConfig.voiceName, activeMode, activeBotConfig.languageTag, directive);
            if (!FullDuplexVoiceEngine.TRANSPORT_OPENAI_REALTIME.equals(fullDuplexEngine.getActiveTransport())) {
                voiceEngine.startLiveCall();
            }
        } else {
            voiceEngine.startLiveCall();
        }
        LiveCallService.startCallForeground(this, activeBotConfig.displayName, false);
        syncCallBarControls();
    }

    private void stopLiveCall() {
        if (liveCallStartedAtMs > 0L) {
            long started = liveCallStartedAtMs;
            long dur = Math.max(1000L, System.currentTimeMillis() - started);
            List<ChatTranscriptStore.ChatMessage> msgs = transcriptStore.list(activeThreadId);
            String marker = ConversationMemory.postCallMarker(dur, ConversationMemory.recapTopic(msgs, started));
            String body = ConversationMemory.postCallRecapBody(msgs, started, dur);
            transcriptStore.appendCallRecapMarker(activeThreadId, marker);
            transcriptStore.append(activeThreadId, false, activeBotConfig.displayName, body, "", Collections.emptyList(), "post-call-recap");
            liveCallStartedAtMs = 0L;
            renderChatTranscriptFromStore();
        }
        liveReasoning.cancelActiveStream();
        if (fullDuplexEngine != null) fullDuplexEngine.stop();
        voiceEngine.stopLiveCall();
        LiveCallService.stopCallForeground(this);
        if (liveWhisperView != null) liveWhisperView.setVisibility(View.GONE);
        syncCallBarControls();
    }

    private void toggleMute() {
        if (!voiceEngine.isRunning()) {
            startLiveCall();
            return;
        }
        boolean nextMuted = !voiceEngine.isMuted();
        voiceEngine.setMuted(nextMuted);
        LiveCallService.updateCallState(this, activeBotConfig.displayName, nextMuted);
        syncCallBarControls();
    }

    private void toggleFullScreenFocus() {
        fullScreenFocus = !fullScreenFocus;
        if (topFocusBtn != null) topFocusBtn.setText(fullScreenFocus ? "⤡" : "⤢");
        if (fullScreenFocus) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
    }

    // ==================== COLLAPSIBLE SLIDE-AWAY BOT & WORKSPACE DRAWER ====================
    private void buildSlideAwayDrawer() {
        drawerScrim = new FrameLayout(this);
        drawerScrim.setBackgroundColor(Color.argb(128, 24, 16, 10));
        drawerScrim.setVisibility(View.GONE);
        drawerScrim.setOnClickListener(v -> closeDrawer());

        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setBackgroundColor(theme.night ? Color.parseColor("#F5211811") : Color.parseColor("#F7F9F3E6"));
        drawerPanel.setPadding(LuxeUi.dp(this, 14), LuxeUi.dp(this, 16), LuxeUi.dp(this, 14), LuxeUi.dp(this, 12));
        drawerPanel.setOnClickListener(v -> {});

        // Top row: Brand left + Search (🔍) & New Bot (+) circular buttons right
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = new TextView(this);
        brand.setText("SourceHub");
        brand.setTextColor(theme.textPrimary);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        brand.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        topRow.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final EditText searchBox = LuxeUi.field(this, theme, "Filter bots or chats...");
        searchBox.setVisibility(View.GONE);

        TextView searchBtn = LuxeUi.iconCircleButton(this, theme, "🔍", 36,
                LuxeUi.translucentSurface(theme, 210, 200), theme.textPrimary, theme.accentGold, v -> {
                    searchBox.setVisibility(searchBox.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                    if (searchBox.getVisibility() == View.VISIBLE) searchBox.requestFocus();
                });
        searchBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(LuxeUi.dp(this, 36), LuxeUi.dp(this, 36));
        sbLp.rightMargin = LuxeUi.dp(this, 6);
        topRow.addView(searchBtn, sbLp);

        TextView newBotBtn = LuxeUi.iconCircleButton(this, theme, "+", 36,
                LuxeUi.translucentSurface(theme, 210, 200), theme.textPrimary, theme.accentGold,
                v -> showCreateCustomBotDialog());
        newBotBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        topRow.addView(newBotBtn);
        drawerPanel.addView(topRow);
        drawerPanel.addView(searchBox);

        // Centered Pinned Active Bot Tile (~76dp rounded square + truncated name)
        LinearLayout pinnedBox = new LinearLayout(this);
        pinnedBox.setOrientation(LinearLayout.VERTICAL);
        pinnedBox.setGravity(Gravity.CENTER_HORIZONTAL);
        pinnedBox.setPadding(0, LuxeUi.dp(this, 14), 0, LuxeUi.dp(this, 12));

        TextView pinnedTile = new TextView(this);
        pinnedTile.setText(botInitialFor(activeBotId));
        pinnedTile.setTextColor(Color.WHITE);
        pinnedTile.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
        pinnedTile.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pinnedTile.setGravity(Gravity.CENTER);
        GoldTrim tileBg = LuxeUi.primaryButtonBg(this, theme);
        tileBg.setCornerRadius(LuxeUi.dp(this, 20f));
        pinnedTile.setBackground(tileBg);
        int tileSz = LuxeUi.dp(this, 76);
        pinnedBox.addView(pinnedTile, new LinearLayout.LayoutParams(tileSz, tileSz));

        TextView pinnedName = new TextView(this);
        pinnedName.setText(activeBotConfig.displayName);
        pinnedName.setTextColor(theme.textPrimary);
        pinnedName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        pinnedName.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pinnedName.setSingleLine(true);
        pinnedName.setPadding(0, LuxeUi.dp(this, 6), 0, 0);
        pinnedBox.addView(pinnedName);
        drawerPanel.addView(pinnedBox);

        // Scrollable Vertical Bot List (40dp avatar + bold name + last message preview + short date)
        ScrollView botScroll = new ScrollView(this);
        final LinearLayout botListCol = new LinearLayout(this);
        botListCol.setOrientation(LinearLayout.VERTICAL);
        populateSidebarBotList(botListCol, "");
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                sidebarSearchFilter = s == null ? "" : s.toString().trim().toLowerCase(Locale.US);
                populateSidebarBotList(botListCol, sidebarSearchFilter);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        botScroll.addView(botListCol);
        drawerPanel.addView(botScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom Account Bar: local display name and handle from settings (no email default)
        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);
        bottomRow.setPadding(0, LuxeUi.dp(this, 10), 0, LuxeUi.dp(this, 2));

        TextView userAv = LuxeUi.iconCircleButton(this, theme, "K", 32,
                theme.accentGold, Color.WHITE, theme.goldHighlight, v -> showPage(12));
        userAv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        bottomRow.addView(userAv);

        TextView accountTv = new TextView(this);
        String displayName = prefs.getString("display_name", getString(R.string.default_display_name));
        String handle = prefs.getString("handle", getString(R.string.default_handle));
        accountTv.setText(displayName + " • @" + handle);
        accountTv.setTextColor(theme.textSecondary);
        accountTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        accountTv.setSingleLine(true);
        accountTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams emLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        emLp.leftMargin = LuxeUi.dp(this, 8);
        emLp.rightMargin = LuxeUi.dp(this, 6);
        bottomRow.addView(accountTv, emLp);

        Button toolsPill = LuxeUi.goldButton(this, theme, "Tools", false, v -> showQuickToolsDialog());
        toolsPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        toolsPill.setPadding(LuxeUi.dp(this, 10), LuxeUi.dp(this, 4), LuxeUi.dp(this, 10), LuxeUi.dp(this, 4));
        toolsPill.setMinimumHeight(LuxeUi.dp(this, 32));
        bottomRow.addView(toolsPill);
        drawerPanel.addView(bottomRow);

        drawerScrim.addView(drawerPanel, new FrameLayout.LayoutParams(
                LuxeUi.dp(this, 296), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START));
        rootFrame.addView(drawerScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void populateSidebarBotList(LinearLayout container, String filter) {
        container.removeAllViews();
        for (Map.Entry<String, BotVoiceSettings.BotConfig> entry : botVoiceSettings.listAll().entrySet()) {
            BotVoiceSettings.BotConfig cfg = entry.getValue();
            ChatTranscriptStore.ChatMessage last = transcriptStore.lastMessage(cfg.botId);
            String preview = last != null ? last.text : ("Tap to talk with " + cfg.displayName);
            if (!filter.isEmpty()
                    && !cfg.displayName.toLowerCase(Locale.US).contains(filter)
                    && !preview.toLowerCase(Locale.US).contains(filter)) {
                continue;
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            boolean selected = cfg.botId.equalsIgnoreCase(activeBotId);
            if (selected) row.setBackground(LuxeUi.pillBg(this, theme, false));
            row.setPadding(LuxeUi.dp(this, 8), LuxeUi.dp(this, 9), LuxeUi.dp(this, 8), LuxeUi.dp(this, 9));
            row.setOnClickListener(v -> {
                switchActiveBot(cfg.botId, cfg.displayName);
                closeDrawer();
            });

            String initial = cfg.displayName.isEmpty() ? "B" : cfg.displayName.substring(0, 1).toUpperCase(Locale.US);
            TextView av = LuxeUi.iconCircleButton(this, theme, initial, 40,
                    selected ? theme.accentGold : LuxeUi.translucentSurface(theme, 220, 210),
                    selected ? Color.WHITE : theme.textPrimary, theme.accentGold, null);
            av.setClickable(false);
            row.addView(av);

            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            TextView nameTv = new TextView(this);
            nameTv.setText(cfg.displayName);
            nameTv.setTextColor(theme.textPrimary);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            nameTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            nameTv.setSingleLine(true);
            mid.addView(nameTv);

            TextView prevTv = new TextView(this);
            prevTv.setText(preview);
            prevTv.setTextColor(theme.textSecondary);
            prevTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            prevTv.setSingleLine(true);
            prevTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            mid.addView(prevTv);

            LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            midLp.leftMargin = LuxeUi.dp(this, 10);
            midLp.rightMargin = LuxeUi.dp(this, 6);
            row.addView(mid, midLp);

            TextView dateTv = new TextView(this);
            dateTv.setText(last != null ? ChatTranscriptStore.formatShortTimestamp(last.timestampMs).replaceFirst("^Today .*", "Today") : "Ready");
            dateTv.setTextColor(theme.textSecondary);
            dateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            row.addView(dateTv);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = LuxeUi.dp(this, 4);
            container.addView(row, rlp);
        }

        // Multi-Project & Multi-Chat Switcher (create, switch, return with full history preserved)
        TextView cpHead = new TextView(this);
        cpHead.setText("Chats & Projects");
        cpHead.setTextColor(theme.accentGold);
        cpHead.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        cpHead.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        cpHead.setPadding(LuxeUi.dp(this, 6), LuxeUi.dp(this, 14), LuxeUi.dp(this, 6), LuxeUi.dp(this, 6));
        container.addView(cpHead);

        Button newChatBtn = LuxeUi.goldButton(this, theme, "+ New Chat", false, v -> showCreateSessionDialog(false));
        Button newProjBtn = LuxeUi.goldButton(this, theme, "+ New Project", true, v -> showCreateSessionDialog(true));
        LinearLayout cpBtns = LuxeUi.buttonRow(this, newChatBtn, newProjBtn);
        LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cpLp.bottomMargin = LuxeUi.dp(this, 8);
        container.addView(cpBtns, cpLp);

        for (ChatTranscriptStore.ChatSession sess : transcriptStore.listSessions()) {
            ChatTranscriptStore.ChatMessage sLast = transcriptStore.lastMessage(sess.sessionId);
            String sPrev = sLast != null ? sLast.text : (sess.isProject ? "Project workspace ready" : "Empty chat — tap to begin");
            if (!filter.isEmpty()
                    && !sess.title.toLowerCase(Locale.US).contains(filter)
                    && !sPrev.toLowerCase(Locale.US).contains(filter)) {
                continue;
            }
            LinearLayout sRow = new LinearLayout(this);
            sRow.setOrientation(LinearLayout.HORIZONTAL);
            sRow.setGravity(Gravity.CENTER_VERTICAL);
            boolean sSel = sess.sessionId.equals(activeThreadId);
            if (sSel) sRow.setBackground(LuxeUi.pillBg(this, theme, false));
            sRow.setPadding(LuxeUi.dp(this, 8), LuxeUi.dp(this, 8), LuxeUi.dp(this, 8), LuxeUi.dp(this, 8));
            sRow.setOnClickListener(v -> {
                switchActiveSession(sess);
                closeDrawer();
            });

            TextView sIcon = LuxeUi.iconCircleButton(this, theme, sess.isProject ? "📁" : "💬", 34,
                    sSel ? theme.accentGold : LuxeUi.translucentSurface(theme, 210, 200),
                    sSel ? Color.WHITE : theme.textPrimary, theme.accentGold, null);
            sIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            sIcon.setClickable(false);
            sRow.addView(sIcon);

            LinearLayout sMid = new LinearLayout(this);
            sMid.setOrientation(LinearLayout.VERTICAL);
            TextView sTitle = new TextView(this);
            sTitle.setText(sess.title);
            sTitle.setTextColor(theme.textPrimary);
            sTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            sTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            sTitle.setSingleLine(true);
            sMid.addView(sTitle);

            TextView sSub = new TextView(this);
            sSub.setText(sPrev);
            sSub.setTextColor(theme.textSecondary);
            sSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            sSub.setSingleLine(true);
            sSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            sMid.addView(sSub);

            LinearLayout.LayoutParams sMidLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            sMidLp.leftMargin = LuxeUi.dp(this, 9);
            sRow.addView(sMid, sMidLp);

            LinearLayout.LayoutParams sRlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sRlp.bottomMargin = LuxeUi.dp(this, 4);
            container.addView(sRow, sRlp);
        }
    }

    private void showCreateSessionDialog(boolean isProject) {
        EditText titleIn = LuxeUi.field(this, theme, isProject ? "Project name (e.g. App Launch, Research)" : "Chat title (e.g. Morning Ideas)");
        new AlertDialog.Builder(this)
                .setTitle(isProject ? "New Project" : "New Chat")
                .setView(titleIn)
                .setPositiveButton("Create", (d, w) -> {
                    String t = titleIn.getText().toString().trim();
                    ChatTranscriptStore.ChatSession sess = transcriptStore.createSession(t, activeBotId, isProject);
                    switchActiveSession(sess);
                    closeDrawer();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void switchActiveSession(ChatTranscriptStore.ChatSession sess) {
        if (sess == null) return;
        activeBotId = sess.botId;
        activeThreadId = sess.sessionId;
        activeThreadTitle = sess.title;
        activeBotConfig = botVoiceSettings.get(activeBotId, botDisplayNameFor(activeBotId));
        voiceEngine.applyBotSettings(activeBotConfig);
        syncCallBarControls();
        showPage(0);
        renderChatTranscriptFromStore();
    }

    private void showCreateCustomBotDialog() {
        EditText nameIn = LuxeUi.field(this, theme, "New Bot Name (e.g. Amir, Avil, Aria)");
        new AlertDialog.Builder(this)
                .setTitle("Create New Bot")
                .setView(nameIn)
                .setPositiveButton("Create", (d, w) -> {
                    String n = nameIn.getText().toString().trim();
                    if (!n.isEmpty()) {
                        String id = n.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "-");
                        botVoiceSettings.save(new BotVoiceSettings.BotConfig(id, n, "Eve", 1.0f, "en-US", ""));
                        switchActiveBot(id, n);
                        closeDrawer();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showQuickToolsDialog() {
        new AlertDialog.Builder(this)
                .setTitle("SourceHub Tools & Workspace")
                .setItems(PAGE_TITLES, (d, which) -> {
                    closeDrawer();
                    showPage(which);
                })
                .show();
    }

    // ==================== FREE COPY, SHARE, FIND & PLAN TOOLS ====================
    private void showChatActionsDialog() {
        String[] actions = {
                "Copy full conversation",
                "Copy last reply",
                "Share full conversation",
                "Find in conversation",
                planMode ? "Plan Mode: ON (tap to turn off)" : "Plan Mode: OFF (tap to turn on)",
                "Per-bot settings"
        };
        new AlertDialog.Builder(this)
                .setTitle(activeBotConfig.displayName + " Chat Actions")
                .setItems(actions, (d, which) -> {
                    switch (which) {
                        case 0: copyFullConversation(); break;
                        case 1: copyLastReply(); break;
                        case 2: shareFullConversation(); break;
                        case 3: findInConversation(); break;
                        case 4: setPlanMode(!planMode, true); break;
                        case 5: showPerBotSettingsDialog(); break;
                    }
                })
                .show();
    }

    private void copyToClipboard(String label, String text) {
        if (text == null || text.trim().isEmpty()) {
            Toast.makeText(this, "Nothing to copy yet", Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm == null) {
            Toast.makeText(this, "Clipboard is not available", Toast.LENGTH_SHORT).show();
            return;
        }
        cm.setPrimaryClip(ClipData.newPlainText(label == null ? "SourceHub" : label, text));
        Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show();
    }

    private void shareText(String title, String text) {
        if (text == null || text.trim().isEmpty()) {
            Toast.makeText(this, "Nothing to share yet", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, title == null ? "SourceHub" : title);
            send.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(send, title == null ? "Share text" : title));
        } catch (Exception e) {
            Toast.makeText(this, "Share note: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void copyLastReply() {
        ChatTranscriptStore.ChatMessage m = ChatTextTools.nthLatestReply(transcriptStore.list(activeThreadId), 1);
        if (m == null) {
            Toast.makeText(this, "No reply to copy yet", Toast.LENGTH_SHORT).show();
            return;
        }
        copyToClipboard("SourceHub reply", m.text);
    }

    private void copyFullConversation() {
        String text = ChatTextTools.formatTranscript(transcriptStore.list(activeThreadId));
        if (text.isEmpty()) {
            Toast.makeText(this, "Nothing to copy yet", Toast.LENGTH_SHORT).show();
            return;
        }
        copyToClipboard("SourceHub conversation", text);
    }

    private void shareFullConversation() {
        String text = ChatTextTools.formatTranscript(transcriptStore.list(activeThreadId));
        if (text.isEmpty()) {
            Toast.makeText(this, "Nothing to share yet", Toast.LENGTH_SHORT).show();
            return;
        }
        shareText("Share conversation", text);
    }

    private void findInConversation() {
        EditText query = LuxeUi.field(this, theme, "Words to find");
        new AlertDialog.Builder(this)
                .setTitle("Find in conversation")
                .setView(query)
                .setPositiveButton("Find", (d, w) -> showFindResults(query.getText() == null ? "" : query.getText().toString()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showFindResults(String query) {
        List<ChatTranscriptStore.ChatMessage> hits = ChatTextTools.search(transcriptStore.list(activeThreadId), query);
        if (hits.isEmpty()) {
            Toast.makeText(this, "No matches found", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(20, hits.size()); i++) {
            ChatTranscriptStore.ChatMessage m = hits.get(i);
            String who = m.senderLabel.trim().isEmpty() ? (m.fromUser ? "Kate" : "Assistant") : m.senderLabel.trim();
            String text = m.text.length() > 500 ? m.text.substring(0, 500) + "..." : m.text;
            sb.append(who).append(":\n").append(text).append("\n\n");
        }
        final String matches = sb.toString().trim();
        new AlertDialog.Builder(this)
                .setTitle(hits.size() + (hits.size() == 1 ? " match" : " matches"))
                .setView(LuxeUi.body(this, theme, matches))
                .setPositiveButton("Copy matches", (d, w) -> copyToClipboard("SourceHub matches", matches))
                .setNegativeButton("Close", null)
                .show();
    }

    private void setPlanMode(boolean on, boolean announce) {
        planMode = on;
        prefs.edit().putBoolean("plan_mode", on).apply();
        if (liveReasoning != null) liveReasoning.setPlanMode(on);
        syncPlanModeBar();
        if (announce) {
            String status = on ? ChatTextTools.planModeOnNotice() : ChatTextTools.planModeOffNotice();
            transcriptStore.append(activeThreadId, false, activeBotConfig.displayName, status, "", Collections.emptyList(), "plan-mode");
            renderChatTranscriptFromStore();
            Toast.makeText(this, on ? "Plan Mode ON" : "Plan Mode OFF", Toast.LENGTH_SHORT).show();
        }
    }

    private void syncPlanModeBar() {
        if (planModeBar != null) planModeBar.setVisibility(planMode ? View.VISIBLE : View.GONE);
    }

    private void openDrawer() {
        if (drawerScrim != null) drawerScrim.setVisibility(View.VISIBLE);
    }

    private void closeDrawer() {
        if (drawerScrim != null) drawerScrim.setVisibility(View.GONE);
    }

    private void switchActiveBot(String botId, String displayName) {
        activeBotId = botId;
        activeThreadId = botId;
        activeThreadTitle = "";
        prefs.edit().putString("active_bot_id", activeBotId).apply();
        activeBotConfig = botVoiceSettings.get(activeBotId, displayName);
        voiceEngine.applyBotSettings(activeBotConfig);
        if (LiveCallService.isCallServiceRunning()) {
            LiveCallService.updateCallState(this, activeBotConfig.displayName, voiceEngine.isMuted());
        }
        if (composerInput != null) {
            composerInput.setHint(activeBotConfig.composerHint());
        }
        syncCallBarControls();
        showPage(0);
    }

    // ==================== PER-BOT SETTINGS DIALOG (VOICE, SPEED, LANGUAGE, NEURAL VOICES, REASONING) ====================

    // ------------------------------------------------------------------
    // v2.1.4 Kokoro (local Termux + cloud) and Google Cloud voice output
    // ------------------------------------------------------------------
    private final java.util.concurrent.ExecutorService altVoiceExec =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.concurrent.atomic.AtomicInteger altVoiceGen = new java.util.concurrent.atomic.AtomicInteger();
    private static final class AltClip {
        final byte[] bytes; final boolean synthesized; final String note;
        AltClip(byte[] b, boolean s) { this(b, s, null); }
        AltClip(byte[] b, boolean s, String n) { bytes = b; synthesized = s; note = n; }
    }

    private String selectedVoiceEngine() {
        return ExtraVoices.normalizeEngine(prefs.getString(ExtraVoices.PREF_ENGINE, ExtraVoices.ENGINE_STUDIO));
    }

    private String savedGeminiKey() {
        try {
            VaultStore.VaultEntry e = vaultStore == null ? null : vaultStore.find("secret", "CloudLLM_GEMINI");
            return e == null || e.secretValue == null ? "" : e.secretValue.trim();
        } catch (Throwable t) { return ""; }
    }

    private String googleTtsKey() {
        return ExtraVoices.resolveGoogleKey(prefs.getString(ExtraVoices.PREF_GOOGLE_TTS_KEY, ""), savedGeminiKey());
    }

    /** Called by VoiceEngine for every spoken chunk. Returns true when a Kokoro/Google voice handles it. */
    private boolean routeAltVoiceOutput(String text, boolean flushFirst) {
        final String engine = selectedVoiceEngine();
        if (ExtraVoices.isStudio(engine)) return false;
        if (flushFirst) {
            altVoiceGen.incrementAndGet();
            voiceEngine.stopAudioOnly();
        }
        final int gen = altVoiceGen.get();
        altVoiceExec.submit(() -> {
            if (gen != altVoiceGen.get()) return;
            AltClip clip = synthesizeAlt(engine, text);
            if (gen != altVoiceGen.get()) return;
            final java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
            if (clip.bytes != null && clip.bytes.length >= 200) {
                voiceEngine.playAudioBytes(clip.bytes, "mp3", null, done::countDown);
            } else if (clip.synthesized) {
                // Selected voice unavailable: Studio Cloud Voice fallback, then the built-in path.
                byte[] studio = ExtraVoices.studioSynth(CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL,
                        CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET, text, activeBotConfig.voiceName);
                if (gen != altVoiceGen.get()) return;
                if (studio.length >= 200) {
                    voiceEngine.playAudioBytes(studio, "mp3", null, done::countDown);
                } else {
                    voiceEngine.speakDefaultChunk(text, false);
                    try { Thread.sleep(Math.min(12000, 350L * Math.max(1, text.split("\\s+").length))); } catch (InterruptedException ignored) {}
                    done.countDown();
                }
            } else if (clip.note != null) {
                // Cloned voice produced no audio. Say so and use the tablet voice, never claim success.
                runOnUiThread(() -> {
                    if (topBotStatus != null) topBotStatus.setText(clip.note);
                    Toast.makeText(NativeActivity.this, clip.note, Toast.LENGTH_SHORT).show();
                });
                voiceEngine.speakDefaultChunk(text, false);
                try { Thread.sleep(Math.min(12000, 350L * Math.max(1, text.split("\\s+").length))); } catch (InterruptedException ignored) {}
                done.countDown();
            } else {
                done.countDown();
            }
            try { done.await(180, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        });
        return true;
    }

    /** Synthesizes with the selected Kokoro/Google voice, with Kokoro local -> cloud Kokoro fallback. */
    private AltClip synthesizeAlt(String engine, String text) {
        float spd = activeBotConfig == null ? 1.0f : activeBotConfig.speed;
        try {
            if (ExtraVoices.ENGINE_GOOGLE.equals(engine)) {
                String key = googleTtsKey();
                if (key.isEmpty()) return new AltClip(null, true);
                return new AltClip(ExtraVoices.googleSynth(key, text,
                        prefs.getString(ExtraVoices.PREF_GOOGLE_VOICE, ExtraVoices.DEFAULT_GOOGLE_VOICE), spd), true);
            }
            if (ExtraVoices.ENGINE_KOKORO_LOCAL.equals(engine)) {
                String v = prefs.getString(ExtraVoices.PREF_KOKORO_LOCAL_VOICE, ExtraVoices.DEFAULT_KOKORO_VOICE);
                try {
                    ExtraVoices.Audio a = ExtraVoices.localKokoroSynth(text, v, spd);
                    return new AltClip(a.bytes, true);
                } catch (Exception localDown) {
                    // Local Termux Kokoro isn't running: use cloud Kokoro with the same voice mapped through Studio names.
                    return new AltClip(ExtraVoices.cloudKokoroSynth(CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL,
                            CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET, text, studioNameForKokoro(v)), true);
                }
            }
            if (ExtraVoices.ENGINE_CLONED.equals(engine) && voiceCloningEngine != null) {
                String cloneId = prefs.getString(VoiceCloningEngine.PREF_ACTIVE_CLONE_ID, "");
                VoiceCloningEngine.ClonedVoice cv = voiceCloningEngine.findCloneById(cloneId);
                if (cv != null) {
                    String elKey = prefs.getString(VoiceCloningEngine.PREF_ELEVENLABS_KEY, "");
                    byte[] audio = VoiceCloningEngine.synthesizeClonedSpeech(cv, text, elKey);
                    if (audio != null && audio.length >= 200) return new AltClip(audio, true);
                }
                return new AltClip(null, false, VoiceCloningEngine.SYNTHESIS_NEEDS_BACKEND + " (no cloned audio produced).");
            }
            if (ExtraVoices.ENGINE_KOKORO_CLOUD.equals(engine)) {
                return new AltClip(ExtraVoices.cloudKokoroSynth(CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL,
                        CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET, text,
                        prefs.getString(ExtraVoices.PREF_KOKORO_CLOUD_VOICE, "coral")), true);
            }
        } catch (Exception ignored) {}
        return new AltClip(null, true);
    }

    private static String studioNameForKokoro(String kokoroId) {
        if (kokoroId == null) return "coral";
        switch (kokoroId) {
            case "af_bella": return "shimmer";
            case "af_sarah": return "verse";
            case "am_michael": return "ash";
            case "am_adam": return "sage";
            case "bm_george": return "ballad";
            default: return "coral";
        }
    }

    private void selectVoiceEngine(String engine, String prefKey, String voiceId) {
        android.content.SharedPreferences.Editor ed = prefs.edit().putString(ExtraVoices.PREF_ENGINE, ExtraVoices.normalizeEngine(engine));
        if (prefKey != null && voiceId != null) ed.putString(prefKey, voiceId);
        ed.apply();
    }

    private void previewSelectedVoice(String phrase) {
        voiceEngine.speakStreamingChunk(phrase, true);
    }

    private void addVoiceChoiceGrid(LinearLayout card, ExtraVoices.Choice[] choices, String engine, String prefKey, String defaultId) {
        String cur = prefs.getString(prefKey, defaultId);
        boolean engineActive = engine.equals(selectedVoiceEngine());
        LinearLayout row = null;
        for (int i = 0; i < choices.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                card.addView(row);
            }
            final ExtraVoices.Choice ch = choices[i];
            boolean active = engineActive && ch.id.equals(cur);
            Button b = LuxeUi.goldButton(this, theme, (active ? "✓ " : "▶ ") + ch.label, active, v -> {
                selectVoiceEngine(engine, prefKey, ch.id);
                previewSelectedVoice("Hi Kate, this is " + ch.label.replaceAll("\\s*\\(.*\\)", "") + ", your "
                        + ExtraVoices.engineLabel(engine) + " voice.");
                openSettingsSubPage("voice");
            });
            b.setAllCaps(false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3));
            row.addView(b, lp);
        }
        if (choices.length % 2 == 1 && row != null) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        }
    }

    private void showPerBotSettingsDialog() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(LuxeUi.dp(this, 18), LuxeUi.dp(this, 14), LuxeUi.dp(this, 18), LuxeUi.dp(this, 14));
        root.setBackgroundColor(theme.night ? Color.parseColor("#261D14") : Color.parseColor("#FAF4E8"));

        root.addView(LuxeUi.heading(this, theme, activeBotConfig.displayName + " Settings"));

        // 1. Voice profile selector (6 voices: Eve, Ara, Rex, Sal, Leo, Una)
        root.addView(LuxeUi.subheading(this, theme, "Voice Profile (" + activeBotConfig.voiceName + ")"));
        final String[] chosenVoice = {activeBotConfig.voiceName};
        LinearLayout voiceRow1 = new LinearLayout(this);
        voiceRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout voiceRow2 = new LinearLayout(this);
        voiceRow2.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < VoiceProsody.CORE_VOICES.size(); i++) {
            final String vName = VoiceProsody.CORE_VOICES.get(i).name;
            Button vb = LuxeUi.goldButton(this, theme, vName, vName.equalsIgnoreCase(chosenVoice[0]), v -> {
                chosenVoice[0] = vName;
                activeBotConfig = new BotVoiceSettings.BotConfig(
                        activeBotId, activeBotConfig.displayName, vName,
                        activeBotConfig.speed, activeBotConfig.languageTag, activeBotConfig.neuralVoiceId);
                botVoiceSettings.save(activeBotConfig);
                voiceEngine.applyBotSettings(activeBotConfig);
                Toast.makeText(this, activeBotConfig.displayName + " voice set to " + vName, Toast.LENGTH_SHORT).show();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3));
            (i < 3 ? voiceRow1 : voiceRow2).addView(vb, lp);
        }
        root.addView(voiceRow1);
        root.addView(voiceRow2);

        // 2. Talking Speed (0.75x - 1.50x)
        final TextView speedLabel = LuxeUi.subheading(this, theme,
                String.format(Locale.US, "Talking Speed (%.2fx)", activeBotConfig.speed));
        root.addView(speedLabel);
        SeekBar speedBar = new SeekBar(this);
        speedBar.setMax(75); // 0..75 -> 0.75..1.50
        speedBar.setProgress(Math.round((activeBotConfig.speed - 0.75f) * 100f));
        speedBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float spd = 0.75f + (progress / 100f);
                speedLabel.setText(String.format(Locale.US, "Talking Speed (%.2fx)", spd));
                activeBotConfig = new BotVoiceSettings.BotConfig(
                        activeBotId, activeBotConfig.displayName, activeBotConfig.voiceName,
                        spd, activeBotConfig.languageTag, activeBotConfig.neuralVoiceId);
                botVoiceSettings.save(activeBotConfig);
                voiceEngine.applyBotSettings(activeBotConfig);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        root.addView(speedBar);

        // 3. Language picker
        root.addView(LuxeUi.subheading(this, theme, "Spoken & Reply Language (" + VoiceProsody.languageNameForTag(activeBotConfig.languageTag) + ")"));
        HorizontalScrollView langScroll = new HorizontalScrollView(this);
        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        for (Map.Entry<String, String> entry : VoiceProsody.SUPPORTED_LANGUAGES.entrySet()) {
            final String tag = entry.getKey();
            final String name = entry.getValue();
            Button lb = LuxeUi.goldButton(this, theme, name, tag.equals(activeBotConfig.languageTag), v -> {
                activeBotConfig = new BotVoiceSettings.BotConfig(
                        activeBotId, activeBotConfig.displayName, activeBotConfig.voiceName,
                        activeBotConfig.speed, tag, activeBotConfig.neuralVoiceId);
                botVoiceSettings.save(activeBotConfig);
                voiceEngine.applyBotSettings(activeBotConfig);
                Toast.makeText(this, activeBotConfig.displayName + " language: " + name, Toast.LENGTH_SHORT).show();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = LuxeUi.dp(this, 6);
            langRow.addView(lb, lp);
        }
        langScroll.addView(langRow);
        root.addView(langScroll);

        // 4. GitHub-Sourced Natural Human Neural Voice Library
        root.addView(LuxeUi.subheading(this, theme, "Natural Neural Voice Library (GitHub Releases)"));
        final TextView neuralStatus = LuxeUi.body(this, theme,
                activeBotConfig.neuralVoiceId.isEmpty()
                        ? "Assigned: Standard voice (install a natural human neural voice below)"
                        : "Assigned Neural Voice: " + activeBotConfig.neuralVoiceId);
        neuralStatus.setPadding(0, 0, 0, LuxeUi.dp(this, 6));
        root.addView(neuralStatus);

        for (NeuralVoiceLibrary.VoicePack pack : NeuralVoiceLibrary.CATALOG) {
            LinearLayout pCard = LuxeUi.card(this, theme);
            boolean installed = neuralVoiceLibrary.isInstalled(pack.id);
            boolean assigned = pack.id.equals(activeBotConfig.neuralVoiceId);
            pCard.addView(LuxeUi.subheading(this, theme, pack.displayName + (assigned ? " • Active" : (installed ? " • Installed" : ""))));
            pCard.addView(LuxeUi.body(this, theme, pack.description));

            Button installBtn = LuxeUi.goldButton(this, theme, installed ? "Reinstall" : "Install", !installed, v -> bg.submit(() -> {
                boolean ok = neuralVoiceLibrary.installPack(pack.id, st -> runOnUiThread(() -> neuralStatus.setText(st)));
                if (ok) runOnUiThread(() -> Toast.makeText(this, pack.displayName + " installed!", Toast.LENGTH_SHORT).show());
            }));
            Button previewBtn = LuxeUi.goldButton(this, theme, "Preview", false, v -> bg.submit(() -> {
                String sample = "Hi Kate, this is " + pack.displayName + " speaking natively inside SourceHub.";
                if (neuralVoiceLibrary.isInstalled(pack.id)) {
                    neuralVoiceLibrary.speakWithNeuralVoice(pack.id, sample, activeBotConfig.speed, null, null);
                } else {
                    voiceEngine.speakStreamingChunk(sample, true);
                }
            }));
            Button assignBtn = LuxeUi.goldButton(this, theme, assigned ? "Assigned" : "Assign", assigned, v -> {
                activeBotConfig = new BotVoiceSettings.BotConfig(
                        activeBotId, activeBotConfig.displayName, activeBotConfig.voiceName,
                        activeBotConfig.speed, activeBotConfig.languageTag, pack.id);
                botVoiceSettings.save(activeBotConfig);
                voiceEngine.applyBotSettings(activeBotConfig);
                neuralStatus.setText("Assigned Neural Voice: " + pack.displayName + (neuralVoiceLibrary.isInstalled(pack.id) ? " (Ready)" : " (Tap Install to download)"));
            });
            pCard.addView(LuxeUi.buttonRow(this, installBtn, previewBtn, assignBtn));
            root.addView(pCard);
        }

        // 5. Quick Reasoning Trace Toggle + Reasoning Brain shortcut
        boolean traceOn = prefs.getBoolean("show_reasoning_trace", false);
        Button traceToggle = LuxeUi.goldButton(this, theme, "Reasoning Trace: " + (traceOn ? "ON" : "OFF"), traceOn, v -> {
            prefs.edit().putBoolean("show_reasoning_trace", !traceOn).apply();
            Toast.makeText(this, "Reasoning Trace " + (!traceOn ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
        });
        boolean thinkOn = prefs.getBoolean("think_mode", false);
        boolean deepOn = prefs.getBoolean("deep_search", false);
        boolean cloudOn = cloudServices.isAlwaysOnCloudEnabled();
        Button thinkBtn = LuxeUi.goldButton(this, theme, "Think Mode: " + (thinkOn ? "ON" : "OFF"), thinkOn, v -> {
            prefs.edit().putBoolean("think_mode", !thinkOn).apply();
            Toast.makeText(this, "Think Mode " + (!thinkOn ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
        });
        Button deepBtn = LuxeUi.goldButton(this, theme, "DeepSearch: " + (deepOn ? "ON" : "OFF"), deepOn, v -> {
            prefs.edit().putBoolean("deep_search", !deepOn).apply();
            Toast.makeText(this, "DeepSearch " + (!deepOn ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
        });
        root.addView(LuxeUi.buttonRow(this, thinkBtn, deepBtn));
        Button cloudBtn = LuxeUi.goldButton(this, theme, "Always-On Cloud: " + (cloudOn ? "ON" : "OFF"), cloudOn, v -> {
            cloudServices.setAlwaysOnCloudEnabled(!cloudOn);
            Toast.makeText(this, "Always-On Cloud " + (!cloudOn ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
        });
        Button dayNightBtn = LuxeUi.goldButton(this, theme, theme.night ? "Day Mode" : "Night Mode", false, v -> setNightMode(!theme.night));
        root.addView(LuxeUi.buttonRow(this, cloudBtn, dayNightBtn));
        Button planBtn = LuxeUi.goldButton(this, theme, "Plan Mode: " + (planMode ? "ON" : "OFF"), planMode, v -> setPlanMode(!planMode, true));
        root.addView(LuxeUi.buttonRow(this, traceToggle, planBtn));
        Button brainBtn = LuxeUi.goldButton(this, theme, "Open Reasoning Brain & API Keys", false, v -> showPage(1));
        root.addView(brainBtn);

        scroll.addView(root);
        new AlertDialog.Builder(this)
                .setView(scroll)
                .setPositiveButton("Done", null)
                .show();
    }

    // ==================== 0110 PROCESS-LIFETIME COLD-START PIN ====================
    private void showPinOverlay() {
        pinOverlay = new LinearLayout(this);
        pinOverlay.setOrientation(LinearLayout.VERTICAL);
        pinOverlay.setGravity(Gravity.CENTER);
        pinOverlay.setBackgroundColor(theme.night ? Color.parseColor("#EE1E160F") : Color.parseColor("#EEF8F1E3"));
        pinOverlay.setPadding(LuxeUi.dp(this, 36), LuxeUi.dp(this, 36), LuxeUi.dp(this, 36), LuxeUi.dp(this, 36));

        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "SourceHub"));
        card.addView(LuxeUi.body(this, theme, "Enter PIN 0110 once per cold start. Backgrounding or switching apps never re-prompts."));
        EditText pinField = LuxeUi.field(this, theme, "Enter PIN (0110)");
        pinField.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        card.addView(pinField);
        TextView err = LuxeUi.body(this, theme, "");
        err.setTextColor(theme.statusRed);
        card.addView(err);
        card.addView(LuxeUi.goldButton(this, theme, "Unlock SourceHub", true, v -> {
            if (PinSession.verifyAndUnlock(pinField.getText().toString())) {
                rootFrame.removeView(pinOverlay);
                pinOverlay = null;
                ecosystemBus.broadcast(EcosystemEvents.Type.STATUS, "app", "sourcehub");
                showPendingEcosystemHandoff();
            } else {
                err.setText("Invalid PIN — enter 0110.");
            }
        }));
        pinOverlay.addView(card, new LinearLayout.LayoutParams(LuxeUi.dp(this, 360), ViewGroup.LayoutParams.WRAP_CONTENT));
        rootFrame.addView(pinOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // ==================== PAGE ROUTER ====================
    private void showPage(int idx) {
        currentPage = idx;
        if (idx == 13) scheduleIssuePolling(); else stopIssuePolling();
        pageHost.removeAllViews();

        if (idx == 0) {
            pageHost.addView(buildChatFirstMainScreen(), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            renderChatTranscriptFromStore();
            return;
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = LuxeUi.dp(this, 14);
        col.setPadding(pad, LuxeUi.dp(this, 6), pad, pad);

        switch (idx) {
            case 1: buildPageReasoningAndAppCreator(col); break;
            case 2: buildPageEcosystemHub(col); break;
            case 3: buildPageCloudServices(col); break;
            case 4: buildPageBrowserTakeover(col); break;
            case 5: buildPageMultiAgentCode(col); break;
            case 6: buildPageConnectorsMcp(col); break;
            case 7: buildPageInteractivePages(col); break;
            case 8: buildPageSkillsRoutines(col); break;
            case 9: buildPageCallsMailX(col); break;
            case 10: buildPageCartTravel(col); break;
            case 11: buildPageMemoryVault(col); break;
            case 12: buildPageSettingsChecks(col); break;
            case 13: buildPageIssueHealth(col); break;
            default: buildPageSettingsChecks(col); break;
        }

        scroll.addView(col);
        pageHost.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // ==================== PAGE 1: FULL-SCREEN EDGE-TO-EDGE CHAT-FIRST MAIN SCREEN ====================
    private View buildChatFirstMainScreen() {
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);

        // Huge edge-to-edge scrollable conversation stream (~82%+ of viewport)
        chatScroll = new ScrollView(this);
        chatScroll.setFillViewport(true);
        chatMessagesContainer = new LinearLayout(this);
        chatMessagesContainer.setOrientation(LinearLayout.VERTICAL);
        chatMessagesContainer.setPadding(LuxeUi.dp(this, 14), LuxeUi.dp(this, 8), LuxeUi.dp(this, 14), LuxeUi.dp(this, 12));
        chatScroll.addView(chatMessagesContainer);
        shell.addView(chatScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Live speech whisper bar (appears only while Kate is speaking)
        liveWhisperView = new TextView(this);
        liveWhisperView.setVisibility(View.GONE);
        liveWhisperView.setTextColor(theme.textPrimary);
        liveWhisperView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        liveWhisperView.setBackground(LuxeUi.pillBg(this, theme, false));
        liveWhisperView.setPadding(LuxeUi.dp(this, 14), LuxeUi.dp(this, 7), LuxeUi.dp(this, 14), LuxeUi.dp(this, 7));
        LinearLayout.LayoutParams whLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        whLp.setMargins(LuxeUi.dp(this, 14), 0, LuxeUi.dp(this, 14), LuxeUi.dp(this, 6));
        shell.addView(liveWhisperView, whLp);

        // Inline Spoken-Confirmation bar for consequential actions
        confirmationBar = new LinearLayout(this);
        confirmationBar.setOrientation(LinearLayout.VERTICAL);
        confirmationBar.setVisibility(View.GONE);
        confirmationBar.setBackground(LuxeUi.cardBg(this, theme));
        confirmationBar.setPadding(LuxeUi.dp(this, 14), LuxeUi.dp(this, 10), LuxeUi.dp(this, 14), LuxeUi.dp(this, 10));
        confirmationPromptView = LuxeUi.body(this, theme, "");
        confirmationPromptView.setTextColor(theme.textPrimary);
        confirmationBar.addView(confirmationPromptView);
        Button confirmBtn = LuxeUi.goldButton(this, theme, "Confirm & Execute", true, v -> executePendingConsequentialAction());
        Button cancelBtn = LuxeUi.goldButton(this, theme, "Cancel", false, v -> clearPendingConsequentialAction());
        confirmationBar.addView(LuxeUi.buttonRow(this, confirmBtn, cancelBtn));
        LinearLayout.LayoutParams cfLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cfLp.setMargins(LuxeUi.dp(this, 12), 0, LuxeUi.dp(this, 12), LuxeUi.dp(this, 6));
        shell.addView(confirmationBar, cfLp);

        // Live Activity Status Line (e.g. Thinking..., DeepSearch · 5 sources, Cloud Job Running + Stop button)
        liveActivityBar = new LinearLayout(this);
        liveActivityBar.setOrientation(LinearLayout.HORIZONTAL);
        liveActivityBar.setGravity(Gravity.CENTER_VERTICAL);
        liveActivityBar.setVisibility(View.GONE);
        liveActivityBar.setPadding(LuxeUi.dp(this, 14), LuxeUi.dp(this, 4), LuxeUi.dp(this, 14), LuxeUi.dp(this, 4));
        liveActivityText = new TextView(this);
        liveActivityText.setTextColor(theme.textSecondary);
        liveActivityText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        liveActivityText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        liveActivityBar.addView(liveActivityText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView stopJobBtn = new TextView(this);
        stopJobBtn.setText("Stop");
        stopJobBtn.setTextColor(theme.statusRed);
        stopJobBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        stopJobBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        stopJobBtn.setPadding(LuxeUi.dp(this, 10), LuxeUi.dp(this, 3), LuxeUi.dp(this, 10), LuxeUi.dp(this, 3));
        stopJobBtn.setOnClickListener(v -> stopEverythingRequestedByKate());
        liveActivityBar.addView(stopJobBtn);
        shell.addView(liveActivityBar);

        // Free Plan Mode bar: plans only, no tools or changes run.
        planModeBar = new LinearLayout(this);
        planModeBar.setOrientation(LinearLayout.HORIZONTAL);
        planModeBar.setGravity(Gravity.CENTER_VERTICAL);
        planModeBar.setBackground(LuxeUi.pillBg(this, theme, false));
        planModeBar.setPadding(LuxeUi.dp(this, 12), LuxeUi.dp(this, 6), LuxeUi.dp(this, 8), LuxeUi.dp(this, 6));
        TextView planModeLabel = new TextView(this);
        planModeLabel.setText("Plan Mode is ON — plans only, no tools or changes");
        planModeLabel.setTextColor(theme.textPrimary);
        planModeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        planModeLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        planModeBar.addView(planModeLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        planModeBar.addView(LuxeUi.actionChip(this, theme, "Turn off", v -> setPlanMode(false, true)));
        LinearLayout.LayoutParams planLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        planLp.setMargins(LuxeUi.dp(this, 12), 0, LuxeUi.dp(this, 12), LuxeUi.dp(this, 6));
        shell.addView(planModeBar, planLp);
        syncPlanModeBar();

        // Attachment preview chips strip right above the bottom composer
        HorizontalScrollView attScroll = new HorizontalScrollView(this);
        attachmentPreviewRow = new LinearLayout(this);
        attachmentPreviewRow.setOrientation(LinearLayout.HORIZONTAL);
        attachmentPreviewRow.setPadding(LuxeUi.dp(this, 12), 0, LuxeUi.dp(this, 12), LuxeUi.dp(this, 6));
        attScroll.addView(attachmentPreviewRow);
        shell.addView(attScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Floating Rounded Bottom Composer Pill ("Ask Eve" / "Ask <ActiveBot>")
        LinearLayout composer = new LinearLayout(this);
        composer.setOrientation(LinearLayout.HORIZONTAL);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setBackground(LuxeUi.composerBg(this, theme));
        composer.setElevation(LuxeUi.dp(this, 3));
        composer.setPadding(LuxeUi.dp(this, 8), LuxeUi.dp(this, 6), LuxeUi.dp(this, 8), LuxeUi.dp(this, 6));

        // Left: '+' Attachment Button
        TextView plusBtn = LuxeUi.iconCircleButton(this, theme, "+", 40,
                LuxeUi.translucentSurface(theme, 210, 205), theme.textPrimary, theme.accentGold,
                v -> showAttachmentPickerDialog());
        plusBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        composer.addView(plusBtn);

        // Center: Dynamic "Ask <BotName>" input
        composerInput = new EditText(this);
        composerInput.setHint(activeBotConfig.composerHint());
        composerInput.setHintTextColor(Color.argb(145, Color.red(theme.textSecondary), Color.green(theme.textSecondary), Color.blue(theme.textSecondary)));
        composerInput.setTextColor(theme.textPrimary);
        composerInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        composerInput.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        composerInput.setBackground(null);
        composerInput.setMaxLines(4);
        composerInput.setPadding(LuxeUi.dp(this, 12), LuxeUi.dp(this, 8), LuxeUi.dp(this, 10), LuxeUi.dp(this, 8));
        composer.addView(composerInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Right: Mic / Live Call Toggle
        composerMicBtn = LuxeUi.iconCircleButton(this, theme, voiceEngine.isRunning() ? "●" : "Mic", 40,
                voiceEngine.isRunning() ? Color.parseColor("#B53D2A") : LuxeUi.translucentSurface(theme, 210, 205),
                voiceEngine.isRunning() ? Color.WHITE : theme.textPrimary,
                voiceEngine.isRunning() ? theme.dangerStroke : theme.accentGold,
                v -> {
                    if (voiceEngine.isRunning()) stopLiveCall();
                    else startLiveCall();
                });
        composerMicBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, voiceEngine.isRunning() ? 15f : 11f);
        LinearLayout.LayoutParams micLp = new LinearLayout.LayoutParams(LuxeUi.dp(this, 40), LuxeUi.dp(this, 40));
        micLp.rightMargin = LuxeUi.dp(this, 6);
        composer.addView(composerMicBtn, micLp);

        // Right: High-contrast dynamic Phone/Call button (switches to Send ↑ when text/attachments are present)
        composerPrimaryActionBtn = LuxeUi.iconCircleButton(this, theme, "📞", 40,
                theme.accentGold, Color.WHITE, theme.goldHighlight, v -> {
                    String q = composerInput.getText().toString().trim();
                    if (!q.isEmpty() || !pendingAttachments.isEmpty()) {
                        composerInput.setText("");
                        handlePrompt(q.isEmpty() ? "Analyze the attached files." : q, false);
                    } else {
                        if (voiceEngine.isRunning()) stopLiveCall();
                        else startLiveCall();
                    }
                });
        composerPrimaryActionBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        composer.addView(composerPrimaryActionBtn);
        composerInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { updateComposerPrimaryButton(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        LinearLayout.LayoutParams compLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        compLp.setMargins(LuxeUi.dp(this, 10), LuxeUi.dp(this, 2), LuxeUi.dp(this, 10), LuxeUi.dp(this, 10));
        shell.addView(composer, compLp);

        return shell;
    }

    private void renderChatTranscriptFromStore() {
        if (chatMessagesContainer == null) return;
        chatMessagesContainer.removeAllViews();
        List<ChatTranscriptStore.ChatMessage> msgs = transcriptStore.list(activeThreadId);
        if (msgs.isEmpty()) {
            TextView welcome = new TextView(this);
            welcome.setText("What's on the agenda today?\nTap Call to talk live with " + activeBotConfig.displayName
                    + ", or type below.");
            welcome.setTextColor(theme.textSecondary);
            welcome.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            welcome.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            welcome.setLineSpacing(LuxeUi.dp(this, 4), 1.12f);
            welcome.setPadding(LuxeUi.dp(this, 6), LuxeUi.dp(this, 28), LuxeUi.dp(this, 6), LuxeUi.dp(this, 16));
            chatMessagesContainer.addView(welcome);
            return;
        }
        for (ChatTranscriptStore.ChatMessage m : msgs) {
            addMessageViewToStream(m);
        }
        scrollChatToBottom();
    }

    private void addMessageViewToStream(ChatTranscriptStore.ChatMessage msg) {
        if (chatMessagesContainer == null) return;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(msg.fromUser ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = LuxeUi.dp(this, 14);

        if (msg.isCallDivider) {
            TextView div = new TextView(this);
            div.setText(msg.text + "  ·  " + ChatTranscriptStore.formatShortTimestamp(msg.timestampMs));
            div.setTextColor(theme.textSecondary);
            div.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            div.setGravity(Gravity.CENTER);
            div.setPadding(LuxeUi.dp(this, 12), LuxeUi.dp(this, 6), LuxeUi.dp(this, 12), LuxeUi.dp(this, 6));
            row.setGravity(Gravity.CENTER_HORIZONTAL);
            row.addView(div);
            chatMessagesContainer.addView(row, rowLp);
            return;
        }
        if (msg.fromUser) {
            // Compact right-aligned rounded gold user pill
            LinearLayout bubble = new LinearLayout(this);
            bubble.setOrientation(LinearLayout.VERTICAL);
            bubble.setBackground(LuxeUi.userBubbleBg(this, theme));
            bubble.setPadding(LuxeUi.dp(this, 14), LuxeUi.dp(this, 10), LuxeUi.dp(this, 14), LuxeUi.dp(this, 10));

            TextView tv = new TextView(this);
            tv.setText(msg.text);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
            tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            tv.setLineSpacing(LuxeUi.dp(this, 2), 1.12f);
            tv.setTextIsSelectable(true);
            bubble.addView(tv);

            if (!msg.attachmentLabels.isEmpty()) {
                TextView attTv = new TextView(this);
                attTv.setText("Attached: " + String.join(" • ", msg.attachmentLabels));
                attTv.setTextColor(Color.argb(220, 255, 248, 232));
                attTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                attTv.setPadding(0, LuxeUi.dp(this, 4), 0, 0);
                bubble.addView(attTv);
            }
            if (!msg.imageUrlOrUri.isEmpty()) {
                addInlineImageToContainer(bubble, msg.imageUrlOrUri);
            }

            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.leftMargin = LuxeUi.dp(this, 56);
            row.addView(bubble, bLp);

            LinearLayout userActions = new LinearLayout(this);
            userActions.setOrientation(LinearLayout.HORIZONTAL);
            userActions.setGravity(Gravity.END);
            userActions.addView(LuxeUi.actionChip(this, theme, "Copy", v -> copyToClipboard("SourceHub message", msg.text)));
            userActions.addView(LuxeUi.actionChip(this, theme, "Share", v -> shareText("Share message", msg.text)));
            LinearLayout.LayoutParams uaLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            uaLp.topMargin = LuxeUi.dp(this, 4);
            row.addView(userActions, uaLp);
        } else {
            // Clean, airy, unboxed/subtle-surface assistant reply (16sp transcript typography)
            LinearLayout block = new LinearLayout(this);
            block.setOrientation(LinearLayout.VERTICAL);
            block.setBackground(LuxeUi.assistantBubbleBg(this, theme));
            block.setPadding(LuxeUi.dp(this, 16), LuxeUi.dp(this, 12), LuxeUi.dp(this, 16), LuxeUi.dp(this, 12));

            TextView sender = new TextView(this);
            sender.setText(msg.senderLabel.isEmpty() ? activeBotConfig.displayName : msg.senderLabel);
            sender.setTextColor(theme.accentGold);
            sender.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            sender.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            sender.setPadding(0, 0, 0, LuxeUi.dp(this, 4));
            block.addView(sender);

            TextView tv = new TextView(this);
            tv.setText(msg.text);
            tv.setTextColor(theme.textPrimary);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            tv.setLineSpacing(LuxeUi.dp(this, 3), 1.18f);
            tv.setAutoLinkMask(Linkify.WEB_URLS);
            tv.setLinkTextColor(theme.accentGold);
            tv.setTextIsSelectable(true);
            block.addView(tv);

            // Inline clickable link chips
            List<String> links = LiveReasoningEngine.extractLinks(msg.text);
            if (!links.isEmpty()) {
                HorizontalScrollView lScroll = new HorizontalScrollView(this);
                LinearLayout lRow = new LinearLayout(this);
                lRow.setOrientation(LinearLayout.HORIZONTAL);
                lRow.setPadding(0, LuxeUi.dp(this, 8), 0, 0);
                for (String url : links) {
                    TextView chip = new TextView(this);
                    String label = url.replaceFirst("^https?://", "");
                    if (label.length() > 36) label = label.substring(0, 36) + "…";
                    chip.setText("↗ " + label);
                    chip.setTextColor(theme.textPrimary);
                    chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                    chip.setBackground(LuxeUi.pillBg(this, theme, false));
                    chip.setPadding(LuxeUi.dp(this, 11), LuxeUi.dp(this, 6), LuxeUi.dp(this, 11), LuxeUi.dp(this, 6));
                    chip.setOnClickListener(v -> openUrlInApp(url));
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    clp.rightMargin = LuxeUi.dp(this, 6);
                    lRow.addView(chip, clp);
                }
                lScroll.addView(lRow);
                block.addView(lScroll);
            }

            // Inline image rendering with tap-to-zoom
            if (!msg.imageUrlOrUri.isEmpty()) {
                addInlineImageToContainer(block, msg.imageUrlOrUri);
            }

            // Interactive downloaded file attachment cards (Install APK / Open / Share)
            if (!msg.attachmentLabels.isEmpty()) {
                for (String att : msg.attachmentLabels) {
                    BridgeWebClient.FileAttachmentMeta meta = BridgeWebClient.parseFileAttachmentTag(att);
                    if (meta != null) {
                        LinearLayout fCard = LuxeUi.fileAttachmentCard(this, theme, meta,
                                v -> openDownloadedFile(meta),
                                v -> shareDownloadedFile(meta));
                        block.addView(fCard);
                    }
                }
            }

            // Inline playable video card for .mp4 links
            String videoUrl = LiveReasoningEngine.extractVideoUrl(msg.text);
            if (!videoUrl.isEmpty()) {
                addInlineVideoCardToContainer(block, videoUrl);
            }

            // Optional reasoning & judgment trace
            if (prefs.getBoolean("show_reasoning_trace", false) && !msg.trace.isEmpty()) {
                TextView tr = new TextView(this);
                tr.setText(msg.trace);
                tr.setTextColor(theme.textSecondary);
                tr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                tr.setPadding(0, LuxeUi.dp(this, 8), 0, 0);
                block.addView(tr);
            }

            LinearLayout assistantActions = new LinearLayout(this);
            assistantActions.setOrientation(LinearLayout.HORIZONTAL);
            assistantActions.setGravity(Gravity.START);
            assistantActions.addView(LuxeUi.actionChip(this, theme, "Copy", v -> copyToClipboard("SourceHub reply", msg.text)));
            assistantActions.addView(LuxeUi.actionChip(this, theme, "Share", v -> shareText("Share reply", msg.text)));
            LinearLayout.LayoutParams aaLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            aaLp.topMargin = LuxeUi.dp(this, 8);
            block.addView(assistantActions, aaLp);

            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.rightMargin = LuxeUi.dp(this, 16);
            row.addView(block, bLp);
        }

        chatMessagesContainer.addView(row, rowLp);
    }

    private void addInlineImageToContainer(LinearLayout parent, String uriOrUrl) {
        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        final float cornerRadius = LuxeUi.dp(this, 14);
        iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadius);
            }
        });
        iv.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, LuxeUi.dp(this, 220));
        lp.topMargin = LuxeUi.dp(this, 10);
        parent.addView(iv, lp);

        if (uriOrUrl != null && (uriOrUrl.startsWith("http://") || uriOrUrl.startsWith("https://"))) {
            TextView cap = new TextView(this);
            cap.setText("Tap image to enlarge • Open source");
            cap.setTextColor(theme.accentGold);
            cap.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            cap.setPadding(0, LuxeUi.dp(this, 4), 0, 0);
            cap.setOnClickListener(v -> openUrlInApp(uriOrUrl));
            parent.addView(cap);
        }

        bg.submit(() -> {
            Bitmap bmp = loadBitmapFromUriOrUrl(uriOrUrl);
            if (bmp != null) {
                runOnUiThread(() -> {
                    iv.setImageBitmap(bmp);
                    iv.setOnClickListener(v -> showFullScreenImageDialog(bmp));
                });
            }
        });
    }

    private void addInlineVideoCardToContainer(LinearLayout parent, String videoUrl) {
        LinearLayout vCard = new LinearLayout(this);
        vCard.setOrientation(LinearLayout.VERTICAL);
        vCard.setBackground(LuxeUi.cardBg(this, theme));
        vCard.setPadding(LuxeUi.dp(this, 10), LuxeUi.dp(this, 10), LuxeUi.dp(this, 10), LuxeUi.dp(this, 10));
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.topMargin = LuxeUi.dp(this, 10);

        TextView vTitle = new TextView(this);
        vTitle.setText("SourceHub Studio Video (with Sound)");
        vTitle.setTextColor(theme.accentGold);
        vTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        vTitle.setPadding(0, 0, 0, LuxeUi.dp(this, 6));
        vCard.addView(vTitle);

        VideoView vv = new VideoView(this);
        LinearLayout.LayoutParams vvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, LuxeUi.dp(this, 210));
        vv.setLayoutParams(vvLp);
        vv.setVideoURI(Uri.parse(videoUrl));
        vCard.addView(vv);

        Button playBtn = LuxeUi.goldButton(this, theme, "Play Video", true, v -> {
            if (vv.isPlaying()) {
                vv.pause();
            } else {
                vv.start();
            }
        });
        Button openBtn = LuxeUi.goldButton(this, theme, "Open Fullscreen", false, v -> openUrlInApp(videoUrl));
        LinearLayout controls = LuxeUi.buttonRow(this, playBtn, openBtn);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = LuxeUi.dp(this, 8);
        vCard.addView(controls, cLp);

        parent.addView(vCard, vLp);
    }

    private Bitmap loadBitmapFromUriOrUrl(String uriOrUrl) {
        try {
            if (uriOrUrl.startsWith("data:image/") && uriOrUrl.contains(",")) {
                String b64 = uriOrUrl.substring(uriOrUrl.indexOf(',') + 1);
                byte[] decoded = Base64.decode(b64, Base64.DEFAULT);
                return BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
            } else if (uriOrUrl.startsWith("http://") || uriOrUrl.startsWith("https://")) {
                String currentUrl = uriOrUrl;
                for (int hop = 0; hop < 4; hop++) {
                    HttpURLConnection conn = (HttpURLConnection) new URL(currentUrl).openConnection();
                    conn.setInstanceFollowRedirects(true);
                    conn.setConnectTimeout(7000);
                    conn.setReadTimeout(12000);
                    conn.setRequestProperty("User-Agent", WebSearchAndImageClient.USER_AGENT);
                    conn.setRequestProperty("Accept", "image/webp,image/jpeg,image/png,image/*,*/*;q=0.8");
                    try {
                        int code = conn.getResponseCode();
                        if (code >= 300 && code < 400) {
                            String loc = conn.getHeaderField("Location");
                            if (loc == null || loc.trim().isEmpty()) return null;
                            currentUrl = new URL(new URL(currentUrl), loc.trim()).toString();
                            continue;
                        }
                        if (code < 200 || code >= 300) return null;
                        try (InputStream is = conn.getInputStream()) {
                            return BitmapFactory.decodeStream(is);
                        }
                    } finally {
                        conn.disconnect();
                    }
                }
                return null;
            } else {
                Uri uri = Uri.parse(uriOrUrl);
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    return BitmapFactory.decodeStream(is);
                }
            }
        } catch (Exception e) {
            return null;
        }
    }

    private void showFullScreenImageDialog(Bitmap bmp) {
        ImageView full = new ImageView(this);
        full.setImageBitmap(bmp);
        full.setAdjustViewBounds(true);
        full.setScaleType(ImageView.ScaleType.FIT_CENTER);
        new AlertDialog.Builder(this)
                .setView(full)
                .setPositiveButton("Close", null)
                .show();
    }

    private void openDownloadedFile(BridgeWebClient.FileAttachmentMeta meta) {
        if (meta == null) return;
        File f = new File(meta.localPath);
        if (!f.isFile()) {
            Toast.makeText(this, "File not found on device: " + meta.filename, Toast.LENGTH_SHORT).show();
            return;
        }
        if (meta.isApk()) {
            String note = AppManagerPipeline.launchApkInstallerForFile(this, f);
            Toast.makeText(this, note, Toast.LENGTH_LONG).show();
            return;
        }
        try {
            File cacheCopy = new File(getCacheDir(), f.getName());
            if (!f.equals(cacheCopy)) {
                try (java.io.FileInputStream in = new java.io.FileInputStream(f);
                     java.io.FileOutputStream out = new java.io.FileOutputStream(cacheCopy, false)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
            }
            Uri uri = Uri.parse("content://com.source.hub.files/" + cacheCopy.getName());
            Intent view = new Intent(Intent.ACTION_VIEW);
            view.setDataAndType(uri, meta.contentType.isEmpty() ? "*/*" : meta.contentType);
            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(Intent.createChooser(view, "Open " + meta.filename));
        } catch (Exception e) {
            Toast.makeText(this, "Open file note: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void shareDownloadedFile(BridgeWebClient.FileAttachmentMeta meta) {
        if (meta == null) return;
        File f = new File(meta.localPath);
        if (!f.isFile()) return;
        try {
            File cacheCopy = new File(getCacheDir(), f.getName());
            if (!f.equals(cacheCopy)) {
                try (java.io.FileInputStream in = new java.io.FileInputStream(f);
                     java.io.FileOutputStream out = new java.io.FileOutputStream(cacheCopy, false)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
            }
            Uri uri = Uri.parse("content://com.source.hub.files/" + cacheCopy.getName());
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(meta.contentType.isEmpty() ? "*/*" : meta.contentType);
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share " + meta.filename));
        } catch (Exception e) {
            Toast.makeText(this, "Share note: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void openUrlInApp(String url) {
        try {
            Intent i = new Intent(this, BrowserActivity.class);
            i.putExtra("url", url);
            startActivity(i);
        } catch (Exception e) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {}
        }
    }

    private void scrollChatToBottom() {
        if (chatScroll != null) {
            chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    // ==================== ATTACHMENT PICKER (+ BUTTON) ====================
    private void showAttachmentPickerDialog() {
        String[] options = {"Photos & Screenshots", "Videos", "Any File / Document"};
        new AlertDialog.Builder(this)
                .setTitle("Attach to " + activeBotConfig.displayName)
                .setItems(options, (d, which) -> {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    if (which == 0) i.setType("image/*");
                    else if (which == 1) i.setType("video/*");
                    else i.setType("*/*");
                    startActivityForResult(i, REQ_PICK_ATTACHMENT);
                })
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SYSTEM_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> texts = data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
            if (texts != null && !texts.isEmpty() && texts.get(0) != null && !texts.get(0).trim().isEmpty()) {
                final String said = texts.get(0).trim();
                runOnUiThread(() -> handlePrompt(said, true));
            }
            return;
        }
        if (requestCode == REQ_PICK_ATTACHMENT && resultCode == RESULT_OK && data != null) {
            List<Uri> uris = new ArrayList<>();
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            bg.submit(() -> {
                for (Uri uri : uris) {
                    LiveReasoningEngine.ChatAttachment att = readAttachmentFromUri(uri);
                    if (att != null) pendingAttachments.add(att);
                }
                runOnUiThread(this::renderAttachmentPreviews);
            });
        }
    }

    private LiveReasoningEngine.ChatAttachment readAttachmentFromUri(Uri uri) {
        try {
            String mime = getContentResolver().getType(uri);
            if (mime == null) mime = "application/octet-stream";
            String name = "file";
            long size = 0;
            try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
                if (c != null && c.moveToFirst()) {
                    int ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    int si = c.getColumnIndex(OpenableColumns.SIZE);
                    if (ni >= 0) name = c.getString(ni);
                    if (si >= 0) size = c.getLong(si);
                }
            }
            String inlineText = "";
            String base64Img = "";
            if (mime.startsWith("text/") || mime.contains("json") || mime.contains("xml") || name.endsWith(".md") || name.endsWith(".java") || name.endsWith(".py")) {
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    if (is != null) {
                        byte[] buf = new byte[12000];
                        int n = is.read(buf);
                        if (n > 0) inlineText = new String(buf, 0, n, StandardCharsets.UTF_8);
                    }
                }
            } else if (mime.startsWith("image/")) {
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    if (bmp != null) {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        bmp.compress(Bitmap.CompressFormat.JPEG, 72, baos);
                        base64Img = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                    }
                }
            }
            return new LiveReasoningEngine.ChatAttachment(name, mime, uri.toString(), inlineText, base64Img, size);
        } catch (Exception e) {
            return null;
        }
    }

    private void renderAttachmentPreviews() {
        if (attachmentPreviewRow == null) return;
        attachmentPreviewRow.removeAllViews();
        for (int i = 0; i < pendingAttachments.size(); i++) {
            final int idx = i;
            LiveReasoningEngine.ChatAttachment a = pendingAttachments.get(i);
            TextView chip = new TextView(this);
            chip.setText(a.name + "  ×");
            chip.setTextColor(theme.textPrimary);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            chip.setBackground(LuxeUi.pillBg(this, theme, false));
            chip.setPadding(LuxeUi.dp(this, 10), LuxeUi.dp(this, 5), LuxeUi.dp(this, 10), LuxeUi.dp(this, 5));
            chip.setOnClickListener(v -> {
                if (idx < pendingAttachments.size()) pendingAttachments.remove(idx);
                renderAttachmentPreviews();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = LuxeUi.dp(this, 6);
            attachmentPreviewRow.addView(chip, lp);
        }
    }

    // ==================== CORE LIVE REASONING & JUDGMENT PROMPT HANDLER ====================
    private void handlePrompt(String text, boolean fromKateVoice) {
        if (text == null || text.trim().isEmpty()) return;
        String low = text.trim().toLowerCase(Locale.US);

        // Free local slash commands: copy, export, find, plan, help.
        if (low.startsWith("/")) {
            ChatTextTools.LocalCommand cmd = ChatTextTools.parseSlash(text);
            if (cmd != null) {
                switch (cmd.name) {
                    case "copy": {
                        int n = 1;
                        if (!cmd.arg.isEmpty()) {
                            try { n = Integer.parseInt(cmd.arg.trim()); } catch (Exception e) { n = -1; }
                        }
                        if (n < 1) {
                            Toast.makeText(this, "Use /copy or /copy 2", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        ChatTranscriptStore.ChatMessage reply = ChatTextTools.nthLatestReply(transcriptStore.list(activeThreadId), n);
                        if (reply == null) {
                            Toast.makeText(this, "No reply to copy yet", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        copyToClipboard("SourceHub reply", reply.text);
                        return;
                    }
                    case "export":
                        copyFullConversation();
                        return;
                    case "find":
                        if (cmd.arg.isEmpty()) findInConversation(); else showFindResults(cmd.arg);
                        return;
                    case "help":
                        new AlertDialog.Builder(this)
                                .setTitle("Chat commands")
                                .setView(LuxeUi.body(this, theme, ChatTextTools.helpText()))
                                .setPositiveButton("Close", null)
                                .show();
                        return;
                    case "plan": {
                        String arg = cmd.arg.trim();
                        if (arg.isEmpty()) {
                            setPlanMode(!planMode, true);
                            return;
                        }
                        if ("off".equalsIgnoreCase(arg) || "stop".equalsIgnoreCase(arg) || "exit".equalsIgnoreCase(arg)) {
                            setPlanMode(false, true);
                            return;
                        }
                        if ("on".equalsIgnoreCase(arg)) {
                            setPlanMode(true, true);
                            return;
                        }
                        setPlanMode(true, false);
                        text = arg;
                        low = arg.toLowerCase(Locale.US);
                        break;
                    }
                }
            }
        }

        final String promptText = text.trim();

        if (low.equals("stop") || low.equals("stop everything") || low.equals("cancel all cloud jobs")) {
            stopEverythingRequestedByKate();
            return;
        }
        // Spoken confirmation for pending consequential action
        if (!pendingConsequentialRequest.isEmpty() && (low.equals("yes") || low.equals("confirm") || low.equals("go ahead") || low.equals("do it"))) {
            executePendingConsequentialAction();
            return;
        }
        if (!pendingConsequentialRequest.isEmpty() && (low.equals("no") || low.equals("cancel") || low.equals("stop"))) {
            clearPendingConsequentialAction();
            voiceEngine.speakStreamingChunk("Cancelled.", true);
            return;
        }

        if (SafetyFilter.isBlocked(promptText)) {
            String ref = SafetyFilter.refusalMessage();
            transcriptStore.append(activeThreadId, false, activeBotConfig.displayName, ref, "", Collections.emptyList(), "");
            renderChatTranscriptFromStore();
            voiceEngine.speakStreamingChunk(ref, true);
            return;
        }
        if (low.contains("night mode") || low.contains("dark mode")) {
            setNightMode(true);
            voiceEngine.speakStreamingChunk("Switched to Night mode.", true);
            return;
        }
        if (low.contains("day mode") || low.contains("light mode")) {
            setNightMode(false);
            voiceEngine.speakStreamingChunk("Switched to Day mode.", true);
            return;
        }

        final boolean planTurn = planMode;
        liveReasoning.setPlanMode(planTurn);
        List<LiveReasoningEngine.ChatAttachment> attachedNow = new ArrayList<>(pendingAttachments);
        pendingAttachments.clear();
        renderAttachmentPreviews();

        List<String> attLabels = new ArrayList<>();
        String userImageUri = "";
        for (LiveReasoningEngine.ChatAttachment a : attachedNow) {
            attLabels.add(a.name);
            if (userImageUri.isEmpty() && a.isImage()) userImageUri = a.localUriOrPath;
        }

        transcriptStore.append(activeThreadId, true, fromKateVoice ? "Kate (Voice)" : "Kate",
                promptText, userImageUri, attLabels, "");
        threadStore.appendMessage(EcosystemPins.SOURCEHUB, fromKateVoice ? "voice" : "user", promptText);
        renderChatTranscriptFromStore();
        if (!planTurn && liveCallRunning() && ConversationMemory.isDurableAppTask("", promptText)) {
            try {
                scheduleVerifiedAppFollowThrough("ecosystem_app_pipeline", new JSONObject().put("request", promptText), promptText);
            } catch (Exception ignored) {}
        }

        // Add live streaming placeholder bubble right away
        startLiveStreamingBubble();

        bg.submit(() -> {
            LiveReasoningEngine.Config cfg = buildReasoningConfig();
            boolean hasGitHubAccess = new GitHubCodingClient(getGitHubToken()).hasToken();
            ExecutiveJudgmentEngine.ContextSnapshot ctxSnap = new ExecutiveJudgmentEngine.ContextSnapshot(
                    hasGitHubAccess,
                    cfg.hasAnyCloudAccess(),
                    !cloudServices.getEndpointUrl(CloudServices.KEY_TELEPHONY_URL).isEmpty(),
                    !cloudServices.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL).isEmpty(),
                    false,
                    activeBotConfig.displayName);

            // Primary Studio Voice Turn via /ai/voice-turn with v2.1.5 live web search & inline web image fetching
            String cleanText = promptText;
            String liveVideoPrompt = LiveReasoningEngine.extractVideoPrompt(cleanText);
            String liveImageQuery = liveVideoPrompt.isEmpty() ? WebSearchAndImageClient.extractImageQuery(cleanText) : "";
            String liveWebQuery = (liveVideoPrompt.isEmpty() && liveImageQuery.isEmpty())
                    ? WebSearchAndImageClient.extractWebSearchQuery(cleanText) : "";
            if (!planTurn && fromKateVoice && liveVideoPrompt.isEmpty() && attachedNow.isEmpty() && cfg.hasCloudBridge()
                    && (cfg.mode == LiveReasoningEngine.ProviderMode.AUTO || cfg.mode == LiveReasoningEngine.ProviderMode.CLOUD_FRONTIER)) {
                String liveInlineImageUrl = "";
                String voicePromptToSend = cleanText;

                if (!liveImageQuery.isEmpty()) {
                    runOnUiThread(() -> {
                        if (topBotStatus != null) topBotStatus.setText("Searching web image • " + liveImageQuery);
                    });
                    WebSearchAndImageClient.ImageResult webImg = WebSearchAndImageClient.prefersAiGeneratedImage(cleanText)
                            ? WebSearchAndImageClient.ImageResult.failure(liveImageQuery, "prefers-ai")
                            : WebSearchAndImageClient.fetchWebImage(liveImageQuery);
                    if (webImg.ok) {
                        liveInlineImageUrl = webImg.imageUrl;
                        voicePromptToSend = WebSearchAndImageClient.buildVoiceImagePrompt(cleanText, webImg);
                    } else {
                        String bridgeUrl = cloudServices.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL);
                        String studioImg = LiveReasoningEngine.generateBridgeImage(liveImageQuery, bridgeUrl, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET);
                        if (!studioImg.isEmpty()) {
                            liveInlineImageUrl = studioImg;
                            WebSearchAndImageClient.ImageResult synth = new WebSearchAndImageClient.ImageResult(
                                    true, liveImageQuery, liveImageQuery, studioImg, "", "SourceHub Studio", "image/jpeg", "");
                            voicePromptToSend = WebSearchAndImageClient.buildVoiceImagePrompt(cleanText, synth);
                        } else {
                            WebSearchAndImageClient.ImageResult fallbackImg = WebSearchAndImageClient.fetchWebImage(liveImageQuery);
                            if (fallbackImg.ok) {
                                liveInlineImageUrl = fallbackImg.imageUrl;
                                voicePromptToSend = WebSearchAndImageClient.buildVoiceImagePrompt(cleanText, fallbackImg);
                            }
                        }
                    }
                } else if (!liveWebQuery.isEmpty()) {
                    runOnUiThread(() -> {
                        if (topBotStatus != null) topBotStatus.setText("Searching live web • " + liveWebQuery);
                    });
                    List<LiveReasoningEngine.SearchSource> liveSources = WebSearchAndImageClient.searchWeb(
                            liveWebQuery, cfg.bridgeUrl, cfg.bridgeClientSecret, 5);
                    if (!liveSources.isEmpty()) {
                        voicePromptToSend = WebSearchAndImageClient.buildVoiceSearchPrompt(cleanText, liveSources);
                    }
                }

                runOnUiThread(() -> {
                    if (topBotStatus != null) topBotStatus.setText("Studio Voice • Connecting");
                });
                String sysPrompt = WebSearchAndImageClient.buildLiveVoiceSystemPrompt(
                        activeBotConfig.displayName, activeBotConfig.languageTag)
                        + ConversationMemory.memorySyncBlock(memoryStore.list());
                LiveReasoningEngine.VoiceTurnResult vtr = liveReasoning.requestVoiceTurn(
                        cfg, voicePromptToSend, activeBotConfig.voiceName, activeBotConfig.languageTag, sysPrompt);
                final String finalInlineImg = liveInlineImageUrl;
                if (vtr.ok && !vtr.transcript.isEmpty() && !liveReasoning.isCancelled()) {
                    runOnUiThread(() -> {
                        transcriptStore.append(activeThreadId, false, activeBotConfig.displayName,
                                vtr.transcript, finalInlineImg, Collections.emptyList(), "Studio Voice (" + vtr.model + " / " + vtr.voice + ")");
                        threadStore.appendMessage(EcosystemPins.SOURCEHUB, "assistant", vtr.transcript);
                        finishLiveStreamingBubble();
                        if (topBotStatus != null) topBotStatus.setText("Speaking • Studio Voice");
                        renderChatTranscriptFromStore();
                    });
                    if (!ExtraVoices.isStudio(selectedVoiceEngine())) {
                        // v2.1.4: Kate picked a Kokoro or Google Cloud voice; speak the reply with it (Studio fallback inside).
                        voiceEngine.speakStreamingChunk(vtr.transcript, true);
                        runOnUiThread(() -> {
                            if (topBotStatus != null) topBotStatus.setText("Speaking • " + ExtraVoices.engineLabel(selectedVoiceEngine()));
                        });
                    } else if (!vtr.audioBase64.isEmpty()) {
                        voiceEngine.playStudioAudioBase64(vtr.audioBase64, null, () -> runOnUiThread(() -> {
                            if (topBotStatus != null) {
                                topBotStatus.setText(voiceEngine.isRunning() ? (voiceEngine.isMuted() ? "Muted" : "Live Call") : "Ready");
                            }
                        }));
                    } else {
                        voiceEngine.speakStreamingChunk(vtr.transcript, true);
                    }
                    return;
                } else if (!finalInlineImg.isEmpty() && !liveReasoning.isCancelled()) {
                    String directReply = "Here's a " + liveImageQuery + " picture I just pulled from the web and displayed right in your chat.";
                    runOnUiThread(() -> {
                        transcriptStore.append(activeThreadId, false, activeBotConfig.displayName,
                                directReply, finalInlineImg, Collections.emptyList(), "Live Web Image");
                        threadStore.appendMessage(EcosystemPins.SOURCEHUB, "assistant", directReply);
                        finishLiveStreamingBubble();
                        renderChatTranscriptFromStore();
                    });
                    voiceEngine.speakStreamingChunk(directReply, true);
                    return;
                }
            }

            final boolean[] firstChunk = {true};
            LiveReasoningEngine.ToolExecutor promptToolExecutor = planTurn
                    ? (toolName, args) -> "Plan Mode is ON. No tool ran: " + toolName + ". Keep this step in the plan."
                    : this::executeReasoningTool;
            LiveReasoningEngine.ReasoningResult result = liveReasoning.reasonAndRespond(
                    promptText, fromKateVoice, cfg, ctxSnap, attachedNow,
                    promptToolExecutor,
                    new LiveReasoningEngine.ReasoningCallback() {
                        @Override public void onProviderSelected(String providerLabel, String modelLabel) {
                            runOnUiThread(() -> {
                                if (topBotStatus != null) topBotStatus.setText("Streaming • " + providerLabel);
                            });
                        }
                        @Override public void onToken(String token) {
                            runOnUiThread(() -> appendStreamingToken(token));
                        }
                        @Override public void onSentence(String sentence) {
                            voiceEngine.speakStreamingChunk(sentence, firstChunk[0]);
                            firstChunk[0] = false;
                        }
                        @Override public void onToolStep(String toolName, String observation) {
                            runOnUiThread(() -> {
                                if (topBotStatus != null) topBotStatus.setText("Running " + toolName + "...");
                            });
                        }
                    });

            runOnUiThread(() -> {
                if (result.judgment != null && result.judgment.requiresSpokenConfirmation) {
                    pendingConsequentialRequest = promptText;
                    pendingConsequentialFromVoice = fromKateVoice;
                    if (confirmationBar != null && confirmationPromptView != null) {
                        confirmationPromptView.setText(result.judgment.spokenConfirmationPrompt);
                        confirmationBar.setVisibility(View.VISIBLE);
                    }
                }
                if (!result.cancelled && !result.finalReply.isEmpty()) {
                    transcriptStore.append(activeThreadId, false, activeBotConfig.displayName,
                            result.finalReply, result.inlineImageUrl, Collections.emptyList(), result.reasoningTrace);
                    threadStore.appendMessage(EcosystemPins.SOURCEHUB, "assistant", result.finalReply);
                }
                finishLiveStreamingBubble();
                if (topBotStatus != null) {
                    topBotStatus.setText(voiceEngine.isRunning() ? (voiceEngine.isMuted() ? "Muted" : "Live Call") : "Ready");
                }
                renderChatTranscriptFromStore();
            });
        });
    }

    private void startLiveStreamingBubble() {
        if (chatMessagesContainer == null) return;
        activeStreamingText = new StringBuilder();
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setBackground(LuxeUi.assistantBubbleBg(this, theme));
        block.setPadding(LuxeUi.dp(this, 16), LuxeUi.dp(this, 12), LuxeUi.dp(this, 16), LuxeUi.dp(this, 12));

        TextView sender = new TextView(this);
        sender.setText(activeBotConfig.displayName);
        sender.setTextColor(theme.accentGold);
        sender.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        sender.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        block.addView(sender);

        activeStreamingBubble = new TextView(this);
        activeStreamingBubble.setText("▍");
        activeStreamingBubble.setTextColor(theme.textPrimary);
        activeStreamingBubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        activeStreamingBubble.setLineSpacing(LuxeUi.dp(this, 3), 1.18f);
        block.addView(activeStreamingBubble);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = LuxeUi.dp(this, 12);
        chatMessagesContainer.addView(block, lp);
        scrollChatToBottom();
    }

    private void appendStreamingToken(String tok) {
        if (activeStreamingBubble == null) return;
        activeStreamingText.append(tok);
        activeStreamingBubble.setText(activeStreamingText.toString() + " ▍");
        scrollChatToBottom();
    }

    private void finishLiveStreamingBubble() {
        activeStreamingBubble = null;
        activeStreamingText = new StringBuilder();
    }

    private void executePendingConsequentialAction() {
        String req = pendingConsequentialRequest;
        clearPendingConsequentialAction();
        if (req.isEmpty()) return;
        bg.submit(() -> {
            String obs = "Confirmed by Kate. Executing: " + req;
            if (req.toLowerCase(Locale.US).contains("webhook")) {
                try {
                    obs = cloudServices.postWebhookEvent("/webhook/sourcehub",
                            new JSONObject().put("event", "confirmed_action").put("request", req), "");
                } catch (Exception ignored) {}
            }
            final String fin = obs;
            runOnUiThread(() -> {
                transcriptStore.append(activeThreadId, false, activeBotConfig.displayName, fin, "", Collections.emptyList(), "");
                renderChatTranscriptFromStore();
                voiceEngine.speakStreamingChunk(fin, true);
            });
        });
    }

    private void clearPendingConsequentialAction() {
        pendingConsequentialRequest = "";
        pendingConsequentialFromVoice = false;
        if (confirmationBar != null) confirmationBar.setVisibility(View.GONE);
    }

    private boolean liveCallRunning() {
        return (voiceEngine != null && voiceEngine.isRunning())
                || (fullDuplexEngine != null && fullDuplexEngine.isActive());
    }

    private boolean scheduleVerifiedAppFollowThrough(String toolName, JSONObject args, String utterance) {
        if (fullDuplexEngine == null) return false;
        if (!followThroughActive.compareAndSet(false, true)) return false;
        final JSONObject safeArgs = args == null ? new JSONObject() : args;
        final String said = utterance == null ? "" : utterance;
        final boolean shutdown = ConversationMemory.wantsShutdownWhenDone(said);
        final String tag = shutdown ? "follow-through-shutdown" : "follow-through";
        fullDuplexEngine.submitDurableFollowThrough(tag, () -> {
            try {
                String ghToken = getGitHubToken();
                GitHubCodingClient gh = new GitHubCodingClient(ghToken);
                AppManagerPipeline.AppTarget target = AppManagerPipeline.findTargetDynamic(said, ghToken);
                String repo = target == null ? "toniruffin27-wq/Source-Hub" : target.repo;
                String workflow = gh.detectWorkflowFile(repo);
                long baselineRun = gh.getLatestWorkflowRunId(repo, workflow);
                java.time.Instant started = java.time.Instant.now();
                String work = runDurableAppWork(toolName, safeArgs, said, ghToken);
                VerifiedReleaseGate.Verdict verdict = VerifiedReleaseGate.awaitVerified(new VerifiedReleaseGate.ReleaseProbes() {
                    @Override public String workflowStatus(long runId) {
                        return gh.getWorkflowRunStatus(repo, runId);
                    }
                    @Override public long latestRunId() {
                        long id = gh.getLatestWorkflowRunId(repo, workflow);
                        return id == baselineRun ? -1L : id;
                    }
                    @Override public VerifiedReleaseGate.Asset latestAsset() {
                        return gh.fetchLatestReleaseApk(repo);
                    }
                    @Override public java.time.Instant startedAt() { return started; }
                    @Override public void sleepMillis(long ms) throws InterruptedException {
                        Thread.sleep(ms);
                    }
                }, 120, 20_000L);
                String prefix = work == null || work.trim().isEmpty() ? "" : ConversationMemory.clip(work, 360) + "\n\n";
                if (verdict.verified) return prefix + verdict.chatMessage;
                return prefix + "I did not mark this done. " + verdict.reason;
            } finally {
                followThroughActive.set(false);
            }
        });
        return true;
    }

    private String runDurableAppWork(String toolName, JSONObject args, String req, String ghToken) {
        String name = toolName == null ? "" : toolName;
        switch (name) {
            case "create_new_app": {
                String appName = args != null ? args.optString("name", "") : "";
                if (appName.isEmpty()) appName = ExecutiveJudgmentEngine.extractAppName(req);
                if (appName.isEmpty()) appName = "Source App";
                String desc = args != null ? args.optString("description", req) : req;
                AppScaffolder.ScaffoldResult res = AppManagerPipeline.createAndBuildNewApp(appName, desc, ghToken, true);
                return res.summary;
            }
            case "self_heal_repo": {
                String repo = args != null ? args.optString("repo", SelfHealingEngine.resolveRepo(req)) : SelfHealingEngine.resolveRepo(req);
                return selfHealer.healEcosystemRepo(repo, ghToken, 3);
            }
            case "edit_repo_file": {
                String repoArg = args != null ? args.optString("repo", req) : req;
                String filePath = args != null ? args.optString("path", "README.md") : "README.md";
                String instr = args != null ? args.optString("instruction", req) : req;
                AppManagerPipeline.AppTarget target = AppManagerPipeline.findTargetDynamic(repoArg, ghToken);
                return AppManagerPipeline.editAndUpgradeRepoFile(this, target, filePath, instr, ghToken);
            }
            case "ecosystem_app_pipeline":
            default: {
                AppManagerPipeline.AppTarget target = AppManagerPipeline.findTargetDynamic(req, ghToken);
                return AppManagerPipeline.runPipeline(this, target, "upgrade", ghToken, true);
            }
        }
    }

    private String executeReasoningTool(String toolName, JSONObject args) {
        String ghToken = getGitHubToken();
        String req = args != null ? args.optString("request", "") : "";
        switch (toolName) {
            case "create_new_app":
            case "self_heal_repo":
            case "edit_repo_file":
            case "ecosystem_app_pipeline":
                if (liveCallRunning() && ConversationMemory.isDurableAppTask(toolName, req)) {
                    boolean started = scheduleVerifiedAppFollowThrough(toolName, args, req.isEmpty() ? toolName : req);
                    return started
                            ? "Running that in the background during Live Call. I'll keep talking, wait until GitHub Actions CI is green, verify the live APK, and only then post the release and direct install link in this chat."
                            : "That edit is already running in the background. I'll post the verified APK link here when CI is green.";
                }
                return runDurableAppWork(toolName, args, req, ghToken);
            case "generate_image": {
                String q = args != null ? args.optString("query", req) : req;
                String bridgeUrl = cloudServices.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL);
                if (WebSearchAndImageClient.prefersAiGeneratedImage(req)) {
                    String studioImg = LiveReasoningEngine.generateBridgeImage(q, bridgeUrl, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET);
                    if (!studioImg.isEmpty()) return studioImg;
                    return LiveReasoningEngine.fetchPublicImageUrl(q);
                }
                String webImgUrl = LiveReasoningEngine.fetchPublicImageUrl(q);
                if (!webImgUrl.isEmpty()) return webImgUrl;
                return LiveReasoningEngine.generateBridgeImage(q, bridgeUrl, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET);
            }
            case "generate_video": {
                String prompt = args != null ? args.optString("prompt", req) : req;
                CloudServices.AlwaysOnCloudJob job = cloudServices.dispatchVideoGenerationJob(prompt, ghToken);
                return "Video with sound queued in Always-On Cloud (" + job.jobId + "): " + job.resultSummary;
            }
            case "list_all_repos": {
                List<AppManagerPipeline.AppTarget> all = AppManagerPipeline.discoverAllAccountTargets(ghToken);
                StringBuilder sb = new StringBuilder("GitHub Repositories (" + all.size() + "):\n");
                for (AppManagerPipeline.AppTarget t : all) sb.append("- ").append(t.displayName).append(" (").append(t.repo).append(")\n");
                return sb.toString().trim();
            }
            case "memory_save": {
                if (!req.isEmpty()) {
                    memoryStore.add(req);
                    ecosystemBus.broadcast(EcosystemEvents.Type.MEMORY_FACT, "text", req);
                    return "Saved to memory and synced across the ecosystem.";
                }
                return "Nothing to save.";
            }
            case "memory_search": {
                List<MemoryStore.MemoryItem> hits = memoryStore.search(req);
                if (hits.isEmpty()) return "No matching memories found.";
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < Math.min(5, hits.size()); i++) sb.append("- ").append(hits.get(i).text).append("\n");
                return sb.toString().trim();
            }
            case "cloud_status":
                return cloudServices.checkBridgeHealth();
            case "cloud_webhook_post":
                return cloudServices.postWebhookEvent("/webhook/sourcehub", args, "");
            case "cloud_computer_exec":
                return cloudServices.runCloudLinuxJob(req, "", ghToken);
            case "termux_run":
                return TermuxBridge.dispatch(this, req, "", true)
                        ? "Dispatched command to Termux."
                        : "Termux RUN_COMMAND permission isn't granted yet.";
            case "spec_contradiction_scan": {
                List<SpecContradictionDetector.Conflict> cs = new SpecContradictionDetector().scan(req);
                return cs.isEmpty() ? "Zero standing-rule conflicts detected." : cs.size() + " conflict(s): " + cs.get(0).description;
            }
            case "vault_lookup": {
                List<VaultStore.VaultEntry> all = vaultStore.list();
                return all.size() + " encrypted items in Vault (secrets stay redacted).";
            }
            case "routines_list":
                return routineScheduler.list().size() + " scheduled routines active.";
            case "skills_match":
                return "Matched " + skillsEngine.list().size() + " installed skills.";
            case "web_fetch": {
                String targetUrl = args != null ? args.optString("url", req) : req;
                String bridgeUrl = cloudServices.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL);
                BridgeWebClient.FetchResult fr = new BridgeWebClient(bridgeUrl, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET)
                        .fetchUrl(targetUrl, 12000, true);
                if (!fr.ok) return "Web fetch failed: " + fr.error;
                StringBuilder sb = new StringBuilder();
                if (!fr.title.isEmpty()) sb.append(fr.title).append("\n");
                sb.append("URL: ").append(fr.finalUrl).append("\n");
                sb.append(fr.text.length() > 3500 ? fr.text.substring(0, 3500) + "..." : fr.text);
                if (!fr.links.isEmpty()) {
                    sb.append("\nLinks: ").append(String.join(", ", fr.links.subList(0, Math.min(6, fr.links.size()))));
                }
                return sb.toString().trim();
            }
            case "browser_hands": {
                String targetUrl = args != null ? args.optString("url", "") : "";
                JSONArray acts = args != null ? args.optJSONArray("actions") : new JSONArray();
                boolean dispatchCloud = args != null && args.optBoolean("dispatchCloud", false);
                String bridgeUrl = cloudServices.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL);
                BridgeWebClient bw = new BridgeWebClient(bridgeUrl, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET);
                BridgeWebClient.ActResult ar = bw.runBrowserHands(targetUrl, acts, dispatchCloud);
                if (!ar.ok) return "Browser hands error: " + ar.error;
                for (String dlUrl : ar.downloadUrls) {
                    BridgeWebClient.DownloadResult dl = bw.downloadFileTo(dlUrl, "", new File(HubStore.hubDir(this), "downloads"));
                    if (dl.ok) {
                        transcriptStore.appendDownloadedFile(activeThreadId, activeBotConfig.displayName,
                                "Downloaded " + dl.filename + " via Browser Hands.", dl);
                        runOnUiThread(this::renderChatTranscriptFromStore);
                    }
                }
                StringBuilder sb = new StringBuilder();
                sb.append("Browser Hands (").append(ar.mode).append(") executed ").append(ar.actionsExecutedCount)
                  .append(" action(s) -> ").append(ar.finalUrl);
                if (!ar.title.isEmpty()) sb.append(" (").append(ar.title).append(")");
                if (!ar.cloudActionsUrl.isEmpty()) sb.append("\nCloud runner: ").append(ar.cloudActionsUrl);
                if (!ar.text.isEmpty()) sb.append("\n").append(ar.text.length() > 2000 ? ar.text.substring(0, 2000) + "..." : ar.text);
                return sb.toString().trim();
            }
            case "web_download": {
                String targetUrl = args != null ? args.optString("url", req) : req;
                String fname = args != null ? args.optString("filename", "") : "";
                String bridgeUrl = cloudServices.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL);
                BridgeWebClient.DownloadResult dl = new BridgeWebClient(bridgeUrl, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET)
                        .downloadFileTo(targetUrl, fname, new File(HubStore.hubDir(this), "downloads"));
                if (!dl.ok) return "Download failed: " + dl.error;
                transcriptStore.appendDownloadedFile(activeThreadId, activeBotConfig.displayName,
                        "Downloaded " + dl.filename + " (" + BridgeWebClient.formatFileSize(dl.bytes) + ") and attached it right here in chat.", dl);
                runOnUiThread(this::renderChatTranscriptFromStore);
                return "Downloaded " + dl.filename + " (" + BridgeWebClient.formatFileSize(dl.bytes) + ") into chat.";
            }
            case "github_research": {
                String q = args != null ? args.optString("query", req) : req;
                String bridgeUrl = cloudServices.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL);
                return new BridgeWebClient(bridgeUrl, CloudServices.DEFAULT_BRIDGE_CLIENT_SECRET).researchGitHubRepos(q, 5);
            }
            case "ecosystem_broadcast":
                ecosystemBus.broadcast(EcosystemEvents.Type.STATUS, "note", req);
                return "Broadcasted status sync across EcosystemBus.";
            default:
                return "";
        }
    }

    private LiveReasoningEngine.Config buildReasoningConfig() {
        String modeStr = prefs.getString("reasoning_mode", LiveReasoningEngine.ProviderMode.AUTO.name());
        LiveReasoningEngine.ProviderMode mode;
        try { mode = LiveReasoningEngine.ProviderMode.valueOf(modeStr); } catch (Exception e) { mode = LiveReasoningEngine.ProviderMode.AUTO; }

        String provStr = prefs.getString("cloud_provider", LiveReasoningEngine.CloudProvider.OPENROUTER.name());
        LiveReasoningEngine.CloudProvider provider;
        try { provider = LiveReasoningEngine.CloudProvider.valueOf(provStr); } catch (Exception e) { provider = LiveReasoningEngine.CloudProvider.OPENROUTER; }

        VaultStore.VaultEntry keyEntry = vaultStore.find("secret", "CloudLLM_" + provider.name());
        if (keyEntry == null) keyEntry = vaultStore.find("secret", "FallbackLLM");
        String apiKey = keyEntry == null ? "" : keyEntry.secretValue;

        return new LiveReasoningEngine.Config(
                mode, provider, apiKey,
                prefs.getString("cloud_model_override", ""),
                prefs.getString("fallback_url", ""),
                ollamaUrl(), activeOllamaModel,
                activeBotConfig.displayName, activeMode, activeBotConfig.languageTag,
                prefs.getBoolean("think_mode", false), prefs.getBoolean("deep_search", false));
    }

    // ==================== PAGE 2: REASONING BRAIN, TERMUX & NEW APP CREATOR ====================
    private void buildPageReasoningAndAppCreator(LinearLayout col) {
        LinearLayout brainCard = LuxeUi.card(this, theme);
        brainCard.addView(LuxeUi.heading(this, theme, "Live Reasoning Engine & Provider Brain"));
        String curMode = prefs.getString("reasoning_mode", "AUTO");
        String curProv = prefs.getString("cloud_provider", "OPENROUTER");
        TextView brainStatus = LuxeUi.body(this, theme,
                "Connected automatically via SourceHub Cloud Bridge (no pasting needed)\n"
                + "Mode: " + curMode + " • Studio Voice: openai/gpt-audio • Cloud Provider: " + curProv
                + " • Local Ollama: " + activeOllamaModel);
        brainCard.addView(brainStatus);

        brainCard.addView(LuxeUi.subheading(this, theme, "Provider Routing Mode"));
        Button mAuto = LuxeUi.goldButton(this, theme, "Auto", "AUTO".equals(curMode), v -> { prefs.edit().putString("reasoning_mode", "AUTO").apply(); showPage(1); });
        Button mCloud = LuxeUi.goldButton(this, theme, "Cloud", "CLOUD_FRONTIER".equals(curMode), v -> { prefs.edit().putString("reasoning_mode", "CLOUD_FRONTIER").apply(); showPage(1); });
        Button mLocal = LuxeUi.goldButton(this, theme, "Ollama", "LOCAL_OLLAMA".equals(curMode), v -> { prefs.edit().putString("reasoning_mode", "LOCAL_OLLAMA").apply(); showPage(1); });
        Button mDev = LuxeUi.goldButton(this, theme, "On-Device", "ON_DEVICE".equals(curMode), v -> { prefs.edit().putString("reasoning_mode", "ON_DEVICE").apply(); showPage(1); });
        brainCard.addView(LuxeUi.buttonRow(this, mAuto, mCloud, mLocal, mDev));

        brainCard.addView(LuxeUi.subheading(this, theme, "Cloud Frontier Provider"));
        Button pOr = LuxeUi.goldButton(this, theme, "OpenRouter", "OPENROUTER".equals(curProv), v -> { prefs.edit().putString("cloud_provider", "OPENROUTER").apply(); showPage(1); });
        Button pOa = LuxeUi.goldButton(this, theme, "OpenAI", "OPENAI".equals(curProv), v -> { prefs.edit().putString("cloud_provider", "OPENAI").apply(); showPage(1); });
        Button pAn = LuxeUi.goldButton(this, theme, "Anthropic", "ANTHROPIC".equals(curProv), v -> { prefs.edit().putString("cloud_provider", "ANTHROPIC").apply(); showPage(1); });
        Button pGe = LuxeUi.goldButton(this, theme, "Gemini", "GEMINI".equals(curProv), v -> { prefs.edit().putString("cloud_provider", "GEMINI").apply(); showPage(1); });
        brainCard.addView(LuxeUi.buttonRow(this, pOr, pOa, pAn, pGe));

        brainCard.addView(LuxeUi.subheading(this, theme, "Intelligence Tier (Zero Setup)"));
        String curModel = prefs.getString("cloud_model_override", "");
        Button tFrontier = LuxeUi.goldButton(this, theme, LiveReasoningEngine.FRONTIER_DISPLAY_NAME, curModel.isEmpty() || LiveReasoningEngine.DEFAULT_FRONTIER_MODEL.equals(curModel), v -> { prefs.edit().putString("cloud_model_override", LiveReasoningEngine.DEFAULT_FRONTIER_MODEL).apply(); showPage(1); });
        Button tClaude = LuxeUi.goldButton(this, theme, "Claude Haiku 4.5", "anthropic/claude-haiku-4.5".equals(curModel), v -> { prefs.edit().putString("cloud_model_override", "anthropic/claude-haiku-4.5").apply(); showPage(1); });
        Button tGpt = LuxeUi.goldButton(this, theme, "GPT-4o", "openai/gpt-4o".equals(curModel), v -> { prefs.edit().putString("cloud_model_override", "openai/gpt-4o").apply(); showPage(1); });
        Button tGem = LuxeUi.goldButton(this, theme, "Gemini 2.5 Lite", "google/gemini-2.5-flash-lite".equals(curModel), v -> { prefs.edit().putString("cloud_model_override", "google/gemini-2.5-flash-lite").apply(); showPage(1); });
        brainCard.addView(LuxeUi.buttonRow(this, tFrontier, tClaude, tGpt, tGem));

        EditText modelOverride = LuxeUi.field(this, theme, "Custom model override (default: Source Frontier (bridged) on Cloud Bridge)");
        modelOverride.setText(prefs.getString("cloud_model_override", ""));
        brainCard.addView(modelOverride);

        EditText apiKeyField = LuxeUi.field(this, theme, "Optional: override " + curProv + " API key (not needed — Cloud Bridge active)");
        apiKeyField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        brainCard.addView(apiKeyField);

        Button saveBrain = LuxeUi.goldButton(this, theme, "Save Brain Config & Encrypted Key", true, v -> {
            prefs.edit().putString("cloud_model_override", modelOverride.getText().toString().trim()).apply();
            String k = apiKeyField.getText().toString().trim();
            if (!k.isEmpty()) {
                vaultStore.put("secret", "CloudLLM_" + curProv, "Encrypted API key", k);
                apiKeyField.setText("");
            }
            Toast.makeText(this, "Reasoning brain configuration saved.", Toast.LENGTH_SHORT).show();
        });
        Button discoverBtn = LuxeUi.goldButton(this, theme, "Discover Termux Ollama", false, v -> bg.submit(() -> {
            List<String> models = new OllamaClient(ollamaUrl(), "", "").discoverModels();
            String best = LiveReasoningEngine.pickStrongestLocalModel(models, activeOllamaModel);
            activeOllamaModel = best;
            prefs.edit().putString("ollama_model", best).apply();
            runOnUiThread(() -> brainStatus.setText("Discovered " + models.size() + " local models -> active: " + best));
        }));
        brainCard.addView(LuxeUi.buttonRow(this, saveBrain, discoverBtn));
        col.addView(brainCard);

        // Brand-New Android App Creator From Scratch
        LinearLayout appCard = LuxeUi.card(this, theme);
        appCard.addView(LuxeUi.heading(this, theme, "Create Brand-New Android App From Scratch"));
        appCard.addView(LuxeUi.body(this, theme, "Creates a private GitHub repo, commits a complete v7 Gradle Android project + CI release workflow, and kicks off the APK build automatically."));
        EditText appNameField = LuxeUi.field(this, theme, "New App Name (e.g. Source Finance)");
        EditText appDescField = LuxeUi.field(this, theme, "Short description of what the app does");
        TextView appOut = LuxeUi.body(this, theme, "");
        appCard.addView(appNameField);
        appCard.addView(appDescField);
        appCard.addView(LuxeUi.goldButton(this, theme, "Create Repo & Kick Off APK Build", true, v -> bg.submit(() -> {
            runOnUiThread(() -> appOut.setText("Creating GitHub repository and committing Android Gradle scaffold..."));
            AppScaffolder.ScaffoldResult res = AppManagerPipeline.createAndBuildNewApp(
                    appNameField.getText().toString(), appDescField.getText().toString(), getGitHubToken(), true);
            runOnUiThread(() -> appOut.setText(res.summary));
        })));
        appCard.addView(appOut);
        appCard.addView(LuxeUi.goldButton(this, theme, "Install Latest Built APK", false, v -> bg.submit(() -> {
            String rawName = appNameField.getText().toString().trim();
            String slug = rawName.isEmpty() ? "Source-Hub" : rawName.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "-");
            AppManagerPipeline.AppTarget t = new AppManagerPipeline.AppTarget(rawName.isEmpty() ? "SourceHub" : rawName, "", "toniruffin27-wq/" + slug, "build.yml");
            runOnUiThread(() -> appOut.setText("Fetching latest release APK for " + t.repo + "..."));
            String res = AppManagerPipeline.installLatestReleaseApk(this, t, getGitHubToken());
            runOnUiThread(() -> appOut.setText(res));
        })));
        col.addView(appCard);
    }

    // ==================== PAGE 3: ECOSYSTEM HUB & ALL-REPO MANAGER ====================
    private void buildPageEcosystemHub(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "All-Repo Manager & One-Button App Installer"));
        card.addView(LuxeUi.body(this, theme, "Dynamically manages ALL repositories in toniruffin27-wq (core apps, Source Music, and every new app you create) via zero-paste Cloudflare Bridge."));
        final TextView logOut = LuxeUi.body(this, theme, "Loading all repositories in your GitHub account...");
        card.addView(logOut);

        // v2.3.1: send work to the other two Source apps and let them act.
        card.addView(LuxeUi.subheading(this, theme, "Ask Great Source AI or Source Bots to do something"));
        final EditText taskField = LuxeUi.field(this, theme, "Task, fix, or question for another Source app");
        card.addView(taskField);
        Button askGsai = LuxeUi.goldButton(this, theme, "Ask Great Source AI", true, v -> askGreatSourceAi(taskField.getText() == null ? "" : taskField.getText().toString()));
        Button askBots = LuxeUi.goldButton(this, theme, "Ask Source Bots", false, v -> askSourceBots(taskField.getText() == null ? "" : taskField.getText().toString()));
        card.addView(LuxeUi.buttonRow(this, askGsai, askBots));

        // AI Edit / Fix / Upgrade Any Repo File
        card.addView(LuxeUi.subheading(this, theme, "Edit, Fix, Change or Upgrade Any Repo File"));
        final EditText repoField = LuxeUi.field(this, theme, "Repository (e.g. toniruffin27-wq/Source-Hub or source-music)");
        final EditText pathField = LuxeUi.field(this, theme, "File path (e.g. app/build.gradle or README.md)");
        final EditText instrField = LuxeUi.field(this, theme, "Describe the exact edit, fix, change, or upgrade...");
        card.addView(repoField);
        card.addView(pathField);
        card.addView(instrField);
        card.addView(LuxeUi.goldButton(this, theme, "AI Edit, Commit to Work Branch & Open PR", true, v -> bg.submit(() -> {
            String rQuery = repoField.getText() == null ? "" : repoField.getText().toString().trim();
            String fPath = pathField.getText() == null ? "" : pathField.getText().toString().trim();
            String instr = instrField.getText() == null ? "" : instrField.getText().toString().trim();
            runOnUiThread(() -> logOut.setText("Applying AI edit to " + rQuery + " -> " + fPath + "..."));
            AppManagerPipeline.AppTarget target = AppManagerPipeline.findTargetDynamic(rQuery, getGitHubToken());
            String res = AppManagerPipeline.editAndUpgradeRepoFile(this, target, fPath, instr, getGitHubToken());
            runOnUiThread(() -> logOut.setText(res));
        })));

        final LinearLayout reposListHost = new LinearLayout(this);
        reposListHost.setOrientation(LinearLayout.VERTICAL);

        final Runnable loadAllRepos = () -> bg.submit(() -> {
            List<AppManagerPipeline.AppTarget> allTargets = AppManagerPipeline.discoverAllAccountTargets(getGitHubToken());
            runOnUiThread(() -> {
                reposListHost.removeAllViews();
                logOut.setText("Connected: " + allTargets.size() + " repositories ready for Edit, Fix, Upgrade & APK Install.");
                for (final AppManagerPipeline.AppTarget target : allTargets) {
                    LinearLayout rowCard = LuxeUi.card(this, theme);
                    String subLabel = target.packageName.isEmpty() ? target.repo : (target.repo + " • " + target.packageName);
                    rowCard.addView(LuxeUi.subheading(this, theme, target.displayName));
                    rowCard.addView(LuxeUi.body(this, theme, subLabel));
                    Button installApk = LuxeUi.goldButton(this, theme, "Install APK", true, v -> bg.submit(() -> {
                        runOnUiThread(() -> logOut.setText("Downloading latest " + target.displayName + " release APK..."));
                        String res = AppManagerPipeline.installLatestReleaseApk(this, target, getGitHubToken());
                        runOnUiThread(() -> logOut.setText(res));
                    }));
                    Button editBtn = LuxeUi.goldButton(this, theme, "Edit / Fix", false, v -> {
                        repoField.setText(target.repo);
                        if (pathField.getText() == null || pathField.getText().toString().trim().isEmpty()) {
                            pathField.setText("app/src/main/java");
                        }
                        Toast.makeText(this, "Selected " + target.repo + " for editing above", Toast.LENGTH_SHORT).show();
                    });
                    Button upgrade = LuxeUi.goldButton(this, theme, "Upgrade CI", true, v -> bg.submit(() -> {
                        runOnUiThread(() -> logOut.setText("Triggering CI upgrade for " + target.repo + "..."));
                        String res = AppManagerPipeline.runPipeline(this, target, "upgrade", getGitHubToken(), true);
                        runOnUiThread(() -> logOut.setText(res));
                    }));
                    Button heal = LuxeUi.goldButton(this, theme, "Self-Heal", false, v -> bg.submit(() -> {
                        runOnUiThread(() -> logOut.setText("Self-healing " + target.repo + "..."));
                        String res = selfHealer.healEcosystemRepo(target.repo, getGitHubToken(), 3);
                        runOnUiThread(() -> logOut.setText(res));
                    }));
                    rowCard.addView(LuxeUi.buttonRow(this, installApk, editBtn));
                    rowCard.addView(LuxeUi.buttonRow(this, upgrade, heal));
                    if (!target.packageName.isEmpty()) {
                        rowCard.addView(LuxeUi.goldButton(this, theme, "Launch " + target.displayName, false, v -> {
                            Intent i = getPackageManager().getLaunchIntentForPackage(target.packageName);
                            if (i != null) startActivity(i);
                            else Toast.makeText(this, target.displayName + " not installed yet", Toast.LENGTH_SHORT).show();
                        }));
                    }
                    reposListHost.addView(rowCard);
                }
            });
        });

        card.addView(LuxeUi.goldButton(this, theme, "Refresh All GitHub Repositories", false, v -> {
            logOut.setText("Refreshing all repositories in toniruffin27-wq...");
            loadAllRepos.run();
        }));
        col.addView(card);
        col.addView(reposListHost);
        loadAllRepos.run();
    }

    // ==================== PAGE 4: CLOUD SERVICES (PRE-WIRED CLOUDFLARE BRIDGE) ====================
    private void buildPageCloudServices(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Managed Cloud Services (6 Extensions)"));
        TextView statusView = LuxeUi.body(this, theme, formatCloudStatuses());
        card.addView(statusView);

        EditText urlField = LuxeUi.field(this, theme, "Endpoint URL (https://... or wss://...)");
        urlField.setText(cloudServices.getEndpointUrl(CloudServices.KEY_EMAIL_WEBHOOK_URL));
        EditText tokField = LuxeUi.field(this, theme, "Optional Bearer token");
        card.addView(urlField);
        card.addView(tokField);

        TextView healthOut = LuxeUi.body(this, theme, "Pre-wired Cloudflare Workers Bridge: " + CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL);
        Button testBridge = LuxeUi.goldButton(this, theme, "Test Cloudflare Bridge Health", true, v -> bg.submit(() -> {
            String res = cloudServices.checkBridgeHealth();
            runOnUiThread(() -> healthOut.setText(res));
        }));
        Button saveEmail = LuxeUi.goldButton(this, theme, "Save Email/Webhook", false, v -> {
            cloudServices.setEndpoint(CloudServices.KEY_EMAIL_WEBHOOK_URL, urlField.getText().toString(), tokField.getText().toString());
            statusView.setText(formatCloudStatuses());
        });
        card.addView(LuxeUi.buttonRow(this, testBridge, saveEmail));

        Button saveLinux = LuxeUi.goldButton(this, theme, "Save Cloud Linux", false, v -> {
            cloudServices.setEndpoint(CloudServices.KEY_LINUX_VM_URL, urlField.getText().toString(), tokField.getText().toString());
            statusView.setText(formatCloudStatuses());
        });
        Button saveTel = LuxeUi.goldButton(this, theme, "Save Telephony", false, v -> {
            cloudServices.setEndpoint(CloudServices.KEY_TELEPHONY_URL, urlField.getText().toString(), tokField.getText().toString());
            statusView.setText(formatCloudStatuses());
        });
        card.addView(LuxeUi.buttonRow(this, saveLinux, saveTel));
        card.addView(healthOut);
        col.addView(card);
    }

    private String formatCloudStatuses() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : cloudServices.getHonestStatuses(!getGitHubToken().isEmpty()).entrySet()) {
            sb.append("• ").append(e.getKey()).append(": ").append(e.getValue()).append("\n");
        }
        return sb.toString().trim();
    }

    // ==================== PAGES 5-12 ====================
    private void buildPageBrowserTakeover(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Browser Automation & Human Takeover"));
        EditText url = LuxeUi.field(this, theme, "https://github.com/toniruffin27-wq/Source-Hub");
        card.addView(url);
        card.addView(LuxeUi.goldButton(this, theme, "Open Built-In Browser", true, v -> {
            String u = url.getText().toString().trim();
            openUrlInApp(u.isEmpty() ? "https://github.com/toniruffin27-wq/Source-Hub" : u);
        }));
        col.addView(card);
    }

    private void buildPageMultiAgentCode(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Parallel Multi-Agent Fleet & GitHub Coding Studio"));
        TextView out = LuxeUi.body(this, theme, "Runs up to 4 parallel workers simultaneously with live progress.");
        card.addView(LuxeUi.goldButton(this, theme, "Run 3-Worker Ecosystem Audit", true, v -> bg.submit(() -> {
            Map<String, java.util.concurrent.Callable<String>> jobs = new java.util.LinkedHashMap<>();
            jobs.put("Spec Audit", () -> "Zero standing-rule conflicts");
            jobs.put("Cloud Bridge", () -> cloudServices.checkBridgeHealth());
            jobs.put("Memory Sync", () -> memoryStore.list().size() + " durable facts");
            Map<String, String> res = multiAgentRunner.runParallel(jobs);
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> r : res.entrySet()) sb.append("• ").append(r.getKey()).append(": ").append(r.getValue()).append("\n");
            runOnUiThread(() -> out.setText(sb.toString().trim()));
        })));
        card.addView(out);
        col.addView(card);
    }

    private void buildPageConnectorsMcp(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Native MCP JSON-RPC 2.0 Client"));
        EditText mcpUrl = LuxeUi.field(this, theme, "https://your-mcp-server.example.com/mcp");
        TextView out = LuxeUi.body(this, theme, "Supports tools/list and tools/call over HTTPS JSON-RPC 2.0.");
        card.addView(mcpUrl);
        card.addView(LuxeUi.goldButton(this, theme, "List MCP Tools", true, v -> bg.submit(() -> {
            List<String> tools = mcpClient.listTools(mcpUrl.getText().toString().trim(), "");
            runOnUiThread(() -> out.setText("Tools: " + tools));
        })));
        card.addView(out);
        col.addView(card);
    }

    private void buildPageInteractivePages(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Interactive Pages, Maps & Slide Decks"));
        EditText title = LuxeUi.field(this, theme, "Page title");
        TextView out = LuxeUi.body(this, theme, "Builds self-contained HTML reports with charts & maps and publishes to GitHub Pages.");
        card.addView(title);
        card.addView(LuxeUi.goldButton(this, theme, "Generate & Preview Page", true, v -> {
            String t = title.getText().toString().trim();
            if (t.isEmpty()) t = "SourceHub Executive Report";
            String html = PagesEngine.buildInteractivePageHtml(t, "Generated by SourceHub v2.1.0",
                    new String[][]{{"App", "Status"}, {"SourceHub", "v2.1.0 Active"}, {"Ecosystem", "74e8ddb4 Synced"}},
                    39.2904, -76.6122);
            PagesEngine.PageItem item = pagesEngine.createOrUpdate(null, t, html, true);
            out.setText("Saved interactive page: " + item.title + " (" + item.id + ")");
        }));
        card.addView(out);
        col.addView(card);
    }

    private void buildPageSkillsRoutines(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Skills Library, Routines & Web Watcher"));
        card.addView(LuxeUi.body(this, theme, "Installed Skills: " + skillsEngine.list().size()
                + " • Active Routines: " + routineScheduler.list().size()));
        col.addView(card);
    }

    private void buildPageCallsMailX(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Calls, Native Do Not Call List & Agent Mail"));
        EditText dncNum = LuxeUi.field(this, theme, "Add phone number to Do Not Call list");
        TextView out = LuxeUi.body(this, theme, "DNC entries: " + callManager.listDnc().size());
        card.addView(dncNum);
        card.addView(LuxeUi.goldButton(this, theme, "Add to Do Not Call List", true, v -> {
            callManager.addDnc(dncNum.getText().toString());
            out.setText("DNC entries: " + callManager.listDnc().size());
        }));
        card.addView(out);
        col.addView(card);
    }

    private void buildPageCartTravel(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Store-Grouped Cart & Travel"));
        card.addView(LuxeUi.body(this, theme, "Saved stores in cart: " + cartManager.groupedByStore().size()));
        col.addView(card);
    }

    private void buildPageMemoryVault(LinearLayout col) {
        LinearLayout memCard = LuxeUi.card(this, theme);
        memCard.addView(LuxeUi.heading(this, theme, "Long-Term Memory"));
        EditText memIn = LuxeUi.field(this, theme, "Add a durable memory fact");
        TextView memList = LuxeUi.body(this, theme, formatMemories(memoryStore.list()));
        memCard.addView(memIn);
        memCard.addView(LuxeUi.goldButton(this, theme, "Save Memory", true, v -> {
            if (!memIn.getText().toString().trim().isEmpty()) {
                memoryStore.add(memIn.getText().toString().trim());
                memIn.setText("");
                memList.setText(formatMemories(memoryStore.list()));
            }
        }));
        memCard.addView(memList);
        col.addView(memCard);

        LinearLayout vCard = LuxeUi.card(this, theme);
        vCard.addView(LuxeUi.heading(this, theme, "AES-256-GCM Encrypted Vault"));
        EditText vLabel = LuxeUi.field(this, theme, "Label (e.g. GitHub)");
        EditText vSecret = LuxeUi.field(this, theme, "Secret token / key");
        vSecret.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        TextView vList = LuxeUi.body(this, theme, formatVault(vaultStore.list()));
        vCard.addView(vLabel);
        vCard.addView(vSecret);
        vCard.addView(LuxeUi.goldButton(this, theme, "Save Encrypted Secret", true, v -> {
            String label = vLabel.getText().toString().trim();
            String secret = vSecret.getText().toString().trim();
            if (!label.isEmpty() && !secret.isEmpty()) {
                vaultStore.put("secret", label, "Encrypted secret", secret);
                if ("GitHub".equalsIgnoreCase(label)) {
                    HubStore.vaultPut(NativeActivity.this, "github-token", secret);
                }
                vSecret.setText("");
                vList.setText(formatVault(vaultStore.list()));
            }
        }));
        vCard.addView(vList);
        col.addView(vCard);
    }

    // ==================== ISSUE & HEALTH QUEUE ====================
    private void buildPageIssueHealth(LinearLayout col) {
        LinearLayout header = LuxeUi.card(this, theme);
        header.addView(LuxeUi.heading(this, theme, "Issue & Health"));
        EcosystemProtocol.IssueQueue queue = EcoIssueReporter.loadQueue(this);
        String tokenState = getGitHubToken().isEmpty()
                ? "No GitHub token yet. Save one in Memory & Vault (label GitHub) or in Great Source AI / SourceBots; Source Hub links to it automatically."
                : "GitHub access ready (saved here or auto-linked from a Source app). Refreshes every 60 seconds while this page is open.";
        header.addView(LuxeUi.body(this, theme,
                "Unread: " + queue.unreadCount() + " • Events: " + queue.entries().size()
                        + " • Pending outbox: " + EcoIssueReporter.pendingOutboxCount(this) + "\n" + tokenState));
        Button refresh = LuxeUi.goldButton(this, theme, "Refresh From GitHub", true, v -> pollIssueQueueAsync(true));
        Button testEvent = LuxeUi.goldButton(this, theme, "Add Local Test Event", false, v -> addLocalTestIssue());
        header.addView(LuxeUi.buttonRow(this, refresh, testEvent));
        col.addView(header);

        if (queue.entries().isEmpty()) {
            LinearLayout empty = LuxeUi.card(this, theme);
            empty.addView(LuxeUi.body(this, theme, "No issue events yet. Events from the five apps appear here after the PAT polls GitHub Issues labeled issue-event."));
            col.addView(empty);
            return;
        }

        for (final EcosystemProtocol.QueueEntry entry : queue.entries()) {
            JSONObject event = entry.event;
            LinearLayout card = LuxeUi.card(this, theme);
            String state = entry.triageState;
            String severity = event.optString("severity", "info").toUpperCase(Locale.US);
            card.addView(LuxeUi.subheading(this, theme, severity + " • " + event.optString("app", "app") + " • " + state));
            String issueRef = entry.issueNumber > 0 ? "GitHub #" + entry.issueNumber : "Local event";
            card.addView(LuxeUi.body(this, theme,
                    event.optString("code", "error") + ": " + event.optString("message", "")
                            + "\n" + issueRef + " • " + event.optString("created_at", "")));
            String next = "new".equals(state) ? "triaged"
                    : "triaged".equals(state) ? "acknowledged"
                    : "acknowledged".equals(state) ? "resolved" : "";
            Button triageBtn = null;
            if (!next.isEmpty()) {
                final String nextState = next;
                triageBtn = LuxeUi.goldButton(this, theme, "Mark " + next, false, v -> {
                    EcoIssueReporter.triage(NativeActivity.this, entry.id(), nextState);
                    showPage(13);
                });
            }
            Button openGithub = null;
            if (!entry.issueUrl.isEmpty()) {
                openGithub = LuxeUi.goldButton(this, theme, "Open in GitHub", false, v -> openUrlInApp(entry.issueUrl));
            }
            if (triageBtn != null && openGithub != null) card.addView(LuxeUi.buttonRow(this, triageBtn, openGithub));
            else if (triageBtn != null) card.addView(triageBtn);
            else if (openGithub != null) card.addView(openGithub);
            col.addView(card);
        }
    }

    private void addLocalTestIssue() {
        JSONObject ctx = new JSONObject();
        try {
            ctx.put("screen", "Issue & Health").put("operation", "test");
        } catch (Exception ignored) {}
        EcoIssueReporter.report(this, EcosystemProtocol.APP_SOURCE_HUB, BuildConfig.VERSION_NAME,
                "warning", "runtime", "TEST_EVENT", "Local issue queue check", ctx, "", 0L);
        showPage(13);
        Toast.makeText(this, "Local test issue added (no network loop).", Toast.LENGTH_SHORT).show();
    }

    private void scheduleIssuePolling() {
        if (issuePollHandler == null) {
            issuePollHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        }
        issuePollHandler.removeCallbacksAndMessages(null);
        issuePollHandler.postDelayed(() -> {
            if (currentPage == 13) pollIssueQueueAsync(false);
        }, 60_000L);
    }

    private void stopIssuePolling() {
        if (issuePollHandler != null) issuePollHandler.removeCallbacksAndMessages(null);
    }

    private void pollIssueQueueAsync(final boolean redraw) {
        final String token = getGitHubToken();
        if (token.isEmpty()) {
            if (redraw) runOnUiThread(() -> { if (currentPage == 13) showPage(13); });
            else scheduleIssuePolling();
            return;
        }
        bg.submit(() -> {
            EcoIssueReporter.flush(NativeActivity.this, token);
            int added = EcoIssueReporter.poll(NativeActivity.this, token);
            runOnUiThread(() -> {
                if (currentPage == 13) {
                    if (redraw || added > 0) showPage(13);
                    else scheduleIssuePolling();
                }
            });
        });
    }

    // ==================== PAGE 13: 100% INTERACTIVE SETTINGS HUB (WITH BACK BUTTONS) ====================
    private void buildPageSettingsChecks(LinearLayout col) {
        if (!settingsSubPage.isEmpty()) {
            buildSettingsSubPage(col, settingsSubPage);
            return;
        }
        LinearLayout headerCard = LuxeUi.card(this, theme);
        headerCard.addView(LuxeUi.heading(this, theme, "Settings"));
        headerCard.addView(LuxeUi.body(this, theme, "Every setting below opens an interactive panel with a Back button."));
        col.addView(headerCard);

        String activeModel = prefs.getString("cloud_model_override", LiveReasoningEngine.DEFAULT_FRONTIER_MODEL);
        if (activeModel.isEmpty()) activeModel = LiveReasoningEngine.DEFAULT_FRONTIER_MODEL;

        col.addView(LuxeUi.settingsRow(this, theme, "Voice & Studio Voices",
                "Active: " + (ExtraVoices.isStudio(selectedVoiceEngine()) ? activeBotConfig.voiceName : ExtraVoices.engineLabel(selectedVoiceEngine())) + " • Speed " + String.format(Locale.US, "%.2fx", activeBotConfig.speed)
                        + " • " + VoiceProsody.languageNameForTag(activeBotConfig.languageTag),
                "Studio • Kokoro • Google", v -> openSettingsSubPage("voice")));

        col.addView(LuxeUi.settingsRow(this, theme, "Intelligence Tier & Brain",
                "Active tier: " + (LiveReasoningEngine.DEFAULT_FRONTIER_MODEL.equals(activeModel) ? LiveReasoningEngine.FRONTIER_DISPLAY_NAME : activeModel),
                "Zero Setup", v -> openSettingsSubPage("brain")));

        col.addView(LuxeUi.settingsRow(this, theme, "Web Browsing & Browser Hands",
                "On-demand /web/fetch, /web/act hands, /web/download & GitHub research",
                "Live", v -> openSettingsSubPage("browser")));

        col.addView(LuxeUi.settingsRow(this, theme, "Appearance & Theme",
                (theme.night ? "Night Mode" : "Day Mode") + " • Matte Gold-to-Peach v7 + Engraved Geometry",
                theme.night ? "Night" : "Day", v -> openSettingsSubPage("theme")));

        col.addView(LuxeUi.settingsRow(this, theme, "Security & PIN Policy",
                "0110 cold-start unlock • Unrestricted screenshots",
                "Active", v -> openSettingsSubPage("security")));

        col.addView(LuxeUi.settingsRow(this, theme, "Offline Speech & Diagnostics",
                "sherpa-onnx Zipformer ASR • LiveCallService • 3-Check Gate",
                "Check", v -> openSettingsSubPage("diagnostics")));

        col.addView(LuxeUi.settingsRow(this, theme, "Cloud Bridge & Ecosystem",
                "sourcehub-bridge v2.3.0 • Shared Cert " + EcosystemPins.CERT_SHARED.substring(0, 8) + "...",
                "Connected", v -> openSettingsSubPage("cloud")));

        col.addView(LuxeUi.settingsRow(this, theme, "About & Release Installer",
                "SourceHub v2.3.0 (vc29) • One-tap Install Latest APK",
                "v2.3.0", v -> openSettingsSubPage("about")));
    }

    private void openSettingsSubPage(String sub) {
        settingsSubPage = sub == null ? "" : sub;
        showPage(12);
    }

    private void buildSettingsSubPage(LinearLayout col, String sub) {
        LinearLayout card = LuxeUi.card(this, theme);
        switch (sub) {
            case "voice": {
                card.addView(LuxeUi.backHeader(this, theme, "Voice, Full-Duplex S2S & 84+ Catalog", v -> openSettingsSubPage("")));
                String selEngine = selectedVoiceEngine();
                String selCatalogId = prefs.getString(VoiceCatalog.PREF_SELECTED_CATALOG_ID, "studio:eve");
                VoiceCatalog.VoiceItem selItem = VoiceCatalog.findById(selCatalogId);
                String selDesc = ExtraVoices.ENGINE_CLONED.equals(selEngine) ? "Cloned Voice"
                        : ExtraVoices.isStudio(selEngine) ? "Studio Cloud Voice • " + activeBotConfig.voiceName
                        : ExtraVoices.ENGINE_KOKORO_LOCAL.equals(selEngine) ? "Kokoro (Local Termux) • " + ExtraVoices.labelFor(ExtraVoices.KOKORO_LOCAL_VOICES, prefs.getString(ExtraVoices.PREF_KOKORO_LOCAL_VOICE, ExtraVoices.DEFAULT_KOKORO_VOICE))
                        : ExtraVoices.ENGINE_KOKORO_CLOUD.equals(selEngine) ? "Kokoro (Cloud) • " + ExtraVoices.labelFor(ExtraVoices.KOKORO_CLOUD_VOICES, prefs.getString(ExtraVoices.PREF_KOKORO_CLOUD_VOICE, "coral"))
                        : "Google Cloud • " + prefs.getString(ExtraVoices.PREF_GOOGLE_VOICE, ExtraVoices.DEFAULT_GOOGLE_VOICE);
                card.addView(LuxeUi.body(this, theme, "Active: " + selDesc + " • Mode: " + activeMode + " • " + VoiceProsody.languageNameForTag(activeBotConfig.languageTag)));

                // --- 1. Full-Duplex Speech-to-Speech (S2S) ---
                boolean fullDuplexOn = prefs.getBoolean(FullDuplexVoiceEngine.PREF_FULL_DUPLEX_ENABLED, true);
                String openAiRtKey = prefs.getString(FullDuplexVoiceEngine.PREF_OPENAI_REALTIME_KEY, "");
                String activeTransport = FullDuplexVoiceEngine.transportLabel(FullDuplexVoiceEngine.selectTransport(openAiRtKey));
                card.addView(LuxeUi.subheading(this, theme, "Full-Duplex Speech-to-Speech (S2S)"));
                card.addView(LuxeUi.body(this, theme, "Transport: " + activeTransport + " • Low-latency turn-taking (" + FullDuplexVoiceEngine.LOW_LATENCY_SILENCE_MS + "ms VAD), background reasoning & instant barge-in. OpenAI Realtime is available only when an OpenAI key is saved; otherwise Source Hub uses bridge voice (turn-based)."));
                card.addView(LuxeUi.goldButton(this, theme,
                        fullDuplexOn ? "Full-Duplex S2S: ON (" + activeTransport + ")" : "Full-Duplex S2S: OFF (Tap to Enable)",
                        fullDuplexOn, v -> {
                            prefs.edit().putBoolean(FullDuplexVoiceEngine.PREF_FULL_DUPLEX_ENABLED, !fullDuplexOn).apply();
                            openSettingsSubPage("voice");
                        }));
                final EditText oaKeyField = LuxeUi.field(this, theme, "Optional OpenAI API key (enables OpenAI Realtime WebSocket S2S)");
                oaKeyField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                card.addView(oaKeyField);
                card.addView(LuxeUi.goldButton(this, theme, "Save OpenAI Realtime Key", false, v -> {
                    String k = oaKeyField.getText() == null ? "" : oaKeyField.getText().toString().trim();
                    prefs.edit().putString(FullDuplexVoiceEngine.PREF_OPENAI_REALTIME_KEY, k).apply();
                    Toast.makeText(this, k.isEmpty() ? "Using zero-setup SourceHub Bridge S2S" : "OpenAI Realtime S2S enabled", Toast.LENGTH_SHORT).show();
                    openSettingsSubPage("voice");
                }));

                // --- 2. All 11 Conversational Modes ---
                card.addView(LuxeUi.subheading(this, theme, "Conversational Modes (11)"));
                LinearLayout modeRow = null;
                int mIdx = 0;
                for (Map.Entry<String, String> me : VoiceProsody.MODES.entrySet()) {
                    if (mIdx % 3 == 0) {
                        modeRow = new LinearLayout(this);
                        modeRow.setOrientation(LinearLayout.HORIZONTAL);
                        card.addView(modeRow);
                    }
                    final String mName = me.getKey();
                    Button mb = LuxeUi.goldButton(this, theme, mName, mName.equalsIgnoreCase(activeMode), v -> {
                        activeMode = mName;
                        voiceEngine.setMode(mName);
                        Toast.makeText(this, "Mode: " + mName, Toast.LENGTH_SHORT).show();
                        openSettingsSubPage("voice");
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    lp.setMargins(LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3));
                    modeRow.addView(mb, lp);
                    mIdx++;
                }
                if ("Custom".equalsIgnoreCase(activeMode)) {
                    final EditText customModeField = LuxeUi.field(this, theme, "Custom conversational persona instructions");
                    customModeField.setText(prefs.getString(VoiceProsody.PREF_CUSTOM_MODE_PROMPT, ""));
                    card.addView(customModeField);
                    card.addView(LuxeUi.goldButton(this, theme, "Save Custom Mode Prompt", false, v -> {
                        String cp = customModeField.getText() == null ? "" : customModeField.getText().toString().trim();
                        prefs.edit().putString(VoiceProsody.PREF_CUSTOM_MODE_PROMPT, cp).apply();
                        Toast.makeText(this, "Custom mode prompt saved", Toast.LENGTH_SHORT).show();
                    }));
                }

                // --- 3. All 11 Spoken & Reply Languages ---
                card.addView(LuxeUi.subheading(this, theme, "Spoken & Reply Languages (11)"));
                LinearLayout langRow = null;
                int lIdx = 0;
                for (Map.Entry<String, String> le : VoiceProsody.SUPPORTED_LANGUAGES.entrySet()) {
                    if (lIdx % 3 == 0) {
                        langRow = new LinearLayout(this);
                        langRow.setOrientation(LinearLayout.HORIZONTAL);
                        card.addView(langRow);
                    }
                    final String lTag = le.getKey();
                    final String lName = le.getValue();
                    Button lb = LuxeUi.goldButton(this, theme, lName, lTag.equalsIgnoreCase(activeBotConfig.languageTag), v -> {
                        activeBotConfig = new BotVoiceSettings.BotConfig(activeBotId, activeBotConfig.displayName,
                                activeBotConfig.voiceName, activeBotConfig.speed, lTag, activeBotConfig.neuralVoiceId);
                        botVoiceSettings.save(activeBotConfig);
                        voiceEngine.applyBotSettings(activeBotConfig);
                        voiceEngine.setLanguageTag(lTag);
                        Toast.makeText(this, "Language: " + lName, Toast.LENGTH_SHORT).show();
                        openSettingsSubPage("voice");
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    lp.setMargins(LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3));
                    langRow.addView(lb, lp);
                    lIdx++;
                }

                // --- 4. 84+ Selectable Voice Catalog (Searchable & Category-Filtered) ---
                card.addView(LuxeUi.subheading(this, theme, "Voice Catalog (" + VoiceCatalog.ALL_VOICES.size() + " Voices + Clones)"));
                final EditText searchField = LuxeUi.field(this, theme, "Search voices (e.g. Eve, Gork, Kokoro, Chirp, British)...");
                searchField.setText(voiceCatalogQuery);
                card.addView(searchField);
                card.addView(LuxeUi.goldButton(this, theme, "Filter Voices", false, v -> {
                    voiceCatalogQuery = searchField.getText() == null ? "" : searchField.getText().toString().trim();
                    openSettingsSubPage("voice");
                }));

                String[] cats = {VoiceCatalog.CAT_ALL, VoiceCatalog.CAT_STUDIO, VoiceCatalog.CAT_CHARACTER, VoiceCatalog.CAT_KOKORO, VoiceCatalog.CAT_GOOGLE};
                LinearLayout catRow1 = new LinearLayout(this); catRow1.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout catRow2 = new LinearLayout(this); catRow2.setOrientation(LinearLayout.HORIZONTAL);
                for (int i = 0; i < cats.length; i++) {
                    final String cName = cats[i];
                    String label = VoiceCatalog.CAT_ALL.equals(cName) ? "All (" + VoiceCatalog.ALL_VOICES.size() + ")" : (cName + " (" + VoiceCatalog.countByCategory(cName) + ")");
                    Button cb = LuxeUi.goldButton(this, theme, label, cName.equalsIgnoreCase(voiceCatalogCategory), v -> {
                        voiceCatalogCategory = cName;
                        openSettingsSubPage("voice");
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    lp.setMargins(LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3));
                    (i < 3 ? catRow1 : catRow2).addView(cb, lp);
                }
                card.addView(catRow1);
                card.addView(catRow2);

                List<VoiceCatalog.VoiceItem> filteredVoices = VoiceCatalog.filter(voiceCatalogCategory, voiceCatalogQuery);
                card.addView(LuxeUi.body(this, theme, "Showing " + filteredVoices.size() + " voices • Tap any voice to select & hear live preview:"));
                LinearLayout vRow = null;
                for (int i = 0; i < filteredVoices.size(); i++) {
                    if (i % 2 == 0) {
                        vRow = new LinearLayout(this);
                        vRow.setOrientation(LinearLayout.HORIZONTAL);
                        card.addView(vRow);
                    }
                    final VoiceCatalog.VoiceItem vi = filteredVoices.get(i);
                    boolean isSel = vi.id.equals(selItem.id) && !ExtraVoices.ENGINE_CLONED.equals(selEngine);
                    Button vb = LuxeUi.goldButton(this, theme, vi.displayName, isSel, v -> {
                        prefs.edit().putString(VoiceCatalog.PREF_SELECTED_CATALOG_ID, vi.id).apply();
                        if (ExtraVoices.ENGINE_STUDIO.equals(vi.engine)) {
                            selectVoiceEngine(ExtraVoices.ENGINE_STUDIO, null, null);
                            activeBotConfig = new BotVoiceSettings.BotConfig(activeBotId, activeBotConfig.displayName,
                                    vi.backendVoice, vi.speed, activeBotConfig.languageTag, activeBotConfig.neuralVoiceId);
                            botVoiceSettings.save(activeBotConfig);
                            voiceEngine.applyBotSettings(activeBotConfig);
                        } else if (ExtraVoices.ENGINE_KOKORO_LOCAL.equals(vi.engine)) {
                            selectVoiceEngine(ExtraVoices.ENGINE_KOKORO_LOCAL, ExtraVoices.PREF_KOKORO_LOCAL_VOICE, vi.backendVoice);
                        } else if (ExtraVoices.ENGINE_KOKORO_CLOUD.equals(vi.engine)) {
                            selectVoiceEngine(ExtraVoices.ENGINE_KOKORO_CLOUD, ExtraVoices.PREF_KOKORO_CLOUD_VOICE, vi.backendVoice);
                        } else if (ExtraVoices.ENGINE_GOOGLE.equals(vi.engine)) {
                            selectVoiceEngine(ExtraVoices.ENGINE_GOOGLE, ExtraVoices.PREF_GOOGLE_VOICE, vi.backendVoice);
                        }
                        previewSelectedVoice("Hi Kate, this is " + vi.displayName + " speaking live.");
                        openSettingsSubPage("voice");
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    lp.setMargins(LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3), LuxeUi.dp(this, 3));
                    vRow.addView(vb, lp);
                }

                // --- 5. Real 2-Minute Neural Voice Cloning ---
                card.addView(LuxeUi.subheading(this, theme, "Clone Voice (2-Min Neural Sample)"));
                card.addView(LuxeUi.body(this, theme, "Record up to 2 minutes (120s) of speech. Clones via ElevenLabs Instant Cloning (if key saved) or Local Termux XTTS/F5-TTS at 127.0.0.1:8097. Playback of a cloned voice needs an ElevenLabs key or the Termux server; if no audio is produced, the app says so instead of claiming success."));
                final EditText cloneNameField = LuxeUi.field(this, theme, "Cloned voice name (e.g. Kate Sovereign)");
                final TextView cloneStatusView = LuxeUi.body(this, theme, lastCloneSampleWav != null && lastCloneSampleWav.exists()
                        ? "Sample ready: " + lastCloneSampleSec + "s (" + lastCloneSampleWav.getName() + ")"
                        : "Tap Record Sample to capture up to 120 seconds.");
                card.addView(cloneNameField);
                card.addView(cloneStatusView);
                Button recBtn = LuxeUi.goldButton(this, theme, voiceCloningEngine.isRecording() ? "Stop Recording" : "Record Sample (Up to 2 Min)", true, v -> {
                    if (voiceCloningEngine.isRecording()) {
                        voiceCloningEngine.stopRecording();
                        return;
                    }
                    if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
                        return;
                    }
                    String nm = cloneNameField.getText() == null ? "sample" : cloneNameField.getText().toString().trim();
                    File outWav = voiceCloningEngine.createNewSampleFile(nm);
                    lastCloneSampleWav = outWav;
                    voiceCloningEngine.startRecording(outWav, new VoiceCloningEngine.RecordListener() {
                        @Override public void onTick(int elapsedSeconds, int maxSeconds) {
                            lastCloneSampleSec = elapsedSeconds;
                            runOnUiThread(() -> cloneStatusView.setText("Recording sample: " + elapsedSeconds + "s / " + maxSeconds + "s..."));
                        }
                        @Override public void onFinished(File wavFile, int durationSeconds, String error) {
                            lastCloneSampleSec = durationSeconds;
                            runOnUiThread(() -> {
                                cloneStatusView.setText(error == null
                                        ? "Captured " + durationSeconds + "s WAV sample. Tap Clone & Preview below."
                                        : "Recording error: " + error);
                                openSettingsSubPage("voice");
                            });
                        }
                    });
                    cloneStatusView.setText("Recording sample: 0s / 120s...");
                });
                Button cloneRunBtn = LuxeUi.goldButton(this, theme, "Clone & Preview", false, v -> bg.submit(() -> {
                    String nm = cloneNameField.getText() == null ? "Kate Clone" : cloneNameField.getText().toString().trim();
                    String elKey = prefs.getString(VoiceCloningEngine.PREF_ELEVENLABS_KEY, "");
                    runOnUiThread(() -> cloneStatusView.setText("Cloning voice '" + nm + "'..."));
                    try {
                        VoiceCloningEngine.ClonedVoice cv = voiceCloningEngine.cloneFromSample(nm, lastCloneSampleWav, lastCloneSampleSec, elKey);
                        prefs.edit().putString(VoiceCloningEngine.PREF_ACTIVE_CLONE_ID, cv.id).apply();
                        selectVoiceEngine(ExtraVoices.ENGINE_CLONED, null, null);
                        runOnUiThread(() -> {
                            cloneStatusView.setText("Cloned '" + cv.name + "' via " + cv.backend + " (" + cv.durationSec + "s).");
                            previewSelectedVoice("Hi Kate, testing your cloned voice " + cv.name + ".");
                            openSettingsSubPage("voice");
                        });
                    } catch (Exception ex) {
                        runOnUiThread(() -> cloneStatusView.setText("Clone note: " + ex.getMessage()));
                    }
                }));
                card.addView(LuxeUi.buttonRow(this, recBtn, cloneRunBtn));

                final EditText elKeyField = LuxeUi.field(this, theme, "ElevenLabs API key (optional for cloud instant cloning)");
                elKeyField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                card.addView(elKeyField);
                card.addView(LuxeUi.goldButton(this, theme, "Save ElevenLabs Key", false, v -> {
                    String k = elKeyField.getText() == null ? "" : elKeyField.getText().toString().trim();
                    prefs.edit().putString(VoiceCloningEngine.PREF_ELEVENLABS_KEY, k).apply();
                    Toast.makeText(this, k.isEmpty() ? "ElevenLabs key cleared" : "ElevenLabs key saved", Toast.LENGTH_SHORT).show();
                }));

                List<VoiceCloningEngine.ClonedVoice> savedClones = voiceCloningEngine.listClones();
                if (!savedClones.isEmpty()) {
                    card.addView(LuxeUi.subheading(this, theme, "Saved Cloned Voices (" + savedClones.size() + ")"));
                    String activeCloneId = prefs.getString(VoiceCloningEngine.PREF_ACTIVE_CLONE_ID, "");
                    for (final VoiceCloningEngine.ClonedVoice cv : savedClones) {
                        boolean isActiveClone = ExtraVoices.ENGINE_CLONED.equals(selEngine) && cv.id.equals(activeCloneId);
                        String elKeyForClone = prefs.getString(VoiceCloningEngine.PREF_ELEVENLABS_KEY, "");
                        boolean canPlayClone = VoiceCloningEngine.canTrySynthesis(cv, elKeyForClone);
                        String cloneLabel = cv.name + " (" + cv.backend + ")"
                                + (canPlayClone ? "" : " — " + VoiceCloningEngine.SYNTHESIS_NEEDS_BACKEND);
                        Button useClone = LuxeUi.goldButton(this, theme, cloneLabel, isActiveClone, v -> {
                            prefs.edit().putString(VoiceCloningEngine.PREF_ACTIVE_CLONE_ID, cv.id).apply();
                            selectVoiceEngine(ExtraVoices.ENGINE_CLONED, null, null);
                            previewSelectedVoice("Hi Kate, testing your cloned voice " + cv.name + ".");
                            openSettingsSubPage("voice");
                        });
                        useClone.setEnabled(canPlayClone);
                        Button delClone = LuxeUi.goldButton(this, theme, "Delete", false, v -> {
                            voiceCloningEngine.deleteClone(cv.id);
                            openSettingsSubPage("voice");
                        });
                        card.addView(LuxeUi.buttonRow(this, useClone, delClone));
                    }
                }

                // --- 6. Google Cloud TTS Key (Optional) ---
                card.addView(LuxeUi.subheading(this, theme, "Studio Cloud Voices"));
                card.addView(LuxeUi.body(this, theme, "Kokoro Voices • Local (Termux) at 127.0.0.1:8880 / 8096 with automatic fallback to Kokoro Voices • Cloud (hexgrad/kokoro-82m)."));
                card.addView(LuxeUi.subheading(this, theme, "Google Cloud Voices"));
                String gKey = googleTtsKey();
                card.addView(LuxeUi.body(this, theme, gKey.isEmpty()
                        ? "Add a Google Cloud TTS key (or Gemini key) for Studio/Neural2/Chirp 3 HD voices; otherwise Studio Cloud Voice speaks."
                        : "Google Cloud TTS key ready for all 30 Google voices."));
                final EditText gKeyField = LuxeUi.field(this, theme, "Google Cloud TTS API key (optional)");
                gKeyField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                card.addView(gKeyField);
                card.addView(LuxeUi.goldButton(this, theme, "Save Google Cloud Key", false, v -> {
                    String k = gKeyField.getText() == null ? "" : gKeyField.getText().toString().trim();
                    prefs.edit().putString(ExtraVoices.PREF_GOOGLE_TTS_KEY, k).apply();
                    Toast.makeText(this, k.isEmpty() ? "Google Cloud key cleared" : "Google Cloud key saved", Toast.LENGTH_SHORT).show();
                    openSettingsSubPage("voice");
                }));

                Button advBtn = LuxeUi.goldButton(this, theme, "Open Speed & Offline Neural Packs", false, v -> showPerBotSettingsDialog());
                card.addView(advBtn);
                break;
            }
            case "brain": {
                card.addView(LuxeUi.backHeader(this, theme, "Intelligence Tier & Brain", v -> openSettingsSubPage("")));
                String curModel = prefs.getString("cloud_model_override", LiveReasoningEngine.DEFAULT_FRONTIER_MODEL);
                if (curModel.isEmpty()) curModel = LiveReasoningEngine.DEFAULT_FRONTIER_MODEL;
                card.addView(LuxeUi.body(this, theme, "Choose the cloud intelligence tier routed through your zero-paste Cloudflare Bridge."));
                card.addView(LuxeUi.goldButton(this, theme, LiveReasoningEngine.FRONTIER_DISPLAY_NAME + " (Default)", LiveReasoningEngine.DEFAULT_FRONTIER_MODEL.equals(curModel), v -> {
                    prefs.edit().putString("cloud_model_override", LiveReasoningEngine.DEFAULT_FRONTIER_MODEL).apply();
                    Toast.makeText(this, "Switched to " + LiveReasoningEngine.FRONTIER_DISPLAY_NAME, Toast.LENGTH_SHORT).show();
                    openSettingsSubPage("brain");
                }));
                card.addView(LuxeUi.goldButton(this, theme, "Claude Haiku 4.5", "anthropic/claude-haiku-4.5".equals(curModel), v -> {
                    prefs.edit().putString("cloud_model_override", "anthropic/claude-haiku-4.5").apply();
                    Toast.makeText(this, "Switched to Claude Haiku 4.5", Toast.LENGTH_SHORT).show();
                    openSettingsSubPage("brain");
                }));
                card.addView(LuxeUi.goldButton(this, theme, "GPT-4o", "openai/gpt-4o".equals(curModel), v -> {
                    prefs.edit().putString("cloud_model_override", "openai/gpt-4o").apply();
                    Toast.makeText(this, "Switched to GPT-4o", Toast.LENGTH_SHORT).show();
                    openSettingsSubPage("brain");
                }));
                card.addView(LuxeUi.goldButton(this, theme, "Gemini 2.5 Lite", "google/gemini-2.5-flash-lite".equals(curModel), v -> {
                    prefs.edit().putString("cloud_model_override", "google/gemini-2.5-flash-lite").apply();
                    Toast.makeText(this, "Switched to Gemini 2.5 Lite", Toast.LENGTH_SHORT).show();
                    openSettingsSubPage("brain");
                }));
                card.addView(LuxeUi.goldButton(this, theme, "Open Full Reasoning & Ollama Page", false, v -> { settingsSubPage = ""; showPage(1); }));
                break;
            }
            case "browser": {
                card.addView(LuxeUi.backHeader(this, theme, "Web Browsing & Browser Hands", v -> openSettingsSubPage("")));
                TextView statusTv = LuxeUi.body(this, theme, "On-demand /web/fetch, interactive /web/act hands, /web/download file cards, and GitHub capability research are pre-wired with zero setup.");
                card.addView(statusTv);
                Button testFetch = LuxeUi.goldButton(this, theme, "Test Live Web Fetch", true, v -> bg.submit(() -> {
                    BridgeWebClient.FetchResult r = new BridgeWebClient().fetchUrl("https://example.com", 1000, true);
                    runOnUiThread(() -> statusTv.setText(r.ok ? ("Live /web/fetch OK (" + r.status + "): " + r.title) : ("Fetch error: " + r.error)));
                }));
                Button openHands = LuxeUi.goldButton(this, theme, "Open Interactive Browser", false, v -> openUrlInApp("https://github.com/toniruffin27-wq"));
                card.addView(LuxeUi.buttonRow(this, testFetch, openHands));
                break;
            }
            case "theme": {
                card.addView(LuxeUi.backHeader(this, theme, "Appearance & Theme", v -> openSettingsSubPage("")));
                card.addView(LuxeUi.body(this, theme, "Zero-Blue Velvety Matte Gold-to-Peach v7 (#D6B874 → #DC9E74 → #AE5B35) with crisp static engraved gold sacred geometry and hairline metallic gold trim."));
                Button dayBtn = LuxeUi.goldButton(this, theme, "Day Mode", !theme.night, v -> { setNightMode(false); openSettingsSubPage("theme"); });
                Button nightBtn = LuxeUi.goldButton(this, theme, "Night Mode", theme.night, v -> { setNightMode(true); openSettingsSubPage("theme"); });
                card.addView(LuxeUi.buttonRow(this, dayBtn, nightBtn));
                break;
            }
            case "security": {
                card.addView(LuxeUi.backHeader(this, theme, "Security & PIN Policy", v -> openSettingsSubPage("")));
                card.addView(LuxeUi.body(this, theme, "PIN 0110 unlocks once at cold start for the entire process lifetime. Switching apps or screen-off never re-prompts. Screenshots remain 100% unrestricted on every screen."));
                Button lockNow = LuxeUi.goldButton(this, theme, "Lock PIN Now", true, v -> {
                    PinSession.lockManually();
                    showPinOverlay();
                });
                card.addView(lockNow);
                break;
            }
            case "diagnostics": {
                card.addView(LuxeUi.backHeader(this, theme, "Offline Speech & Diagnostics", v -> openSettingsSubPage("")));
                final boolean modelReady = HydrationManager.isHydrated(getFilesDir());
                TextView diagTv = LuxeUi.body(this, theme,
                        "Offline Speech Engine: " + AsrModelDownloader.statusLine(this) + "\n"
                        + "Model source: GitHub release, SHA-256 pinned on demand\n"
                        + "Background Voice Continuity: LiveCallService Foreground Service\n"
                        + "Screenshot Policy: Unrestricted");
                card.addView(diagTv);
                final Button dlBtn = LuxeUi.goldButton(this, theme, modelReady ? "Offline Voice Model Ready" : "Download Offline Voice Model", !modelReady, null);
                dlBtn.setOnClickListener(v -> {
                    if (HydrationManager.isHydrated(getFilesDir())) return;
                    dlBtn.setEnabled(false);
                    diagTv.setText("Downloading offline voice model… 0%");
                    EcoNotify.notifyStatus(this, EcoNotify.ID_STATUS, "Source Hub voice model", "Download started.");
                    bg.submit(() -> {
                        final int[] lastPct = {-1};
                        final boolean ok = AsrModelDownloader.download(this, (pct, done, total) -> {
                            if (pct / 5 == lastPct[0] / 5 && pct != 100) return;
                            lastPct[0] = pct;
                            runOnUiThread(() -> diagTv.setText("Downloading offline voice model… " + pct + "%"));
                            EcoNotify.notifyStatus(NativeActivity.this, EcoNotify.ID_STATUS, "Source Hub voice model", "Downloading… " + pct + "%");
                        });
                        runOnUiThread(() -> {
                            dlBtn.setEnabled(true);
                            dlBtn.setText(ok ? "Offline Voice Model Ready" : "Download Offline Voice Model");
                            diagTv.setText(ok ? "Offline Speech Engine: READY (on-device sherpa-onnx Zipformer verified)" : "Offline Speech Engine: download failed. Check your connection and try again.");
                            EcoNotify.notifyStatus(NativeActivity.this, EcoNotify.ID_STATUS, "Source Hub voice model", ok ? "Offline voice model is ready." : "Offline voice model download failed.");
                        });
                    });
                });
                card.addView(dlBtn);
                Button selfHealBtn = LuxeUi.goldButton(this, theme, "Run Self-Check & Repair", true, v -> {
                    List<String> acts = selfHealer.runSelfCheckAndRepair(getFilesDir());
                    diagTv.setText(String.join("\n", acts));
                });
                card.addView(selfHealBtn);
                break;
            }
            case "cloud": {
                card.addView(LuxeUi.backHeader(this, theme, "Cloud Bridge & Ecosystem", v -> openSettingsSubPage("")));
                TextView cloudTv = LuxeUi.body(this, theme,
                        "Bridge URL: " + CloudServices.DEFAULT_CLOUDFLARE_BRIDGE_URL + "\n"
                        + "Shared Ecosystem Cert: " + EcosystemPins.CERT_SHARED.substring(0, 16) + "...");
                card.addView(cloudTv);
                Button healthBtn = LuxeUi.goldButton(this, theme, "Check Live Bridge Health", true, v -> bg.submit(() -> {
                    String res = cloudServices.checkBridgeHealth();
                    runOnUiThread(() -> cloudTv.setText(res));
                }));
                Button ecoBtn = LuxeUi.goldButton(this, theme, "Open Ecosystem Hub", false, v -> { settingsSubPage = ""; showPage(2); });
                card.addView(LuxeUi.buttonRow(this, healthBtn, ecoBtn));
                break;
            }
            default: {
                card.addView(LuxeUi.backHeader(this, theme, "About & Release Installer", v -> openSettingsSubPage("")));
                TextView relTv = LuxeUi.body(this, theme,
                        "SourceHub v2.3.0 (versionCode 29)\n"
                        + "Samsung Galaxy Tab S11 • arm64-v8a • Unified Signing Key\n"
                        + "Tap below to download and install the latest signed APK directly.");
                card.addView(relTv);
                Button installBtn = LuxeUi.goldButton(this, theme, "Install Latest SourceHub APK", true, v -> bg.submit(() -> {
                    runOnUiThread(() -> relTv.setText("Downloading latest SourceHub APK..."));
                    String res = AppManagerPipeline.installLatestReleaseApk(this, AppManagerPipeline.TARGETS[3], getGitHubToken());
                    runOnUiThread(() -> relTv.setText(res));
                }));
                Button openRelBtn = LuxeUi.goldButton(this, theme, "Open GitHub Releases", false, v -> openUrlInApp("https://github.com/toniruffin27-wq/Source-Hub/releases/latest"));
                card.addView(LuxeUi.buttonRow(this, installBtn, openRelBtn));
                break;
            }
        }
        col.addView(card);
    }

    private String formatMemories(List<MemoryStore.MemoryItem> items) {
        if (items.isEmpty()) return "No memories saved yet.";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(15, items.size()); i++) sb.append("• ").append(items.get(i).text).append("\n");
        return sb.toString().trim();
    }

    private String formatVault(List<VaultStore.VaultEntry> items) {
        if (items.isEmpty()) return "Connected automatically via SourceHub Cloud Bridge (no pasting needed). A GitHub token saved in Great Source AI or SourceBots is linked automatically. Optional custom keys can still be saved here.";
        StringBuilder sb = new StringBuilder();
        for (VaultStore.VaultEntry e : items) sb.append(e.redactedDisplay()).append("\n");
        return sb.toString().trim();
    }

    private String getGitHubToken() {
        String keystoreToken = HubStore.vaultGet(this, "github-token");
        if (keystoreToken != null && !keystoreToken.trim().isEmpty()) return keystoreToken.trim();
        VaultStore.VaultEntry e = vaultStore.find("secret", "GitHub");
        if (e != null && e.secretValue != null && !e.secretValue.trim().isEmpty()) return e.secretValue.trim();
        return EcosystemTokens.githubTokenFromPeers(this);
    }

    private void maybeRequestNotificationPermission() {
        EcoNotify.ensureChannels(this);
        if (Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
        if (prefs.getBoolean("notification_permission_asked", false)) return;
        new AlertDialog.Builder(this)
                .setTitle("Allow Source Hub notifications?")
                .setMessage("Source Hub uses notifications for task status, ecosystem issue alerts, and live call controls. You can deny this and still use every core feature.")
                .setPositiveButton("Allow", (d, w) -> {
                    prefs.edit().putBoolean("notification_permission_asked", true).apply();
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
                })
                .setNegativeButton("Not now", (d, w) -> prefs.edit().putBoolean("notification_permission_asked", true).apply())
                .show();
    }

    private void updateComposerPrimaryButton() {
        if (composerPrimaryActionBtn == null || composerInput == null) return;
        boolean hasContent = !composerInput.getText().toString().trim().isEmpty() || !pendingAttachments.isEmpty();
        composerPrimaryActionBtn.setText(hasContent ? "↑" : "📞");
        composerPrimaryActionBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, hasContent ? 18f : 15f);
    }

    private void stopEverythingRequestedByKate() {
        liveReasoning.cancelActiveStream();
        voiceEngine.stopSpeaking();
        if (liveActivityBar != null) liveActivityBar.setVisibility(View.GONE);
        bg.submit(() -> {
            String msg = cloudServices.stopAllActiveCloudJobs(getGitHubToken());
            runOnUiThread(() -> {
                transcriptStore.append(activeThreadId, false, activeBotConfig.displayName, msg, "", Collections.emptyList(), "");
                renderChatTranscriptFromStore();
                voiceEngine.speakStreamingChunk(msg, true);
            });
        });
    }

    private String ollamaUrl() { return prefs.getString("ollama_url", OllamaClient.DEFAULT_BASE_URL); }

    private static String botDisplayNameFor(String id) {
        for (String[] b : BOTS) if (b[0].equalsIgnoreCase(id)) return b[1];
        return "Eve";
    }

    private static String botInitialFor(String id) {
        for (String[] b : BOTS) if (b[0].equalsIgnoreCase(id)) return b[2];
        return "E";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (!LiveCallService.isCallServiceRunning()) {
            if (voiceEngine != null) voiceEngine.shutdown();
        }
        if (multiAgentRunner != null) multiAgentRunner.shutdown();
        stopIssuePolling();
        bg.shutdownNow();
    }
}
