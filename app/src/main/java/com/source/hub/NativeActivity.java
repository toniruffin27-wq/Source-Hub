package com.source.hub;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * SourceHub v2.0.0 — 13-Page Native Autonomous Command Suite for Samsung Galaxy Tab S11 + Termux/Llama.
 * - Full-bleed unified classic Source matte wallpaper with counter-rotating matte gold sacred geometry on EVERY page.
 * - Day / Night Theme Switch in rail header, Settings, and by voice (persisted across all 13 pages).
 * - Process-lifetime 0110 PIN at cold start only (never re-prompts on background/Home/sleep/DeX).
 * - Zero SCREENSHOT_BLOCK_FLAG, zero UNVERIFIED_MARKER labels, zero Google SpeechRecognizer (uses bundled sherpa-onnx streaming Zipformer).
 * - Kate's spoken voice command is the sole authorization for direct execution (zero confirmation UI).
 */
public class NativeActivity extends Activity {

    private static final String[] PAGE_TITLES = {
            "1. Eve Live Voice",
            "2. Agent & Termux",
            "3. Ecosystem Hub",
            "4. Cloud Services",
            "5. Browser & Takeover",
            "6. Multi-Agent & Code",
            "7. Connectors & MCP",
            "8. Interactive Pages",
            "9. Skills & Routines",
            "10. Calls, Mail & X",
            "11. Cart & Travel",
            "12. Memory & Vault",
            "13. Settings & 3-Checks"
    };

    private SharedPreferences prefs;
    private Theme theme;
    private Backdrop backdrop;
    private FrameLayout rootFrame;
    private LinearLayout mainSplit;
    private LinearLayout railContainer;
    private FrameLayout pageHost;
    private LinearLayout pinOverlay;
    private int currentPage = 0;

    // Core engines
    private final ExecutorService bg = Executors.newCachedThreadPool();
    private VoiceEngine voiceEngine;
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

    // Live Voice UI refs
    private TextView voiceStatusView;
    private TextView liveTranscriptView;
    private TextView voiceConversationView;
    private final List<String> sessionTurns = new ArrayList<>();
    private final List<JSONObject> chatHistory = new ArrayList<>();
    private String activeVoice = "Eve";
    private String activeMode = "Assistant";
    private String activeModel = "llama3.2";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("hub_prefs", MODE_PRIVATE);
        theme = Theme.of(prefs.getBoolean("night", false));
        activeVoice = prefs.getString("voice", "Eve");
        activeMode = prefs.getString("mode", "Assistant");
        activeModel = prefs.getString("ollama_model", "llama3.2");

        File dir = HubStore.hubDir(this);
        agentEngine = new AgentEngine();
        selfHealer = new SelfHealingEngine();
        ecosystemBus = new EcosystemBus(this);
        threadStore = new CrossBotThreadStore(dir);
        cloudServices = new CloudServices(dir);
        pagesEngine = new PagesEngine(dir);
        skillsEngine = new SkillsEngine(dir);
        routineScheduler = new RoutineScheduler(dir);
        webWatcher = new WebWatcher(dir);
        triggerEngine = new TriggerEngine(dir);
        callManager = new CallManager(dir);
        cartManager = new CartManager(dir);
        travelManager = new TravelManager();
        memoryStore = new MemoryStore(dir);
        vaultStore = new VaultStore(dir, null);
        autoReview = new AutoReviewEngine(dir);
        mcpClient = new McpClient();
        connectorClient = new ConnectorClient();
        multiAgentRunner = new MultiAgentRunner();

        voiceEngine = new VoiceEngine(this, new VoiceEngine.Listener() {
            @Override public void onState(String state) {
                runOnUiThread(() -> { if (voiceStatusView != null) voiceStatusView.setText("●  " + state); });
            }
            @Override public void onPartialTranscript(String partial) {
                runOnUiThread(() -> { if (liveTranscriptView != null) liveTranscriptView.setText("Live: " + partial); });
            }
            @Override public void onFinalTranscript(String finalText) {
                runOnUiThread(() -> {
                    if (liveTranscriptView != null) liveTranscriptView.setText("Heard: " + finalText);
                    handlePrompt(finalText, true);
                });
            }
            @Override public void onBargeIn() {
                runOnUiThread(() -> { if (voiceStatusView != null) voiceStatusView.setText("●  Barge-in — Eve listening immediately"); });
            }
            @Override public void onError(String message) {
                runOnUiThread(() -> { if (voiceStatusView != null) voiceStatusView.setText("●  " + message); });
            }
        });
        voiceEngine.setVoice(activeVoice);
        voiceEngine.setMode(activeMode);

        bg.submit(() -> HydrationManager.hydrateBlocking(getApplicationContext()));

        buildRootShell();
        handleIncomingHandoff(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingHandoff(intent);
    }

    private void handleIncomingHandoff(Intent intent) {
        if (intent == null) return;
        String handoff = intent.getStringExtra(EcosystemEvents.EXTRA_HANDOFF);
        if (handoff != null && !handoff.isEmpty()) {
            threadStore.appendMessage("ecosystem-handoff", "HANDOFF", handoff);
            Toast.makeText(this, "Received Ecosystem Handoff", Toast.LENGTH_SHORT).show();
        }
    }

    private void setNightMode(boolean night) {
        prefs.edit().putBoolean("night", night).apply();
        theme = Theme.of(night);
        buildRootShell();
    }

    private void buildRootShell() {
        rootFrame = new FrameLayout(this);
        backdrop = new Backdrop(this, theme);
        rootFrame.addView(backdrop, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mainSplit = new LinearLayout(this);
        mainSplit.setOrientation(LinearLayout.HORIZONTAL);
        int pad = LuxeUi.dp(this, 10);
        mainSplit.setPadding(pad, pad, pad, pad);

        ScrollView railScroll = new ScrollView(this);
        GoldTrim railBg = new GoldTrim();
        railBg.setColor(theme.railBg);
        railBg.setCornerRadius(LuxeUi.dp(this, 22));
        railBg.setStroke(LuxeUi.dp(this, 1.4f), theme.railStroke);
        railScroll.setBackground(railBg);
        railContainer = new LinearLayout(this);
        railContainer.setOrientation(LinearLayout.VERTICAL);
        int rp = LuxeUi.dp(this, 10);
        railContainer.setPadding(rp, rp, rp, rp);
        railScroll.addView(railContainer);

        LinearLayout.LayoutParams railLp = new LinearLayout.LayoutParams(
                LuxeUi.dp(this, 224), ViewGroup.LayoutParams.MATCH_PARENT);
        railLp.rightMargin = LuxeUi.dp(this, 10);
        mainSplit.addView(railScroll, railLp);

        pageHost = new FrameLayout(this);
        mainSplit.addView(pageHost, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        rootFrame.addView(mainSplit, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (!PinSession.isUnlocked()) {
            showPinOverlay();
        }

        setContentView(rootFrame);
        rebuildRail();
        showPage(currentPage);
    }

    private void showPinOverlay() {
        pinOverlay = new LinearLayout(this);
        pinOverlay.setOrientation(LinearLayout.VERTICAL);
        pinOverlay.setGravity(Gravity.CENTER);
        pinOverlay.setPadding(LuxeUi.dp(this, 36), LuxeUi.dp(this, 36), LuxeUi.dp(this, 36), LuxeUi.dp(this, 36));
        pinOverlay.setClickable(true);

        LinearLayout card = LuxeUi.card(this, theme);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LuxeUi.dp(this, 380), ViewGroup.LayoutParams.WRAP_CONTENT);
        card.setLayoutParams(clp);
        card.addView(LuxeUi.heading(this, theme, "Source Hub"));
        card.addView(LuxeUi.body(this, theme, "Enter cold-start PIN (0110) once for this session."));
        EditText pinField = LuxeUi.field(this, theme, "PIN");
        pinField.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        card.addView(pinField);
        TextView err = LuxeUi.body(this, theme, "");
        err.setTextColor(theme.statusRed);
        card.addView(err);
        Button unlock = LuxeUi.goldButton(this, theme, "Unlock Source Hub", true, v -> {
            if (PinSession.verifyAndUnlock(pinField.getText().toString().trim())) {
                rootFrame.removeView(pinOverlay);
                pinOverlay = null;
            } else {
                err.setText("Incorrect PIN — try 0110.");
            }
        });
        card.addView(unlock);
        pinOverlay.addView(card);
        rootFrame.addView(pinOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void rebuildRail() {
        railContainer.removeAllViews();
        TextView brand = LuxeUi.heading(this, theme, "Source Hub");
        brand.setPadding(LuxeUi.dp(this, 8), LuxeUi.dp(this, 4), LuxeUi.dp(this, 8), LuxeUi.dp(this, 2));
        railContainer.addView(brand);
        TextView sub = LuxeUi.body(this, theme, "v2.0.0 • Ecosystem Command");
        sub.setPadding(LuxeUi.dp(this, 8), 0, LuxeUi.dp(this, 8), LuxeUi.dp(this, 8));
        railContainer.addView(sub);

        // Quick Day / Night switch right in the rail header (synced across all 13 pages)
        Button dayNightBtn = LuxeUi.goldButton(this, theme,
                theme.night ? "☀ Switch to Day Mode" : "☾ Switch to Night Mode", false,
                v -> setNightMode(!theme.night));
        LinearLayout.LayoutParams dnlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dnlp.bottomMargin = LuxeUi.dp(this, 10);
        railContainer.addView(dayNightBtn, dnlp);

        for (int i = 0; i < PAGE_TITLES.length; i++) {
            final int idx = i;
            boolean active = (i == currentPage);
            Button b = new Button(this);
            b.setText(PAGE_TITLES[i]);
            b.setAllCaps(false);
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setTextColor(active ? theme.pillActiveText : theme.textPrimary);
            b.setBackground(LuxeUi.pillBg(this, theme, active));
            b.setPadding(LuxeUi.dp(this, 14), LuxeUi.dp(this, 9), LuxeUi.dp(this, 12), LuxeUi.dp(this, 9));
            b.setOnClickListener(v -> showPage(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = LuxeUi.dp(this, 6);
            railContainer.addView(b, lp);
        }
    }

    private void showPage(int idx) {
        currentPage = idx;
        rebuildRail();
        pageHost.removeAllViews();
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = LuxeUi.dp(this, 8);
        col.setPadding(p, p, p, p);
        sv.addView(col);

        switch (idx) {
            case 0: buildPageEveVoice(col); break;
            case 1: buildPageAgentTermux(col); break;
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
            default: buildPageSettingsChecks(col); break;
        }
        pageHost.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // ==================== PAGE 1: EVE LIVE VOICE ====================
    private void buildPageEveVoice(LinearLayout col) {
        LinearLayout hero = LuxeUi.card(this, theme);
        hero.addView(LuxeUi.heading(this, theme, "Eve — Live Voice & Autonomous Call Studio"));
        voiceStatusView = LuxeUi.statusPill(this, theme,
                voiceEngine.isRunning() ? "Live Voice Active (Zero-Tap • Offline Zipformer)" : "Ready • Offline sherpa-onnx Zipformer + Local Llama",
                voiceEngine.isRunning() ? theme.statusGreen : theme.accentGold);
        hero.addView(voiceStatusView);

        liveTranscriptView = LuxeUi.body(this, theme, "Live word-by-word transcript appears here as you speak...");
        liveTranscriptView.setPadding(0, LuxeUi.dp(this, 10), 0, LuxeUi.dp(this, 10));
        hero.addView(liveTranscriptView);

        Button startCall = LuxeUi.goldButton(this, theme, "Start Live Call with Eve", true, v -> {
            if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 101);
                return;
            }
            voiceEngine.startLiveCall();
        });
        Button stopCall = LuxeUi.goldButton(this, theme, "Mute / Stop", false, v -> voiceEngine.stopLiveCall());
        Button summaryBtn = LuxeUi.goldButton(this, theme, "30-Min Summary", false, v -> bg.submit(() -> {
            String sum = new OllamaClient(ollamaUrl(), fallbackUrl(), fallbackKey()).summarizeSession(activeModel, sessionTurns);
            runOnUiThread(() -> appendConversation("Summary", sum));
        }));
        hero.addView(LuxeUi.buttonRow(this, startCall, stopCall, summaryBtn));

        hero.addView(LuxeUi.subheading(this, theme, "Character Voice (" + activeVoice + ") & Mode (" + activeMode + ")"));
        LinearLayout vRow = new LinearLayout(this);
        vRow.setOrientation(LinearLayout.HORIZONTAL);
        for (VoiceProsody.VoiceProfile vp : VoiceProsody.CORE_VOICES) {
            Button vb = LuxeUi.goldButton(this, theme, vp.name, vp.name.equalsIgnoreCase(activeVoice), v -> {
                activeVoice = vp.name;
                prefs.edit().putString("voice", activeVoice).apply();
                voiceEngine.setVoice(activeVoice);
                showPage(0);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = LuxeUi.dp(this, 4);
            vRow.addView(vb, lp);
        }
        hero.addView(vRow);

        EditText promptField = LuxeUi.field(this, theme, "Speak or type any command to Eve (zero confirmation UI on voice)...");
        hero.addView(promptField);
        Button sendBtn = LuxeUi.goldButton(this, theme, "Send to Eve (Direct Execute)", true, v -> {
            String q = promptField.getText().toString().trim();
            if (!q.isEmpty()) {
                promptField.setText("");
                handlePrompt(q, false);
            }
        });
        Button modeCycleBtn = LuxeUi.goldButton(this, theme, "Cycle Mode (" + activeMode + ")", false, v -> {
            List<String> keys = new ArrayList<>(VoiceProsody.MODES.keySet());
            int next = (keys.indexOf(activeMode) + 1) % keys.size();
            activeMode = keys.get(next);
            prefs.edit().putString("mode", activeMode).apply();
            voiceEngine.setMode(activeMode);
            showPage(0);
        });
        hero.addView(LuxeUi.buttonRow(this, sendBtn, modeCycleBtn));
        col.addView(hero);

        LinearLayout convCard = LuxeUi.card(this, theme);
        convCard.addView(LuxeUi.subheading(this, theme, "Live Conversation & Execution Trace"));
        voiceConversationView = LuxeUi.body(this, theme, sessionTurns.isEmpty()
                ? "Eve is ready. Speak naturally — barge-in, natural pauses, streaming TTS, and direct voice execution are active."
                : String.join("\n\n", sessionTurns));
        convCard.addView(voiceConversationView);
        col.addView(convCard);

        LinearLayout dlgCard = LuxeUi.card(this, theme);
        dlgCard.addView(LuxeUi.subheading(this, theme, "Autonomous Outbound Dialogue & Slot Negotiation"));
        EditText heardField = LuxeUi.field(this, theme, "Simulate counterparty line (e.g. '7:00 PM is full, any peanut allergy?')");
        TextView dlgOut = LuxeUi.body(this, theme, "Ready to negotiate slots, capture allergies/requests, or ring Kate for escalation.");
        DialogueTreeEngine tree = new DialogueTreeEngine("7:00 PM", Arrays.asList("7:30 PM", "8:00 PM"));
        dlgCard.addView(heardField);
        dlgCard.addView(LuxeUi.goldButton(this, theme, "Run Dialogue Step", false, v -> {
            DialogueTreeEngine.StepOutcome o = tree.processCounterpartyTurn(heardField.getText().toString());
            dlgOut.setText("State: " + o.state + " | Escalate: " + o.escalateToHuman + "\nReply: " + o.nextReply + "\nCaptured: " + o.capturedData.toString());
            voiceEngine.speakStreamingChunk(o.nextReply, true);
        }));
        dlgCard.addView(dlgOut);
        col.addView(dlgCard);
    }

    private void handlePrompt(String text, boolean fromKateVoice) {
        if (SafetyFilter.isBlocked(text)) {
            String ref = SafetyFilter.refusalMessage();
            appendConversation("Eve (Safety)", ref);
            voiceEngine.speakStreamingChunk(ref, true);
            return;
        }
        String low = text.toLowerCase(Locale.US);
        if (low.contains("night mode") || low.contains("dark mode")) {
            setNightMode(true);
            voiceEngine.speakStreamingChunk("Switched Source Hub to Night mode.", true);
            return;
        }
        if (low.contains("day mode") || low.contains("light mode")) {
            setNightMode(false);
            voiceEngine.speakStreamingChunk("Switched Source Hub to Day mode.", true);
            return;
        }

        appendConversation(fromKateVoice ? "Kate (Voice)" : "Kate", text);
        threadStore.appendMessage(EcosystemPins.SOURCEHUB, fromKateVoice ? "voice" : "user", text);

        bg.submit(() -> {
            AgentEngine.Plan plan = agentEngine.plan(text, fromKateVoice);
            if (plan.judgment.decision != JudgmentEngine.Decision.EXECUTE) {
                String msg = "Judgment Engine [" + plan.judgment.decision + "]: " + plan.judgment.rationale;
                runOnUiThread(() -> appendConversation("Eve (Judgment)", msg));
                voiceEngine.speakStreamingChunk(msg, true);
                return;
            }

            String ghToken = getGitHubToken();
            for (AgentEngine.ToolCall tc : plan.steps) {
                switch (tc.tool) {
                    case "self_heal_repo": {
                        String repo = tc.args.optString("repo", "toniruffin27-wq/Source-Hub");
                        voiceEngine.speakStreamingChunk("Running self-healing repair on " + repo + " now.", true);
                        String out = selfHealer.healEcosystemRepo(repo, ghToken, 3);
                        runOnUiThread(() -> appendConversation("Self-Healing Engine", out));
                        voiceEngine.speakStreamingChunk("Self-healing update ready for " + repo + ".", false);
                        return;
                    }
                    case "ecosystem_app_pipeline": {
                        AppManagerPipeline.AppTarget target = AppManagerPipeline.findByNameOrRepo(tc.args.optString("repo"));
                        voiceEngine.speakStreamingChunk("Building and installing " + target.displayName + " directly.", true);
                        String out = AppManagerPipeline.runPipeline(this, target, "upgrade", ghToken, true);
                        runOnUiThread(() -> appendConversation("Ecosystem Pipeline", out));
                        return;
                    }
                    case "cloud_computer_exec": {
                        String out = cloudServices.runCloudLinuxJob(text, "", ghToken);
                        runOnUiThread(() -> appendConversation("Cloud Computer", out));
                        voiceEngine.speakStreamingChunk(out, true);
                        return;
                    }
                    case "termux_run": {
                        boolean ok = TermuxBridge.dispatch(this, text, "", true);
                        String out = ok ? "Dispatched command to Termux." : "Termux RUN_COMMAND not granted yet — run helper script on Agent & Termux page.";
                        runOnUiThread(() -> appendConversation("Termux Bridge", out));
                        voiceEngine.speakStreamingChunk(out, true);
                        return;
                    }
                    case "memory_crud": {
                        memoryStore.add(text);
                        ecosystemBus.broadcast(EcosystemEvents.Type.MEMORY_FACT, "text", text);
                        String out = "Saved to Memory and synced across EcosystemBus.";
                        runOnUiThread(() -> appendConversation("Memory", out));
                        voiceEngine.speakStreamingChunk(out, true);
                        return;
                    }
                    default: {
                        OllamaClient ollama = new OllamaClient(ollamaUrl(), fallbackUrl(), fallbackKey());
                        String sys = "You are " + activeVoice + " inside Source Hub on Kate's Samsung Galaxy Tab S11. Mode: "
                                + activeMode + ". " + VoiceProsody.MODES.getOrDefault(activeMode, "");
                        final boolean[] firstChunk = {true};
                        String reply = ollama.chatStreaming(activeModel, sys, chatHistory, text, new OllamaClient.StreamCallback() {
                            @Override public void onToken(String token) {}
                            @Override public void onSentence(String sentence) {
                                voiceEngine.speakStreamingChunk(sentence, firstChunk[0]);
                                firstChunk[0] = false;
                            }
                        });
                        if (reply.isEmpty()) {
                            reply = "Local Ollama on 127.0.0.1:11434 did not respond yet. Start Ollama in Termux or configure an HTTPS fallback in Settings.";
                            voiceEngine.speakStreamingChunk(reply, true);
                        }
                        final String fin = reply;
                        try {
                            chatHistory.add(new JSONObject().put("role", "user").put("content", text));
                            chatHistory.add(new JSONObject().put("role", "assistant").put("content", fin));
                        } catch (Exception ignored) {}
                        runOnUiThread(() -> appendConversation(activeVoice, fin));
                        return;
                    }
                }
            }
        });
    }

    private void appendConversation(String speaker, String text) {
        sessionTurns.add(speaker + ": " + text);
        while (sessionTurns.size() > 60) sessionTurns.remove(0);
        if (voiceConversationView != null) {
            voiceConversationView.setText(String.join("\n\n", sessionTurns));
        }
    }

    // ==================== PAGE 2: AGENT & TERMUX ====================
    private void buildPageAgentTermux(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Autonomous Agent & Termux / Llama Workbench"));
        TextView modelOut = LuxeUi.body(this, theme, "Active model: " + activeModel + " @ " + ollamaUrl());
        card.addView(modelOut);
        Button discoverBtn = LuxeUi.goldButton(this, theme, "Discover Termux Llama Models", true, v -> bg.submit(() -> {
            OllamaClient oc = new OllamaClient(ollamaUrl(), fallbackUrl(), fallbackKey());
            List<String> models = oc.discoverModels();
            if (!models.isEmpty()) {
                activeModel = oc.pickBestModel(models, activeModel);
                prefs.edit().putString("ollama_model", activeModel).apply();
            }
            String msg = models.isEmpty() ? "No Ollama models found on " + ollamaUrl() + " (start ollama serve in Termux)."
                    : "Discovered " + models.size() + " models: " + String.join(", ", models) + " | Active: " + activeModel;
            runOnUiThread(() -> modelOut.setText(msg));
        }));
        Button helperBtn = LuxeUi.goldButton(this, theme, "Save Termux Helper Script", false, v -> {
            HubStore.write(this, "sourcehub-termux-bridge.sh", TermuxBridge.helperScript());
            modelOut.setText("Saved sourcehub-termux-bridge.sh to private hub folder:\n" + TermuxBridge.helperScript());
        });
        card.addView(LuxeUi.buttonRow(this, discoverBtn, helperBtn));

        EditText cmdField = LuxeUi.field(this, theme, "Termux bash command or Spec text for Contradiction Check");
        card.addView(cmdField);
        Button runTermux = LuxeUi.goldButton(this, theme, "Run in Termux", true, v -> {
            boolean ok = TermuxBridge.dispatch(this, cmdField.getText().toString(), "", true);
            modelOut.setText(ok ? "Termux RUN_COMMAND dispatched." : "Termux service not reachable — enable allow-external-apps=true in ~/.termux/termux.properties.");
        });
        Button checkSpec = LuxeUi.goldButton(this, theme, "Scan Spec Contradictions", false, v -> {
            List<SpecContradictionDetector.Conflict> cs = new SpecContradictionDetector().scan(cmdField.getText().toString());
            modelOut.setText(cs.isEmpty() ? "Zero contradictions — cleared by SpecContradictionDetector."
                    : "Detected " + cs.size() + " contradiction(s):\n" + cs);
        });
        Button queueCloud = LuxeUi.goldButton(this, theme, "Dispatch cloud.yml", false, v -> bg.submit(() -> {
            String out = cloudServices.runCloudLinuxJob(cmdField.getText().toString(), "", getGitHubToken());
            runOnUiThread(() -> modelOut.setText(out));
        }));
        card.addView(LuxeUi.buttonRow(this, runTermux, checkSpec, queueCloud));
        col.addView(card);
    }

    // ==================== PAGE 3: ECOSYSTEM HUB & ONE-BUTTON APP MANAGER ====================
    private void buildPageEcosystemHub(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Central Ecosystem Hub & One-Button App Manager"));
        card.addView(LuxeUi.body(this, theme, "Connected via signature-verified EcosystemBus (cert 74e8ddb4...0683). Direct execution — zero repeated prompts."));
        TextView ecoOut = LuxeUi.body(this, theme, "Select any app below to Upgrade, Self-Heal Fix, Build/Install, or Hand Off context.");
        card.addView(ecoOut);
        col.addView(card);

        for (AppManagerPipeline.AppTarget target : AppManagerPipeline.TARGETS) {
            boolean inst = EcosystemBus.installed(this, target.packageName);
            boolean pin = inst && EcosystemBus.pinned(this, target.packageName);
            LinearLayout appBox = LuxeUi.card(this, theme);
            appBox.addView(LuxeUi.subheading(this, theme, target.displayName + " (" + target.repo + ")"));
            appBox.addView(LuxeUi.statusPill(this, theme,
                    inst ? (pin ? "Installed • 74e8ddb4 Cert Verified" : "Installed • Cert Check Pending") : "Not Installed Yet",
                    pin ? theme.statusGreen : theme.statusAmber));

            Button upg = LuxeUi.goldButton(this, theme, "Upgrade / Install", true, v -> bg.submit(() -> {
                String res = AppManagerPipeline.runPipeline(this, target, "upgrade", getGitHubToken(), true);
                runOnUiThread(() -> ecoOut.setText(res));
            }));
            Button fix = LuxeUi.goldButton(this, theme, "Self-Heal Fix", false, v -> bg.submit(() -> {
                String res = selfHealer.healEcosystemRepo(target.repo, getGitHubToken(), 3);
                runOnUiThread(() -> ecoOut.setText(res));
            }));
            Button hand = LuxeUi.goldButton(this, theme, "Hand Off", false, v -> {
                boolean ok = ecosystemBus.handOff(this, target.packageName, "From SourceHub", "Active session context", "latest");
                ecoOut.setText(ok ? "Handed off context to " + target.displayName : target.displayName + " not installed or cert pin mismatch.");
            });
            appBox.addView(LuxeUi.buttonRow(this, upg, fix, hand));
            col.addView(appBox);
        }

        LinearLayout execCard = LuxeUi.card(this, theme);
        execCard.addView(LuxeUi.subheading(this, theme, "Autonomous Build-Order Planner & Cross-Bot Threads"));
        BuildOrderPlanner.PlanResult plan = new BuildOrderPlanner().plan(Arrays.asList(
                new BuildOrderPlanner.BuildTask("sevz", "SEVZ (Auth Broker)", 95, false, Collections.emptyList()),
                new BuildOrderPlanner.BuildTask("gsai", "Great Source AI", 90, false, Collections.singletonList("sevz")),
                new BuildOrderPlanner.BuildTask("sourcebots", "SourceBots", 85, false, Collections.singletonList("sevz")),
                new BuildOrderPlanner.BuildTask("sourcehub", "SourceHub (Central Hub)", 100, false, Arrays.asList("sevz", "gsai", "sourcebots"))
        ));
        StringBuilder sb = new StringBuilder("Topological Build Order:\n");
        for (int i = 0; i < plan.ordered.size(); i++) {
            sb.append(i + 1).append(". ").append(plan.ordered.get(i).label).append(" (urgency ").append(plan.ordered.get(i).urgency).append(")\n");
        }
        sb.append("\nRecent Cross-Bot Thread Entries: ").append(threadStore.getAllRecent(5).size());
        execCard.addView(LuxeUi.body(this, theme, sb.toString()));
        col.addView(execCard);
    }

    // ==================== PAGE 4: CLOUD SERVICES (ALL 6 EXTENSIONS) ====================
    private void buildPageCloudServices(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Managed Cloud Services (6 Extensions)"));
        card.addView(LuxeUi.body(this, theme, "Honest status for every managed cloud bridge. Never fakes a connection; GitHub Pages works out-of-the-box with your GitHub token."));
        Map<String, String> statuses = cloudServices.getHonestStatuses(!getGitHubToken().isEmpty());
        for (Map.Entry<String, String> e : statuses.entrySet()) {
            boolean connected = e.getValue().startsWith("Connected") || e.getValue().contains("Ready");
            card.addView(LuxeUi.subheading(this, theme, e.getKey()));
            card.addView(LuxeUi.statusPill(this, theme, e.getValue(), connected ? theme.statusGreen : theme.statusAmber));
        }
        col.addView(card);

        LinearLayout cfg = LuxeUi.card(this, theme);
        cfg.addView(LuxeUi.subheading(this, theme, "Configure Cloud Endpoint & Run Live Actions"));
        EditText urlField = LuxeUi.field(this, theme, "https:// or wss:// endpoint URL");
        EditText tokField = LuxeUi.field(this, theme, "Optional Bearer token");
        TextView out = LuxeUi.body(this, theme, "");
        cfg.addView(urlField);
        cfg.addView(tokField);

        Button saveVm = LuxeUi.goldButton(this, theme, "Save Linux VM", false, v -> {
            cloudServices.setEndpoint(CloudServices.KEY_LINUX_VM_URL, urlField.getText().toString(), tokField.getText().toString());
            showPage(3);
        });
        Button saveVoice = LuxeUi.goldButton(this, theme, "Save Voice WS", false, v -> {
            cloudServices.setEndpoint(CloudServices.KEY_VOICE_WS_URL, urlField.getText().toString(), tokField.getText().toString());
            showPage(3);
        });
        Button saveTel = LuxeUi.goldButton(this, theme, "Save Telephony", false, v -> {
            cloudServices.setEndpoint(CloudServices.KEY_TELEPHONY_URL, urlField.getText().toString(), tokField.getText().toString());
            showPage(3);
        });
        cfg.addView(LuxeUi.buttonRow(this, saveVm, saveVoice, saveTel));

        Button saveMail = LuxeUi.goldButton(this, theme, "Save Mail/Hook", false, v -> {
            cloudServices.setEndpoint(CloudServices.KEY_EMAIL_WEBHOOK_URL, urlField.getText().toString(), tokField.getText().toString());
            showPage(3);
        });
        Button saveFeed = LuxeUi.goldButton(this, theme, "Save OAuth/Feed", false, v -> {
            cloudServices.setEndpoint(CloudServices.KEY_OAUTH_FEED_URL, urlField.getText().toString(), tokField.getText().toString());
            showPage(3);
        });
        Button pubPage = LuxeUi.goldButton(this, theme, "Publish GitHub Page", true, v -> bg.submit(() -> {
            String html = PagesEngine.buildInteractivePageHtml("SourceHub Live Status", "Published directly from Tab S11",
                    new String[][]{{"App", "Status"}, {"SourceHub", "v2.0.0 Active"}, {"Ecosystem", "74e8ddb4 Synced"}}, 39.2904, -76.6122);
            String liveUrl = cloudServices.publishPublicPage("sourcehub-live", html, getGitHubToken());
            runOnUiThread(() -> out.setText(liveUrl.isEmpty() ? "Add GitHub token in Vault/Settings to publish to GitHub Pages." : "Published live URL: " + liveUrl));
        }));
        cfg.addView(LuxeUi.buttonRow(this, saveMail, saveFeed, pubPage));
        cfg.addView(out);
        col.addView(cfg);
    }

    // ==================== PAGE 5: BROWSER & HUMAN TAKEOVER ====================
    private void buildPageBrowserTakeover(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Browser Automation, Persistent Cookies & Human Takeover"));
        EditText urlF = LuxeUi.field(this, theme, "https://github.com/toniruffin27-wq");
        urlF.setText("https://github.com/toniruffin27-wq");
        EditText wfF = LuxeUi.field(this, theme, "Workflow steps (one per line; include 'SSO' or 'CAPTCHA' to auto-pause for Human Takeover)");
        card.addView(urlF);
        card.addView(wfF);
        card.addView(LuxeUi.goldButton(this, theme, "Launch Interactive Browser & Takeover Session", true, v -> {
            Intent i = new Intent(this, BrowserActivity.class);
            i.putExtra("url", urlF.getText().toString().trim());
            i.putExtra("workflow", wfF.getText().toString());
            startActivity(i);
        }));
        card.addView(LuxeUi.body(this, theme, "Recent visited URLs:\n" + HubStore.read(this, "visited.txt")));
        col.addView(card);
    }

    // ==================== PAGE 6: MULTI-AGENT & CODING STUDIO ====================
    private void buildPageMultiAgentCode(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Parallel Multi-Agent Fleet & GitHub Coding Studio"));
        EditText taskF = LuxeUi.field(this, theme, "Multi-agent objective (Researcher -> Builder -> Reviewer handoff)");
        TextView out = LuxeUi.body(this, theme, "Run parallel agents or inspect GitHub repos, PRs, and CI logs.");
        card.addView(taskF);
        Button runHandoff = LuxeUi.goldButton(this, theme, "Run 3-Agent Handoff", true, v -> bg.submit(() -> {
            List<MultiAgentRunner.AgentStatus> trace = multiAgentRunner.runHandoffPipeline(
                    Arrays.asList("Researcher", "Builder", "Reviewer"),
                    taskF.getText().toString(),
                    (agent, input, shared) -> "[" + agent + "] processed -> " + input);
            StringBuilder sb = new StringBuilder();
            for (MultiAgentRunner.AgentStatus st : trace) {
                sb.append(st.agentName).append(" (").append(st.state).append("): ").append(st.output).append("\n");
            }
            runOnUiThread(() -> out.setText(sb.toString()));
        }));
        Button listPrs = LuxeUi.goldButton(this, theme, "Inspect Source-Hub PRs", false, v -> bg.submit(() -> {
            List<String> prs = new GitHubCodingClient(getGitHubToken()).listPullRequests("toniruffin27-wq/Source-Hub");
            runOnUiThread(() -> out.setText(prs.isEmpty() ? "No PRs or GitHub token not configured." : String.join("\n", prs)));
        }));
        card.addView(LuxeUi.buttonRow(this, runHandoff, listPrs));
        card.addView(out);
        col.addView(card);
    }

    // ==================== PAGE 7: CONNECTORS & NATIVE MCP ====================
    private void buildPageConnectorsMcp(LinearLayout col) {
        LinearLayout mcpCard = LuxeUi.card(this, theme);
        mcpCard.addView(LuxeUi.heading(this, theme, "Native MCP JSON-RPC 2.0 Client"));
        EditText mcpUrl = LuxeUi.field(this, theme, "MCP Server URL (https://...)");
        EditText mcpTok = LuxeUi.field(this, theme, "Bearer token (optional)");
        TextView mcpOut = LuxeUi.body(this, theme, "Discover & call live MCP tools.");
        mcpCard.addView(mcpUrl);
        mcpCard.addView(mcpTok);
        mcpCard.addView(LuxeUi.goldButton(this, theme, "Discover MCP Tools (tools/list)", true, v -> bg.submit(() -> {
            List<String> tools = mcpClient.listTools(mcpUrl.getText().toString().trim(), mcpTok.getText().toString().trim());
            runOnUiThread(() -> mcpOut.setText(tools.isEmpty() ? "No tools returned — verify MCP URL/token." : String.join("\n", tools)));
        })));
        mcpCard.addView(mcpOut);
        col.addView(mcpCard);

        LinearLayout connCard = LuxeUi.card(this, theme);
        connCard.addView(LuxeUi.subheading(this, theme, "14 Real OAuth PKCE / REST Connectors"));
        TextView connOut = LuxeUi.body(this, theme, "Tap any connector to run a live API check using its saved Vault token.");
        connCard.addView(connOut);
        for (String name : ConnectorClient.CONNECTOR_ENDPOINTS.keySet()) {
            Button b = LuxeUi.goldButton(this, theme, "Test " + name, false, v -> bg.submit(() -> {
                VaultStore.VaultEntry e = vaultStore.find("secret", name);
                String res = connectorClient.testConnector(name, e == null ? "" : e.secretValue);
                runOnUiThread(() -> connOut.setText(res));
            }));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = LuxeUi.dp(this, 6);
            connCard.addView(b, lp);
        }
        col.addView(connCard);
    }

    // ==================== PAGE 8: INTERACTIVE PAGES & LIBRARY ====================
    private void buildPageInteractivePages(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Interactive Pages, Maps & Slide Decks"));
        EditText titleF = LuxeUi.field(this, theme, "Page title");
        titleF.setText("SourceHub Daily Briefing");
        card.addView(titleF);

        WebView wv = new WebView(this);
        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        wv.addJavascriptInterface(new Object() {
            @JavascriptInterface public void triggerAction(String action) {
                runOnUiThread(() -> Toast.makeText(NativeActivity.this, "Page action triggered: " + action, Toast.LENGTH_SHORT).show());
            }
        }, "SourceHubPageBridge");

        String sampleHtml = PagesEngine.buildInteractivePageHtml(
                "SourceHub Interactive Briefing",
                "Sortable/filterable table + OpenStreetMap + Native action buttons",
                new String[][]{{"Component", "Status"}, {"Offline Zipformer", "Bundled arm64-v8a"}, {"EcosystemBus", "74e8ddb4 Verified"}, {"Self-Healing CI", "Active"}},
                39.2904, -76.6122);
        wv.loadDataWithBaseURL("https://sourcehub.local/", sampleHtml, "text/html", "utf-8", null);

        Button savePage = LuxeUi.goldButton(this, theme, "Save Interactive Page", true, v -> {
            pagesEngine.createOrUpdate(null, titleF.getText().toString(), sampleHtml, true);
            Toast.makeText(this, "Saved to Pages Library (" + pagesEngine.list().size() + ")", Toast.LENGTH_SHORT).show();
        });
        Button exportDeck = LuxeUi.goldButton(this, theme, "Export Slide Deck HTML", false, v -> {
            String deck = PagesEngine.exportSlideDeckHtml(titleF.getText().toString(),
                    Arrays.asList("Ecosystem Overview", "Autonomous Voice & Agents", "3-Check Verification"));
            HubStore.write(this, "deck-export.html", deck);
            Toast.makeText(this, "Exported deck-export.html", Toast.LENGTH_SHORT).show();
        });
        card.addView(LuxeUi.buttonRow(this, savePage, exportDeck));
        card.addView(wv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, LuxeUi.dp(this, 420)));
        col.addView(card);
    }

    // ==================== PAGE 9: SKILLS, ROUTINES, WATCHER & TRIGGERS ====================
    private void buildPageSkillsRoutines(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Skills Library, Native Scheduler, Web Watcher & Triggers"));
        EditText rName = LuxeUi.field(this, theme, "Routine name (e.g. Nightly Ecosystem Check)");
        EditText rCmd = LuxeUi.field(this, theme, "Routine command or URL to watch");
        TextView out = LuxeUi.body(this, theme, "Saved Skills: " + skillsEngine.list().size()
                + " | Scheduled Routines: " + routineScheduler.list().size()
                + " | Triggers: " + triggerEngine.list().size());
        card.addView(rName);
        card.addView(rCmd);
        Button addR = LuxeUi.goldButton(this, theme, "Schedule Native Routine (60m)", true, v -> {
            routineScheduler.addRoutine(rName.getText().toString(), 60, rCmd.getText().toString());
            routineScheduler.scheduleAll(this);
            out.setText("Scheduled & armed with AlarmManager + BootReceiver. Total: " + routineScheduler.list().size());
        });
        Button watchUrl = LuxeUi.goldButton(this, theme, "Watch URL Diff", false, v -> bg.submit(() -> {
            WebWatcher.WatchResult wr = webWatcher.fetchAndCheck(rCmd.getText().toString().trim());
            runOnUiThread(() -> out.setText(wr.summary + " (hash=" + wr.hash + ")"));
        }));
        Button addTrg = LuxeUi.goldButton(this, theme, "Add Event Trigger", false, v -> {
            triggerEngine.add("GitHub/Webhook", rName.getText().toString(), rCmd.getText().toString());
            out.setText("Trigger saved. Total triggers: " + triggerEngine.list().size());
        });
        card.addView(LuxeUi.buttonRow(this, addR, watchUrl, addTrg));
        card.addView(out);
        col.addView(card);
    }

    // ==================== PAGE 10: CALLS, DNC, MAIL & X ====================
    private void buildPageCallsMailX(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Calls, Native Do Not Call List, Agent Mail & X"));
        EditText numF = LuxeUi.field(this, theme, "Phone number (+1...)");
        TextView out = LuxeUi.body(this, theme, "DNC Blocked Numbers: " + callManager.listDnc().size());
        card.addView(numF);
        Button dial = LuxeUi.goldButton(this, theme, "Place Call (DNC Enforced)", true, v -> {
            String num = numF.getText().toString().trim();
            if (callManager.isBlocked(num)) {
                out.setText("BLOCKED by Native Do Not Call List: " + num);
                return;
            }
            callManager.recordCallNote(num, "Outbound dial initiated", "DIALING");
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + CallManager.normalize(num))));
        });
        Button addDnc = LuxeUi.goldButton(this, theme, "Add to Do Not Call", false, v -> {
            callManager.addDnc(numF.getText().toString());
            out.setText("Added to DNC. Blocked count: " + callManager.listDnc().size());
        });
        card.addView(LuxeUi.buttonRow(this, dial, addDnc));
        card.addView(out);
        col.addView(card);
    }

    // ==================== PAGE 11: SHOPPING CART & TRAVEL ====================
    private void buildPageCartTravel(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Store-Grouped Shopping Cart & Live Travel"));
        EditText storeF = LuxeUi.field(this, theme, "Store (e.g. Amazon, Target)");
        EditText itemF = LuxeUi.field(this, theme, "Item name");
        EditText priceF = LuxeUi.field(this, theme, "Unit price (e.g. 24.99)");
        TextView cartOut = LuxeUi.body(this, theme, "Grand Total: $" + String.format("%.2f", cartManager.grandTotal())
                + " | Stores: " + cartManager.storeSubtotals());
        card.addView(storeF);
        card.addView(itemF);
        card.addView(priceF);
        Button addCart = LuxeUi.goldButton(this, theme, "Add to Cart", true, v -> {
            double p = 0;
            try { p = Double.parseDouble(priceF.getText().toString().trim()); } catch (Exception ignored) {}
            cartManager.addItem(storeF.getText().toString(), itemF.getText().toString(), 1, p, "https://www.amazon.com");
            cartOut.setText("Grand Total: $" + String.format("%.2f", cartManager.grandTotal()) + " | Stores: " + cartManager.storeSubtotals());
        });
        Button clearCart = LuxeUi.goldButton(this, theme, "Clear Cart", false, v -> {
            cartManager.clear();
            cartOut.setText("Cart cleared. Grand Total: $0.00");
        });
        Button flightBtn = LuxeUi.goldButton(this, theme, "Search Flights (BWI->LAX)", false, v -> {
            TravelManager.FlightSearchPlan fp = travelManager.buildFlightSearch("BWI", "LAX", "2027-01-15", System.currentTimeMillis());
            if (!fp.rateLimited) {
                startActivity(new Intent(this, BrowserActivity.class).putExtra("url", fp.searchUrl));
            } else {
                cartOut.setText(fp.summary);
            }
        });
        card.addView(LuxeUi.buttonRow(this, addCart, clearCart, flightBtn));
        card.addView(cartOut);
        col.addView(card);
    }

    // ==================== PAGE 12: MEMORY, VAULT & AUTO REVIEW ====================
    private void buildPageMemoryVault(LinearLayout col) {
        LinearLayout memCard = LuxeUi.card(this, theme);
        memCard.addView(LuxeUi.heading(this, theme, "Single-Item Memory CRUD"));
        EditText memF = LuxeUi.field(this, theme, "Add or search memory fact...");
        TextView memList = LuxeUi.body(this, theme, formatMemories(memoryStore.list()));
        memCard.addView(memF);
        Button addM = LuxeUi.goldButton(this, theme, "Add Memory", true, v -> {
            memoryStore.add(memF.getText().toString());
            memF.setText("");
            memList.setText(formatMemories(memoryStore.list()));
        });
        Button searchM = LuxeUi.goldButton(this, theme, "Search", false, v ->
                memList.setText(formatMemories(memoryStore.search(memF.getText().toString()))));
        Button delFirst = LuxeUi.dangerButton(this, theme, "Delete Latest", v -> {
            List<MemoryStore.MemoryItem> all = memoryStore.list();
            if (!all.isEmpty()) memoryStore.delete(all.get(0).id);
            memList.setText(formatMemories(memoryStore.list()));
        });
        memCard.addView(LuxeUi.buttonRow(this, addM, searchM, delFirst));
        memCard.addView(memList);
        col.addView(memCard);

        LinearLayout vCard = LuxeUi.card(this, theme);
        vCard.addView(LuxeUi.subheading(this, theme, "AES-256-GCM Encrypted Vault & Secure Form"));
        EditText labelF = LuxeUi.field(this, theme, "Label (e.g. GitHub, Gmail, Visa)");
        EditText hintF = LuxeUi.field(this, theme, "Site / Usage hint");
        EditText secF = LuxeUi.field(this, theme, "Secret / Token / Card (never logged)");
        secF.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        TextView vList = LuxeUi.body(this, theme, formatVault(vaultStore.list()));
        vCard.addView(labelF);
        vCard.addView(hintF);
        vCard.addView(secF);
        vCard.addView(LuxeUi.goldButton(this, theme, "Save Encrypted Secret to Vault", true, v -> {
            vaultStore.put("secret", labelF.getText().toString().trim(), hintF.getText().toString().trim(), secF.getText().toString().trim());
            secF.setText("");
            vList.setText(formatVault(vaultStore.list()));
        }));
        vCard.addView(vList);
        col.addView(vCard);
    }

    // ==================== PAGE 13: SETTINGS & 3-CHECK SELF-AUDIT ====================
    private void buildPageSettingsChecks(LinearLayout col) {
        LinearLayout card = LuxeUi.card(this, theme);
        card.addView(LuxeUi.heading(this, theme, "Settings, Diagnostics & 3-Check Verification Gate"));
        Button toggleTheme = LuxeUi.goldButton(this, theme, theme.night ? "Switch to Day Mode" : "Switch to Night Mode", false, v -> setNightMode(!theme.night));
        Button lockNow = LuxeUi.goldButton(this, theme, "Lock PIN Now", false, v -> {
            PinSession.lockManually();
            showPinOverlay();
        });
        Button selfHealBtn = LuxeUi.goldButton(this, theme, "Run Self-Check", true, v -> {
            List<String> acts = selfHealer.runSelfCheckAndRepair(getFilesDir());
            Toast.makeText(this, String.join("; ", acts), Toast.LENGTH_LONG).show();
        });
        card.addView(LuxeUi.buttonRow(this, toggleTheme, lockNow, selfHealBtn));

        String asrStatus = OfflineAsr.engineBundled()
                ? (HydrationManager.isHydrated(getFilesDir()) ? "READY (arm64-v8a sherpa-onnx Zipformer verified)" : "Hydrating Zipformer model...")
                : "Engine AAR bundled at CI build time";
        card.addView(LuxeUi.body(this, theme,
                "Offline Speech Engine: " + asrStatus + "\n"
                        + "Auto Review Default: Direct Execution on Kate's Voice Commands (Zero Confirmation UI)\n"
                        + "Wallpaper: Unified Classic Source Matte + Counter-Rotating Matte Gold Sacred Geometry\n"
                        + "Screenshot Policy: Unrestricted (Zero SCREENSHOT_BLOCK_FLAG)"));
        col.addView(card);
    }

    private String formatMemories(List<MemoryStore.MemoryItem> items) {
        if (items.isEmpty()) return "No memories saved yet.";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(15, items.size()); i++) {
            sb.append("• ").append(items.get(i).text).append("\n");
        }
        return sb.toString();
    }

    private String formatVault(List<VaultStore.VaultEntry> items) {
        if (items.isEmpty()) return "Vault empty (save your GitHub token with label 'GitHub' to enable live builds & GitHub Pages).";
        StringBuilder sb = new StringBuilder();
        for (VaultStore.VaultEntry e : items) sb.append(e.redactedDisplay()).append("\n");
        return sb.toString();
    }

    private String getGitHubToken() {
        VaultStore.VaultEntry e = vaultStore.find("secret", "GitHub");
        return e == null ? "" : e.secretValue;
    }

    private String ollamaUrl() { return prefs.getString("ollama_url", OllamaClient.DEFAULT_BASE_URL); }
    private String fallbackUrl() { return prefs.getString("fallback_url", ""); }
    private String fallbackKey() {
        VaultStore.VaultEntry e = vaultStore.find("secret", "FallbackLLM");
        return e == null ? "" : e.secretValue;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceEngine != null) voiceEngine.shutdown();
        if (multiAgentRunner != null) multiAgentRunner.shutdown();
        bg.shutdownNow();
    }
}
