package com.source.hub;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;

public class NativeActivity extends Activity {
    // palette FBF7EE D4AF37 E6BE68 F4E4C1 7EB6D9 plasma
    private static final int PARCHMENT = 0xFFFBF7EE;
    private static final int INK = 0xFF2A1A04;
    private static final int PLASMA = 0xFF0A1220;
    private static final int PLASMA_TEXT = 0xFFF4E4C1;
    private static final int BLUE = 0xFF7EB6D9;
    private static boolean unlocked;

    private TextToSpeech tts;
    private SpeechRecognizer recognizer;
    private boolean ttsReady;
    private boolean keepListening;
    private boolean meetingMode;
    private String voiceName = "";
    private String gitSha = "";
    private float rate = 1f;
    private float pitch = 1f;
    private final ArrayList<String> turns = new ArrayList<String>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int inflight;
    private long inflightStart;
    private String inflightLabel = "";
    private String currentPage = "eve";

    private View lockView;
    private View appView;
    private FrameLayout pages;
    private TextView headerStatus;
    private TextView codeView;
    private TextView eveLog;
    private EditText eveAsk;
    private CheckBox handsFree;
    private CheckBox bargeIn;
    private Spinner modeSpinner;
    private EditText customMode;
    private EditText scriptBox;
    private EditText slotBox;
    private EditText talkNumber;
    private long sessionStart;
    private boolean sessionWarned;
    private boolean scriptArmed;
    private boolean voiceNoteMode;
    private boolean held;
    private int scriptPos;
    private ArrayList<String> scriptSays = new ArrayList<String>();
    private String lastSpoken = "";
    private String speechLang = "en-US";
    private Locale speechLocale = Locale.US;
    private Spinner personaSpinner;
    private TextView taskView;
    private EditText taskPayload;
    private Spinner taskKind;
    private TextView fileView;
    private EditText fileFilter;
    private EditText fileName;
    private EditText fileBody;
    private TextView gitView;
    private EditText gitRepo;
    private EditText gitPath;
    private EditText gitBody;
    private EditText gitWorkflow;
    private EditText webUrl;
    private EditText webQuery;
    private TextView webResult;
    private TextView meetLog;
    private EditText dialNumber;
    private EditText mailTo;
    private EditText mailSubject;
    private EditText mailBody;
    private EditText alarmHour;
    private EditText alarmMinute;
    private EditText alarmLabel;
    private EditText bookTitle;
    private EditText shareText;
    private EditText contactName;
    private EditText contactPhone;
    private EditText modelName;
    private EditText apiBase;
    private EditText apiKey;
    private EditText rateField;
    private EditText pitchField;
    private EditText eveSearch;
    private EditText memoryBody;
    private TextView memoryCount;
    private EditText stepBox;
    private ImageView webPicture;
    private EditText buildName;
    private EditText buildPackage;
    private EditText buildTitle;
    private EditText buildScreen;
    private EditText buildLink;
    private TextView buildView;
    private String code = "";

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (inflight > 0 && headerStatus != null) {
                headerStatus.setText(inflightLabel + " — elapsed " + (System.currentTimeMillis() - inflightStart) + " ms");
                handler.postDelayed(this, 400);
            }
        }
    };

    private final Runnable taskPoll = new Runnable() {
        @Override
        public void run() {
            if ("tasks".equals(currentPage)) paintTasks();
            checkSession();
            handler.postDelayed(this, 1000);
        }
    };

    private interface Worker {
        void work(Outcome outcome) throws Exception;
    }

    private static final class Outcome {
        String detail = "";
        int bytes;
        Runnable ui;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BLUE);
        getWindow().setNavigationBarColor(0xFF000000);
        getWindow().setBackgroundDrawable(new ColorDrawable(PARCHMENT));
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(decor.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                || (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)) {
            java.util.ArrayList<String> needed = new java.util.ArrayList<String>();
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.RECORD_AUDIO);
            }
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS);
            }
            if (needed.size() > 0) requestPermissions(needed.toArray(new String[0]), 21);
        }
        tts = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) tts.setLanguage(Locale.US);
        });
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(PARCHMENT);
        View band = new View(this);
        band.setBackgroundColor(BLUE);
        root.addView(band, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(7)));
        lockView = buildLock();
        appView = buildApp();
        root.addView(lockView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(appView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        showLock(!unlocked);
        handler.post(taskPoll);
    }

    @Override
    protected void onPause() {
        keepListening = false;
        if (recognizer != null) recognizer.stopListening();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (recognizer != null) recognizer.destroy();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    private View buildLock() {
        LinearLayout col = page();
        TextView title = label("Source Hub");
        title.setTextSize(42);
        title.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.ITALIC));
        col.addView(title);
        col.addView(label("Enter 0110"));
        codeView = label("○○○○");
        codeView.setTextSize(28);
        col.addView(codeView);
        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"", "0", "del"}};
        for (String[] rowKeys : keys) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (String key : rowKeys) {
                Button button = gold(key.length() == 0 ? "" : ("del".equals(key) ? "⌫" : key), v -> press(key));
                if (key.length() == 0) button.setEnabled(false);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                row.addView(button, lp);
            }
            col.addView(row);
        }
        return new ScrollView(this) {{
            addView(col);
        }};
    }

    private void press(String key) {
        if ("del".equals(key)) {
            if (code.length() > 0) code = code.substring(0, code.length() - 1);
        } else if (key.length() > 0 && code.length() < 4) {
            code = code + key;
        }
        StringBuilder dots = new StringBuilder();
        for (int i = 0; i < 4; i++) dots.append(i < code.length() ? "●" : "○");
        codeView.setText(dots.toString());
        if (code.length() < 4) return;
        if ("0110".equals(code)) {
            unlocked = true;
            code = "";
            showLock(false);
            return;
        }
        code = "";
        codeView.setText("That code does not open the hub.");
    }

    private void showLock(boolean locked) {
        lockView.setVisibility(locked ? View.VISIBLE : View.GONE);
        appView.setVisibility(locked ? View.GONE : View.VISIBLE);
    }

    private View buildApp() {
        LinearLayout app = new LinearLayout(this);
        app.setOrientation(LinearLayout.VERTICAL);
        app.setBackgroundColor(PARCHMENT);
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(dp(12), dp(8), dp(12), dp(4));
        TextView title = label("Source Hub");
        title.setTextSize(34);
        title.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.ITALIC));
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(gold("Lock", v -> {
            unlocked = false;
            stopListen();
            showLock(true);
        }));
        app.addView(header);
        headerStatus = label("Native Source Hub. Buttons do only the work named on them.");
        headerStatus.setPadding(dp(12), 0, dp(12), dp(6));
        app.addView(headerStatus);
        HorizontalScrollView nav = new HorizontalScrollView(this);
        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        nav.addView(navRow);
        String[] names = {"Eve", "Talk", "Memory", "Tasks", "Files", "GitHub", "Build", "Web", "Notes", "Device", "Systems", "Settings"};
        String[] tags = {"eve", "talk", "memory", "tasks", "files", "github", "build", "web", "notes", "device", "systems", "settings"};
        for (int i = 0; i < names.length; i++) {
            String tag = tags[i];
            Button button = gold(names[i], v -> show(tag));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            navRow.addView(button, lp);
        }
        app.addView(nav);
        pages = new FrameLayout(this);
        rateField = field("Rate");
        pitchField = field("Pitch");
        modelName = field("Model name");
        addPage(buildEve(), "eve");
        addPage(buildTalk(), "talk");
        addPage(buildMemory(), "memory");
        addPage(buildTasks(), "tasks");
        addPage(buildFiles(), "files");
        addPage(buildGit(), "github");
        addPage(buildBuild(), "build");
        addPage(buildWeb(), "web");
        addPage(buildNotes(), "notes");
        addPage(buildDevice(), "device");
        addPage(buildSystems(), "systems");
        addPage(buildSettings(), "settings");
        app.addView(pages, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        show("eve");
        loadPrefs();
        String savedLog = HubStore.read(this, "eve-log.txt");
        if (savedLog.length() > 0) eveLog.setText(savedLog + "\n");
        loadChat();
        String notes = HubStore.read(this, "meeting-notes.txt");
        if (notes.length() > 0) meetLog.setText(notes);
        return app;
    }

    private void addPage(View view, String tag) {
        view.setTag(tag);
        pages.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private View buildEve() {
        LinearLayout col = page();
        col.addView(label("Eve answers from the tablet model at 127.0.0.1:11434. She does not pretend a tool ran."));
        personaSpinner = new Spinner(this);
        personaSpinner.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"Eve", "Ara", "Rex", "Sal", "Leo", "Gork"}));
        col.addView(personaSpinner);
        addButton(col, "Apply persona cadence", v -> applyPersonaCadence());
        handsFree = new CheckBox(this);
        handsFree.setText("Hands-free: after Eve finishes a line, listen again");
        handsFree.setTextColor(INK);
        col.addView(handsFree);
        bargeIn = new CheckBox(this);
        bargeIn.setText("Keep the mic open while Eve speaks");
        bargeIn.setTextColor(INK);
        col.addView(bargeIn);
        col.addView(label("Headphones. The mic can hear the speaker and cut her off. This is barge-in, not full-duplex speech-to-speech."));
        col.addView(label("Conversation"));
        eveLog = bodyText("");
        eveLog.setMinHeight(dp(220));
        ScrollView logScroll = new ScrollView(this);
        logScroll.addView(eveLog);
        col.addView(logScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(280)));
        col.addView(label("Message"));
        eveAsk = field("Talk to Eve, or type search, research, browse, dial, queue, remember");
        eveAsk.setMinLines(3);
        col.addView(eveAsk);
        col.addView(label("Search bar"));
        eveSearch = field("Search words");
        col.addView(eveSearch);
        addButton(col, "Send", v -> send());
        addButton(col, "Listen", v -> startListen(false, false));
        addButton(col, "Stop", v -> stopListen());
        addButton(col, "Search", v -> {
            String q = eveSearch.getText().toString().trim();
            if (q.length() == 0) q = eveAsk.getText().toString().trim();
            if (q.length() == 0) {
                headerStatus.setText("Type what to search first.");
                return;
            }
            you(q);
            search(q);
        });
        addButton(col, "Research", v -> {
            String q = eveSearch.getText().toString().trim();
            if (q.length() == 0) q = eveAsk.getText().toString().trim();
            if (q.length() == 0) {
                headerStatus.setText("Type what to research first.");
                return;
            }
            you(q);
            research(q);
        });
        addButton(col, "Remember", v -> rememberLine(eveAsk.getText().toString().trim()));
        addButton(col, "Queue", v -> {
            String q = eveAsk.getText().toString().trim();
            if (q.length() == 0) {
                headerStatus.setText("Type the task to queue.");
                return;
            }
            String result = HubJobs.enqueue(this, "model", q, q);
            headerStatus.setText(result);
            if ("queued".equals(result)) startService(new Intent(this, TaskService.class));
        });
        return scroll(col);
    }

    private View buildTalk() {
        LinearLayout col = page();
        col.addView(label("Talk uses the tablet speech recognizer and the tablet text-to-speech voice. It is not a full-duplex speech engine, not an 80-voice catalog, and not a cloned voice."));
        col.addView(label("Mode changes the instruction sent to the tablet model. It does not install a new voice."));
        modeSpinner = new Spinner(this);
        modeSpinner.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"Assistant", "Therapist", "Meditation", "Storyteller", "Motivation", "Debate", "Kids", "Romantic", "Conspiracy", "Unhinged", "Custom"}));
        col.addView(modeSpinner);
        col.addView(label("Custom mode text"));
        customMode = field("Used only when Custom is selected");
        customMode.setMinLines(3);
        col.addView(customMode);
        addButton(col, "Save mode", v -> {
            saveMode();
            headerStatus.setText("Mode saved. The next reply uses it.");
        });
        addButton(col, "Count tablet voices", v -> countVoices());
        addButton(col, "Pick speech language", v -> pickLanguage());
        addButton(col, "Save session summary", v -> headerStatus.setText(writeSessionSummary()));
        col.addView(label("Call script. One say: line per spoken step. Slots are comma-separated. A match is saved. Nothing is booked with a business."));
        scriptBox = field("say: What time works?");
        scriptBox.setMinLines(5);
        col.addView(scriptBox);
        slotBox = field("Slots, for example 6pm, 7pm");
        col.addView(slotBox);
        addButton(col, "Run script", v -> runScript());
        col.addView(label("Phone number"));
        talkNumber = field("Digits to dial");
        col.addView(talkNumber);
        addButton(col, "Place call", v -> placeCall(talkNumber.getText().toString()));
        addButton(col, "Open Zoom", v -> openInstalled("us.zoom.videomeetings", "Zoom"));
        addButton(col, "Open Meet", v -> openInstalled("com.google.android.apps.meetings", "Meet"));
        addButton(col, "Open Teams", v -> openInstalled("com.microsoft.teams", "Teams"));
        addButton(col, "Recap notes", v -> recapNotes());
        addButton(col, "Hand to next persona", v -> handOff());
        addButton(col, "Notify me", v -> notifyMe());
        return scroll(col);
    }

    private View buildMemory() {
        LinearLayout col = page();
        col.addView(label("Long memory stays on this tablet. The conversation is stored in chat.json. Memory text is stored in memory.txt and is sent with later questions. Neither one is a cloud account."));
        memoryCount = label("0 stored turns");
        col.addView(memoryCount);
        col.addView(label("Memory text"));
        memoryBody = field("Facts you want Eve to keep");
        memoryBody.setMinLines(8);
        String saved = HubStore.read(this, "memory.txt");
        if (saved.length() > 0) memoryBody.setText(saved);
        col.addView(memoryBody);
        addButton(col, "Save memory", v -> {
            String wrote = HubStore.write(this, "memory.txt", memoryBody.getText().toString());
            headerStatus.setText(wrote + " memory.txt");
        });
        addButton(col, "Reload memory", v -> {
            memoryBody.setText(HubStore.read(this, "memory.txt"));
            loadChat();
            headerStatus.setText(turns.size() + " stored turns reloaded.");
        });
        addButton(col, "Forget memory", v -> approve("forget-memory", "Clear memory.txt? The conversation log stays.", () -> {
            headerStatus.setText(HubStore.write(this, "memory.txt", ""));
            memoryBody.setText("");
        }));
        return scroll(col);
    }

    private View buildTasks() {
        LinearLayout col = page();
        col.addView(label("Queued work keeps a notification up while it runs, including after you leave this page. Force-stopping the app stops it. Resume unfinished puts a stopped running task back in the queue."));
        col.addView(label("One task"));
        taskKind = new Spinner(this);
        taskKind.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"Note", "Web GET", "GitHub GET", "Tablet model", "Search"}));
        col.addView(taskKind);
        taskPayload = field("Note text, https address, GitHub path starting with /, a prompt, or search words");
        taskPayload.setMinLines(3);
        col.addView(taskPayload);
        addButton(col, "Add task", v -> addTask());
        col.addView(label("Steps, one per line. Start each line with note:, http:, github:, model:, or search:"));
        stepBox = field("search: saturn");
        stepBox.setMinLines(6);
        col.addView(stepBox);
        addButton(col, "Queue steps", v -> queueSteps());
        addButton(col, "Run queue", v -> startService(new Intent(this, TaskService.class)));
        addButton(col, "Resume unfinished", v -> {
            headerStatus.setText(HubJobs.resumeUnfinished(this));
            startService(new Intent(this, TaskService.class));
            paintTasks();
        });
        addButton(col, "Write report", v -> showReport());
        col.addView(label("Task results"));
        taskView = bodyText("No tasks yet.");
        taskView.setMinHeight(dp(180));
        col.addView(taskView);
        return scroll(col);
    }

    private View buildFiles() {
        LinearLayout col = page();
        col.addView(label("Files live in this app's private hub folder. Names are letters, numbers, dots, and dashes."));
        fileFilter = field("Filter names");
        fileFilter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { paintFiles(); }
        });
        col.addView(fileFilter);
        addButton(col, "Refresh", v -> paintFiles());
        fileView = bodyText("");
        col.addView(fileView);
        col.addView(label("File name"));
        fileName = field("File name");
        col.addView(fileName);
        col.addView(label("File text"));
        fileBody = field("File text");
        fileBody.setMinLines(8);
        col.addView(fileBody);
        addButton(col, "Open", v -> {
            String name = fileName.getText().toString().trim();
            String text = HubStore.read(this, name);
            fileBody.setText(text);
            headerStatus.setText(text.length() == 0 ? "Empty or missing." : "Read " + text.getBytes(StandardCharsets.UTF_8).length + " bytes.");
        });
        addButton(col, "Save", v -> headerStatus.setText(HubStore.write(this, fileName.getText().toString().trim(), fileBody.getText().toString()) + " " + fileName.getText().toString().trim()));
        addButton(col, "Delete", v -> approve("delete-file", "Delete " + fileName.getText().toString().trim() + "?", () -> {
            headerStatus.setText(HubStore.remove(this, fileName.getText().toString().trim()));
            paintFiles();
        }));
        addButton(col, "Test files", v -> {
            String wrote = HubStore.write(this, "check.txt", "ok");
            String read = HubStore.read(this, "check.txt");
            String removed = HubStore.remove(this, "check.txt");
            headerStatus.setText(wrote + ", read " + read + ", " + removed);
            paintFiles();
        });
        return scroll(col);
    }

    private View buildGit() {
        LinearLayout col = page();
        col.addView(label("Uses the GitHub token saved in Settings. Writes and dispatches ask first. A dispatch response is not a finished run."));
        gitRepo = field("Repo, for example Source-Hub");
        gitPath = field("Path, for example README.md");
        gitWorkflow = field("Workflow file, for example blank.yml");
        gitWorkflow.setText("blank.yml");
        gitBody = field("File contents");
        gitBody.setMinLines(8);
        col.addView(gitRepo);
        col.addView(gitPath);
        col.addView(gitWorkflow);
        col.addView(label("File text"));
        col.addView(gitBody);
        addButton(col, "List repos", v -> listRepos());
        addButton(col, "Load file", v -> loadRepoFile());
        addButton(col, "Save file", v -> saveRepoFile());
        addButton(col, "Dispatch workflow", v -> dispatchWorkflow(gitRepo.getText().toString().trim(), gitWorkflow.getText().toString().trim()));
        addButton(col, "Refresh run", v -> refreshRun(gitRepo.getText().toString().trim(), gitWorkflow.getText().toString().trim()));
        addButton(col, "Dispatch cloud.yml", v -> dispatchWorkflow("Source-Hub", "cloud.yml"));
        col.addView(label("GitHub result"));
        gitView = bodyText("");
        gitView.setMinHeight(dp(160));
        col.addView(gitView);
        return scroll(col);
    }

    private View buildBuild() {
        LinearLayout col = page();
        col.addView(label("Build writes a one-screen Android app and asks GitHub to compile it. The tablet has no compiler. This does not build an arbitrary app from a sentence. Fill the fields. Dispatch build sends them. Refresh build reads the run. The APK address is real only after the run says success."));
        buildName = field("App name, letters and dashes, not SourceHub");
        buildPackage = field("Package, for example com.example.notes");
        buildTitle = field("Screen title");
        col.addView(label("App name"));
        col.addView(buildName);
        col.addView(label("Package"));
        col.addView(buildPackage);
        col.addView(label("Screen title"));
        col.addView(buildTitle);
        col.addView(label("Screen text"));
        buildScreen = field("The words the new app shows");
        buildScreen.setMinLines(6);
        col.addView(buildScreen);
        col.addView(label("Optional https button"));
        buildLink = field("https:// or leave empty");
        col.addView(buildLink);
        addButton(col, "Dispatch build", v -> dispatchBuild());
        addButton(col, "Refresh build", v -> refreshRun("Source-Hub", "build-app.yml", buildView));
        addButton(col, "Open APK address", v -> openWeb(apkAddress()));
        col.addView(label("Build result"));
        buildView = bodyText("No build requested yet.");
        buildView.setMinHeight(dp(160));
        col.addView(buildView);
        return scroll(col);
    }

    private View buildWeb() {
        LinearLayout col = page();
        col.addView(label("Opens https pages in the in-app browser. Fetch shows the response this app actually received."));
        col.addView(label("Address"));
        webUrl = field("https://");
        col.addView(webUrl);
        col.addView(label("Search bar"));
        webQuery = field("Search words");
        col.addView(webQuery);
        addButton(col, "Open", v -> openWeb(webUrl.getText().toString().trim()));
        addButton(col, "Fetch", v -> fetch(webUrl.getText().toString().trim()));
        addButton(col, "Search web", v -> search(webQuery.getText().toString().trim()));
        addButton(col, "Research", v -> research(webQuery.getText().toString().trim()));
        webPicture = new ImageView(this);
        webPicture.setAdjustViewBounds(true);
        webPicture.setBackgroundColor(PLASMA);
        col.addView(label("Picture"));
        col.addView(webPicture, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));
        col.addView(label("Result"));
        webResult = bodyText("");
        webResult.setMinHeight(dp(180));
        col.addView(webResult);
        return scroll(col);
    }

    private View buildNotes() {
        LinearLayout col = page();
        col.addView(label("Notes stay on this tablet. This does not join Zoom, Meet, or Teams."));
        addButton(col, "Start notes", v -> startListen(true, true));
        addButton(col, "Stop notes", v -> stopListen());
        addButton(col, "Summarize notes", v -> summarizeNotes());
        addButton(col, "Share notes", v -> {
            String notes = HubStore.read(this, "meeting-notes.txt");
            if (notes.length() == 0) {
                headerStatus.setText("No notes yet.");
                return;
            }
            share(notes);
        });
        meetLog = bodyText("");
        col.addView(meetLog);
        return scroll(col);
    }

    private View buildDevice() {
        LinearLayout col = page();
        col.addView(label("These open a system app or download a real file. None of them invent a completed call, email, or install."));
        col.addView(label("Phone"));
        dialNumber = field("Phone number");
        col.addView(dialNumber);
        addButton(col, "Dial", v -> dial(dialNumber.getText().toString()));
        col.addView(label("Mail"));
        mailTo = field("Email address");
        mailSubject = field("Subject");
        col.addView(label("Message"));
        mailBody = field("Message");
        mailBody.setMinLines(5);
        col.addView(mailTo);
        col.addView(mailSubject);
        col.addView(mailBody);
        addButton(col, "Mail", v -> mail());
        alarmHour = field("Hour 0-23");
        alarmMinute = field("Minute 0-59");
        alarmLabel = field("Alarm label");
        col.addView(alarmHour);
        col.addView(alarmMinute);
        col.addView(alarmLabel);
        addButton(col, "Alarm", v -> alarm());
        bookTitle = field("Calendar title");
        col.addView(bookTitle);
        addButton(col, "Calendar", v -> book());
        shareText = field("Text to share");
        col.addView(shareText);
        addButton(col, "Share", v -> share(shareText.getText().toString()));
        addButton(col, "Location", v -> where());
        addButton(col, "Tailscale", v -> tailscale());
        addButton(col, "Install voices", v -> {
            try {
                startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));
            } catch (Exception e) {
                headerStatus.setText("Voice installer did not open: " + e.getMessage());
            }
        });
        contactName = field("Contact name");
        contactPhone = field("Contact phone");
        col.addView(contactName);
        col.addView(contactPhone);
        addButton(col, "Add contact", v -> contact());
        addButton(col, "Install Source Hub", v -> installUrl("source-hub", "https://github.com/toniruffin27-wq/Source-Hub/raw/main/download/SourceHub.apk"));
        addButton(col, "Install SEVZ", v -> installUrl("sevz", "https://drive.google.com/uc?export=download&id=1ofJJIazb_b6M4PoHK7Ef7Nc5B9yDApeL"));
        addButton(col, "Install SourceBots", v -> installUrl("sourcebots", "https://drive.google.com/uc?export=download&id=1zuGReDKbELJokze8cIaLySyPcE-912O0"));
        addButton(col, "Install Great Source AI", v -> installUrl("great-source", "https://drive.google.com/uc?export=download&id=1tPgsvmLrEdqDdj3dl8gJDbVjef_535n7"));
        col.addView(label("Source Music has no install file in this app. Change and Fix still file the request on GitHub."));
        col.addView(label("Samsung Tab 11"));
        addButton(col, "Self-heal", v -> fleet("Source-Hub", "Self-heal"));
        addButton(col, "Change SEVZ", v -> fleet("sevz", "Change"));
        addButton(col, "Fix SEVZ", v -> fleet("sevz", "Fix"));
        addButton(col, "Change SourceBots", v -> fleet("sourcebots", "Change"));
        addButton(col, "Fix SourceBots", v -> fleet("sourcebots", "Fix"));
        addButton(col, "Change Great Source AI", v -> fleet("great-source-ai", "Change"));
        addButton(col, "Fix Great Source AI", v -> fleet("great-source-ai", "Fix"));
        addButton(col, "Change Source Music", v -> fleet("source-music", "Change"));
        addButton(col, "Fix Source Music", v -> fleet("source-music", "Fix"));
        addButton(col, "Web desk", v -> startActivity(new Intent(this, MainActivity.class)));
        return scroll(col);
    }

    private View buildSettings() {
        LinearLayout col = page();
        col.addView(label("The token and API key are stored in the Android keystore. This page never shows them again after you save."));
        col.addView(label("Model"));
        col.addView(modelName);
        col.addView(label("Speech rate and pitch"));
        col.addView(rateField);
        col.addView(pitchField);
        apiBase = field("Optional https API URL");
        apiKey = field("Optional API key");
        col.addView(apiBase);
        col.addView(apiKey);
        EditText token = field("GitHub token");
        col.addView(token);
        addButton(col, "Save settings", v -> saveSettings(token.getText().toString()));
        addButton(col, "Clear saved approvals", v -> headerStatus.setText(HubStore.clearApprovals(this)));
        addButton(col, "List voices", v -> listVoices());
        addButton(col, "List tablet models", v -> listModels());
        addButton(col, "Test tablet model", v -> testModel());
        return scroll(col);
    }

    private void loadPrefs() {
        String model = HubStore.read(this, "model.txt").trim();
        modelName.setText(model.length() == 0 ? "tinyllama" : model);
        String savedRate = HubStore.read(this, "rate.txt").trim();
        String savedPitch = HubStore.read(this, "pitch.txt").trim();
        if (savedRate.length() == 0) rateField.setText("1.0");
        else rateField.setText(savedRate);
        if (savedPitch.length() == 0) pitchField.setText("1.05");
        else pitchField.setText(savedPitch);
        applyVoiceSettings();
        voiceName = HubStore.read(this, "voice.txt").trim();
        handsFree.setChecked("yes".equals(HubStore.read(this, "hands.txt").trim()));
        if (bargeIn != null) bargeIn.setChecked("yes".equals(HubStore.read(this, "barge.txt").trim()));
        String savedMode = HubStore.read(this, "mode.txt").trim();
        if (modeSpinner != null && savedMode.length() > 0) {
            for (int i = 0; i < modeSpinner.getCount(); i++) {
                if (savedMode.equals(String.valueOf(modeSpinner.getItemAtPosition(i)))) modeSpinner.setSelection(i);
            }
        }
        if (customMode != null) customMode.setText(HubStore.read(this, "custom-mode.txt"));
        speechLang = HubStore.read(this, "speech-lang.txt").trim();
        if (speechLang.length() == 0) speechLang = "en-US";
        String persona = HubStore.read(this, "persona.txt").trim();
        String[] names = {"Eve", "Ara", "Rex", "Sal", "Leo", "Gork"};
        for (int i = 0; i < names.length; i++) if (names[i].equals(persona)) personaSpinner.setSelection(i);
        String tokenState = HubStore.vaultGet(this, "github-token").length() == 0 ? "No GitHub token saved." : "GitHub token is saved.";
        headerStatus.setText(tokenState);
    }

    private void saveSettings(String token) {
        applyVoiceSettings();
        String model = modelName.getText().toString().trim();
        if (model.length() == 0 || model.length() > 80) {
            headerStatus.setText("Model name is empty or too long.");
            return;
        }
        headerStatus.setText("Model " + HubStore.write(this, "model.txt", model)
                + ", rate " + HubStore.write(this, "rate.txt", Float.toString(rate))
                + ", pitch " + HubStore.write(this, "pitch.txt", Float.toString(pitch)));
        HubStore.write(this, "hands.txt", handsFree.isChecked() ? "yes" : "no");
        if (bargeIn != null) HubStore.write(this, "barge.txt", bargeIn.isChecked() ? "yes" : "no");
        saveMode();
        Object selected = personaSpinner.getSelectedItem();
        if (selected != null) HubStore.write(this, "persona.txt", selected.toString());
        String base = apiBase.getText().toString().trim();
        if (base.length() > 0) {
            if (!base.startsWith("https://")) {
                headerStatus.setText("API URL must start with https://");
                return;
            }
            headerStatus.setText("API " + HubStore.vaultPut(this, "api-base", base));
        }
        String key = apiKey.getText().toString().trim();
        if (key.length() > 0) headerStatus.setText("API key " + HubStore.vaultPut(this, "api-key", key));
        if (token != null && token.trim().length() > 0) {
            headerStatus.setText("Token " + HubStore.vaultPut(this, "github-token", token.trim()));
        }
        apiKey.setText("");
    }

    private void applyPersonaCadence() {
        Object selected = personaSpinner.getSelectedItem();
        String name = selected == null ? "Eve" : selected.toString();
        float nextRate = 1f;
        float nextPitch = 1.05f;
        if ("Ara".equals(name)) { nextRate = 0.92f; nextPitch = 1.2f; }
        else if ("Rex".equals(name)) { nextRate = 0.88f; nextPitch = 0.8f; }
        else if ("Sal".equals(name)) { nextRate = 1f; nextPitch = 1f; }
        else if ("Leo".equals(name)) { nextRate = 1.12f; nextPitch = 0.95f; }
        else if ("Gork".equals(name)) { nextRate = 0.8f; nextPitch = 0.78f; }
        rateField.setText(Float.toString(nextRate));
        pitchField.setText(Float.toString(nextPitch));
        applyVoiceSettings();
        HubStore.write(this, "persona.txt", name);
        HubStore.write(this, "rate.txt", Float.toString(rate));
        HubStore.write(this, "pitch.txt", Float.toString(pitch));
        headerStatus.setText(name + " cadence saved. Rate " + rate + ", pitch " + pitch + ". Tablet voice, not a clone.");
    }

    private void show(String tag) {
        currentPage = tag;
        for (int i = 0; i < pages.getChildCount(); i++) {
            View child = pages.getChildAt(i);
            child.setVisibility(tag.equals(child.getTag()) ? View.VISIBLE : View.GONE);
        }
        if ("files".equals(tag)) paintFiles();
        if ("tasks".equals(tag)) paintTasks();
    }

    private void send() {
        String text = eveAsk.getText().toString().trim();
        if (text.length() == 0) return;
        eveAsk.setText("");
        you(text);
        if (!command(text)) askModel(text);
    }

    private boolean command(String raw) {
        String text = raw.trim();
        String low = text.toLowerCase(Locale.US);
        if (low.equals("take control") || low.equals("take over")) {
            held = true;
            headerStatus.setText("Take control. Finish the step, then say resume.");
            return true;
        }
        if (low.equals("resume")) {
            held = false;
            headerStatus.setText("Going.");
            return true;
        }
        if (held) {
            headerStatus.setText("Take control is still on. Say resume when that step is done.");
            return true;
        }
        if (low.equals("self-heal") || low.equals("self heal")) {
            fleet("Source-Hub", "Self-heal");
            return true;
        }
        if (low.equals("build") || low.equals("build app")) {
            show("build");
            headerStatus.setText("Build is open. The tablet does not compile. Dispatch build asks GitHub.");
            return true;
        }
        if (low.startsWith("research ")) {
            String q = text.substring(9).trim();
            if (q.length() == 0) {
                headerStatus.setText("Type something to research.");
                return true;
            }
            research(q);
            return true;
        }
        if (low.startsWith("search ") || low.startsWith("look up ")) {
            String q = text.substring(low.startsWith("search ") ? 7 : 8).trim();
            if (q.length() == 0) {
                headerStatus.setText("Type something to search.");
                return true;
            }
            search(q);
            return true;
        }
        if ((low.startsWith("browse ") || low.startsWith("open ")) && text.contains("https://")) {
            openWeb(text.substring(text.indexOf("https://")).trim());
            return true;
        }
        if (low.startsWith("fetch ") && text.contains("https://")) {
            fetch(text.substring(text.indexOf("https://")).trim());
            return true;
        }
        if ((low.startsWith("dial ") || low.startsWith("call ")) && text.substring(5).matches(".*[0-9].*")) {
            dial(text.substring(5));
            return true;
        }
        if (low.startsWith("remember ")) {
            String line = text.substring(9).trim();
            String old = HubStore.read(this, "memory.txt");
            String saved = HubStore.write(this, "memory.txt", (old.length() == 0 ? "" : old + "\n") + line);
            headerStatus.setText(saved + " memory.txt");
            return true;
        }
        if (low.equals("forget")) {
            headerStatus.setText(HubStore.write(this, "memory.txt", ""));
            if (memoryBody != null) memoryBody.setText("");
            return true;
        }
        if (low.equals("report")) {
            showReport();
            return true;
        }
        if (low.startsWith("queue ")) {
            String job = text.substring(6).trim();
            headerStatus.setText(HubJobs.enqueue(this, "model", job, job));
            startService(new Intent(this, TaskService.class));
            return true;
        }
        if (low.equals("repos") || low.equals("github")) {
            show("github");
            listRepos();
            return true;
        }
        if (low.equals("install source hub") || low.equals("install sourcehub")) {
            installUrl("source-hub", "https://github.com/toniruffin27-wq/Source-Hub/raw/main/download/SourceHub.apk");
            return true;
        }
        if (low.equals("install sevz")) {
            installUrl("sevz", "https://drive.google.com/uc?export=download&id=1ofJJIazb_b6M4PoHK7Ef7Nc5B9yDApeL");
            return true;
        }
        if (low.equals("install sourcebots")) {
            installUrl("sourcebots", "https://drive.google.com/uc?export=download&id=1zuGReDKbELJokze8cIaLySyPcE-912O0");
            return true;
        }
        if (low.equals("install great source")) {
            installUrl("great-source", "https://drive.google.com/uc?export=download&id=1tPgsvmLrEdqDdj3dl8gJDbVjef_535n7");
            return true;
        }
        return false;
    }

    private void you(String line) {
        eveLog.append("You: " + line + "\n");
        turns.add("user:" + line);
        appendFile("eve-log.txt", "You: " + line);
        saveChat();
    }

    private void speak(String line, boolean aloud) {
        eveLog.append("Eve: " + line + "\n\n");
        turns.add("eve:" + line);
        appendFile("eve-log.txt", "Eve: " + line);
        saveChat();
        if (!aloud) return;
        say(line, "eve-last");
    }

    private void say(String line, String utteranceId) {
        if (!ttsReady || tts == null || line == null || line.trim().length() == 0) return;
        applyVoiceSettings();
        if (voiceName.length() > 0 && tts.getVoices() != null) {
            for (Voice voice : tts.getVoices()) {
                if (voiceName.equals(voice.getName())) {
                    tts.setVoice(voice);
                    break;
                }
            }
        }
        try {
            tts.setLanguage(speechLocale);
        } catch (Exception ignored) {
        }
        String speech = forSpeech(line);
        lastSpoken = speech;
        String[] bits = speech.split("(?<=[.!?])\\s+");
        if (bits.length == 0) bits = new String[]{speech};
        int count = Math.min(bits.length, 4);
        int last = -1;
        for (int i = 0; i < count; i++) if (bits[i].trim().length() > 0) last = i;
        if (last < 0) return;
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String ignoredId) {}
            @Override public void onError(String ignoredId) {}
            @Override public void onDone(String doneId) {
                if (!utteranceId.equals(doneId)) return;
                runOnUiThread(() -> afterSpeech(doneId));
            }
        });
        boolean first = true;
        for (int i = 0; i < count; i++) {
            String bit = bits[i].trim();
            if (bit.length() == 0) continue;
            float nextRate = rate;
            float nextPitch = pitch;
            if (bit.endsWith("?")) { nextRate = rate * 0.92f; nextPitch = Math.min(2f, pitch * 1.06f); }
            else if (bit.length() < 40) nextRate = Math.min(2f, rate * 1.08f);
            else if (bit.length() > 120) nextRate = Math.max(0.5f, rate * 0.94f);
            tts.setSpeechRate(nextRate);
            tts.setPitch(nextPitch);
            String id = (i == last) ? utteranceId : "eve-part-" + i;
            tts.speak(bit, first ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, null, id);
            first = false;
        }
        if (bargeIn != null && bargeIn.isChecked() && "eve-last".equals(utteranceId)) startListen(true, false);
    }

    private void askModel(String text) {
        Object selected = personaSpinner.getSelectedItem();
        String persona = selected == null ? "Eve" : selected.toString();
        String model = modelName();
        String memory = HubStore.read(this, "memory.txt");
        if (memory.length() > 2000) memory = memory.substring(memory.length() - 2000);
        String modeLine = modeInstruction();
        String prompt = "You are " + persona + " inside Source Hub on a Samsung tablet. "
                + "Be direct and short. Dry humor is allowed. Do not claim you called, emailed, edited a repository, installed an app, or searched the web. "
                + "If you do not know, say you do not know in the text. "
                + modeLine + " "
                + "Saved memory is notes from this tablet. It is not proof that an action happened.\n"
                + memory;
        JSONArray messages = new JSONArray();
        try {
            JSONObject system = new JSONObject();
            system.put("role", "system");
            system.put("content", prompt);
            messages.put(system);
            int from = Math.max(0, turns.size() - 16);
            for (int i = from; i < turns.size(); i++) {
                String turn = turns.get(i);
                JSONObject item = new JSONObject();
                String content = turn.startsWith("user:") ? turn.substring(5) : (turn.startsWith("eve:") ? turn.substring(4) : turn);
                if (content.length() > 500) content = content.substring(0, 500);
                if (turn.startsWith("user:")) {
                    item.put("role", "user");
                    item.put("content", content);
                } else {
                    item.put("role", "assistant");
                    item.put("content", content);
                }
                messages.put(item);
            }
        } catch (Exception e) {
            headerStatus.setText("Could not build the model request: " + e.getMessage());
            return;
        }
        JSONArray sent = messages;
        bg("Ask " + model, outcome -> {
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("stream", false);
            body.put("messages", sent);
            HubStore.Net net = HubStore.localModel(body.toString());
            String via = "tablet model " + model;
            if (!net.ok) {
                String api = HubStore.vaultGet(NativeActivity.this, "api-base");
                String key = HubStore.vaultGet(NativeActivity.this, "api-key");
                if (api.startsWith("https://")) {
                    net = HubStore.https("POST", api, key.length() == 0 ? "" : "Bearer " + key, body.toString(), 200000);
                    via = "saved https api";
                }
            }
            String answer = HubJobs.modelText(net);
            String route = via;
            outcome.bytes = net.bytes;
            outcome.detail = route + " HTTP " + net.code;
            HubStore.Net shown = net;
            outcome.ui = () -> {
                speak(answer, true);
                headerStatus.setText(route + " HTTP " + shown.code + ", " + shown.bytes + " bytes, " + shown.ms + " ms");
            };
        });
    }

    private void search(String query) {
        search(query, false);
    }

    private void research(String query) {
        search(query, true);
    }

    private void search(String query, boolean fetchPage) {
        if (query == null || query.trim().length() == 0) {
            headerStatus.setText("Type something to search.");
            return;
        }
        String words = query.trim();
        if (fetchPage) say("Looking that up.", "ack");
        bg(fetchPage ? "Research" : "Search", outcome -> {
            String q = URLEncoder.encode(words, "UTF-8");
            HubStore.Net net = HubStore.https("GET", "https://api.duckduckgo.com/?q=" + q + "&format=json&no_html=1&skip_disambig=1", "", "", 500000);
            outcome.bytes = net.bytes;
            if (!net.ok) {
                outcome.detail = "Search failed. " + net.error;
                return;
            }
            String text = "";
            String image = "";
            String page = "";
            try {
                JSONObject o = new JSONObject(net.text);
                text = o.optString("AbstractText");
                image = o.optString("Image");
                page = o.optString("AbstractURL");
                if (page.length() > 0) text = text + "\n" + page;
                if (text.trim().length() == 0) {
                    StringBuilder sb = new StringBuilder();
                    JSONArray rel = o.optJSONArray("RelatedTopics");
                    if (rel != null) {
                        for (int i = 0; i < rel.length() && sb.length() < 1500; i++) {
                            JSONObject item = rel.optJSONObject(i);
                            if (item == null) continue;
                            if (item.optString("Text").length() > 0) sb.append(item.optString("Text")).append("\n");
                            if (image.length() == 0 && item.optJSONObject("Icon") != null) {
                                String icon = item.optJSONObject("Icon").optString("URL");
                                if (icon.startsWith("https://")) image = icon;
                            }
                        }
                    }
                    text = sb.toString().trim();
                }
            } catch (Exception e) {
                text = "";
            }
            if (text.length() == 0) text = "DuckDuckGo returned no instant answer. HTTP " + net.code + ", " + net.bytes + " bytes.";
            if (fetchPage && page.startsWith("https://")) {
                try {
                    if (!HubStore.blockedHost(new URL(page).getHost())) {
                        HubStore.Net pageNet = HubStore.https("GET", page, "", "", 200000);
                        text = text + "\n\nPage HTTP " + pageNet.code + "\n" + plainPage(pageNet.ok ? pageNet.text : pageNet.error);
                        outcome.bytes = outcome.bytes + pageNet.bytes;
                    }
                } catch (Exception ignored) {
                }
            }
            byte[] pic = null;
            if (image.startsWith("https://")) {
                try {
                    if (!HubStore.blockedHost(new URL(image).getHost())) {
                        HubStore.Net got = HubStore.https("GET", image, "", "", 4000000);
                        if (got.ok && got.raw.length > 8) pic = got.raw;
                    }
                } catch (Exception ignored) {
                }
            }
            String shown = text;
            byte[] shownPic = pic;
            String shownImage = image;
            outcome.detail = "Search HTTP " + net.code;
            outcome.ui = () -> showSearch(words, shown, shownPic, shownImage);
        });
    }

    private void showSearch(String query, String text, byte[] pic, String imageUrl) {
        LinearLayout box = page();
        box.addView(label(text));
        Bitmap bitmap = null;
        if (pic != null) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            if (pic.length > 1500000) opts.inSampleSize = 4;
            else if (pic.length > 500000) opts.inSampleSize = 2;
            bitmap = BitmapFactory.decodeByteArray(pic, 0, pic.length, opts);
            if (bitmap != null) {
                ImageView view = new ImageView(this);
                view.setImageBitmap(bitmap);
                view.setAdjustViewBounds(true);
                box.addView(view);
            } else {
                box.addView(label("A picture URL was returned but it did not decode."));
            }
        } else {
            box.addView(label(imageUrl != null && imageUrl.length() > 0 ? "Picture URL did not load: " + imageUrl : "No picture was returned."));
        }
        if (webPicture != null) {
            if (bitmap != null) webPicture.setImageBitmap(bitmap);
            else webPicture.setImageDrawable(null);
        }
        ScrollView scroller = new ScrollView(this);
        scroller.addView(box);
        new AlertDialog.Builder(this).setTitle(query).setView(scroller).setPositiveButton("Close", (d, w) -> d.dismiss()).show();
        if (webResult != null) webResult.setText(text);
    }

    private void fetch(String url) {
        bg("Fetch", outcome -> {
            HubStore.Net net = HubStore.https("GET", url, "", "", 100000);
            outcome.bytes = net.bytes;
            outcome.detail = net.ok ? "Fetch HTTP " + net.code : "Fetch failed. " + net.error;
            String body = net.text.length() > 3000 ? net.text.substring(0, 3000) : net.text;
            outcome.ui = () -> {
                webResult.setText(outcome.detail + "\n" + body);
                showText("Fetch", outcome.detail + "\n" + body);
            };
        });
    }

    private void openWeb(String url) {
        if (url == null || !url.startsWith("https://") || url.contains(" ")) {
            headerStatus.setText("Only an https address can open.");
            return;
        }
        try {
            if (HubStore.blockedHost(new URL(url).getHost())) {
                headerStatus.setText("That host is blocked.");
                return;
            }
        } catch (Exception e) {
            headerStatus.setText("Bad address.");
            return;
        }
        Intent intent = new Intent(this, BrowserActivity.class);
        intent.putExtra("url", url);
        startActivity(intent);
    }

    private void addTask() {
        String payload = taskPayload.getText().toString().trim();
        String label = taskKind.getSelectedItem().toString();
        String kind = "note";
        if ("Web GET".equals(label)) kind = "http";
        else if ("GitHub GET".equals(label)) kind = "github";
        else if ("Tablet model".equals(label)) kind = "model";
        else if ("Search".equals(label)) kind = "search";
        headerStatus.setText(HubJobs.enqueue(this, kind, payload, payload));
        paintTasks();
    }

    private void paintTasks() {
        if (taskView == null) return;
        JSONArray tasks = HubJobs.load(this);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject task = tasks.optJSONObject(i);
            if (task == null) continue;
            sb.append(task.optString("status")).append(" ")
                    .append(task.optString("kind")).append(" ")
                    .append(task.optLong("ms")).append(" ms ")
                    .append(task.optInt("bytes")).append(" bytes\n")
                    .append(task.optString("title")).append("\n")
                    .append(task.optString("result")).append("\n\n");
        }
        taskView.setText(sb.length() == 0 ? "No tasks." : sb.toString());
    }

    private void showReport() {
        String report = HubJobs.report(this);
        showText("Report", report);
        headerStatus.setText(report.startsWith("report-") ? "Report file written." : report);
    }

    private void paintFiles() {
        String all = HubStore.list(this);
        String filter = fileFilter == null ? "" : fileFilter.getText().toString().trim().toLowerCase(Locale.US);
        if (filter.length() == 0) {
            fileView.setText(all.length() == 0 ? "No files." : all);
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (String line : all.split("\n")) {
            if (line.toLowerCase(Locale.US).contains(filter)) sb.append(line).append("\n");
        }
        fileView.setText(sb.length() == 0 ? "No matching files." : sb.toString());
    }

    private void listRepos() {
        bg("GitHub repos", outcome -> {
            String token = HubStore.vaultGet(this, "github-token");
            if (token.length() == 0) {
                outcome.detail = "No GitHub token saved.";
                return;
            }
            HubStore.Net net = HubStore.github("GET", "/user/repos?per_page=50", token, "");
            outcome.bytes = net.bytes;
            StringBuilder sb = new StringBuilder();
            try {
                JSONArray repos = new JSONArray(net.text);
                for (int i = 0; i < repos.length(); i++) {
                    JSONObject repo = repos.optJSONObject(i);
                    if (repo == null) continue;
                    sb.append(repo.optString("full_name")).append("\n");
                }
            } catch (Exception e) {
                sb.append(net.error).append("\n").append(HubJobs.clip(net.text));
            }
            String shown = "HTTP " + net.code + ", " + net.bytes + " bytes\n" + sb;
            outcome.detail = "Repos HTTP " + net.code;
            outcome.ui = () -> gitView.setText(shown);
        });
    }

    private void loadRepoFile() {
        String repo = gitRepo.getText().toString().trim();
        String path = gitPath.getText().toString().trim();
        if (!repoOk(repo) || !pathOk(path)) {
            headerStatus.setText("Repo or path is not allowed.");
            return;
        }
        bg("GitHub load", outcome -> {
            String token = HubStore.vaultGet(this, "github-token");
            if (token.length() == 0) {
                outcome.detail = "No GitHub token saved.";
                return;
            }
            HubStore.Net net = HubStore.github("GET", "/repos/toniruffin27-wq/" + repo + "/contents/" + path, token, "");
            outcome.bytes = net.bytes;
            String sha = "";
            String decoded = "";
            String message = "HTTP " + net.code;
            try {
                JSONObject obj = new JSONObject(net.text);
                sha = obj.optString("sha");
                String b64 = obj.optString("content");
                if (b64.length() > 0) decoded = new String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8);
                else message = message + " " + HubJobs.clip(net.text);
            } catch (Exception e) {
                message = message + " " + net.error + " " + HubJobs.clip(net.text);
            }
            String finalSha = sha;
            String finalText = decoded;
            String finalMessage = message;
            outcome.detail = message;
            outcome.ui = () -> {
                gitSha = finalSha;
                if (finalText.length() > 0) gitBody.setText(finalText);
                gitView.setText(finalMessage + (finalSha.length() == 0 ? "" : "\nsha " + finalSha));
            };
        });
    }

    private void saveRepoFile() {
        String repo = gitRepo.getText().toString().trim();
        String path = gitPath.getText().toString().trim();
        String content = gitBody.getText().toString();
        String sha = gitSha;
        if (!repoOk(repo) || !pathOk(path)) {
            headerStatus.setText("Repo or path is not allowed.");
            return;
        }
        approve("github-write", "Write " + path + " in toniruffin27-wq/" + repo + "?", () -> bg("GitHub write", outcome -> {
            String token = HubStore.vaultGet(this, "github-token");
            if (token.length() == 0) {
                outcome.detail = "No GitHub token saved.";
                return;
            }
            JSONObject body = new JSONObject();
            body.put("message", "Source Hub edit");
            body.put("content", Base64.encodeToString(content.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
            if (sha != null && sha.length() > 0) body.put("sha", sha);
            HubStore.Net net = HubStore.github("PUT", "/repos/toniruffin27-wq/" + repo + "/contents/" + path, token, body.toString());
            outcome.bytes = net.bytes;
            outcome.detail = (net.ok ? "GitHub write HTTP " + net.code : "GitHub write failed. " + net.error) + " " + HubJobs.clip(net.text);
            outcome.ui = () -> gitView.setText(outcome.detail);
        }));
    }

    private void dispatchWorkflow(String repo, String workflow) {
        if (!repoOk(repo) || workflow == null || !workflow.matches("[A-Za-z0-9._-]{1,80}")) {
            headerStatus.setText("Repo or workflow file is not allowed.");
            return;
        }
        approve("github-dispatch", "Dispatch " + workflow + " on " + repo + "?", () -> bg("Dispatch", outcome -> {
            String token = HubStore.vaultGet(this, "github-token");
            if (token.length() == 0) {
                outcome.detail = "No GitHub token saved.";
                return;
            }
            HubStore.Net net = HubStore.github("POST", "/repos/toniruffin27-wq/" + repo + "/actions/workflows/" + workflow + "/dispatches", token, "{\"ref\":\"main\"}");
            outcome.bytes = net.bytes;
            outcome.detail = "Dispatch HTTP " + net.code + ". " + (net.ok ? "GitHub accepted it. Refresh run to see status." : net.error + " " + HubJobs.clip(net.text));
            outcome.ui = () -> gitView.setText(outcome.detail);
        }));
    }

    private void refreshRun(String repo, String workflow) {
        if (!repoOk(repo) || workflow == null || !workflow.matches("[A-Za-z0-9._-]{1,80}")) {
            headerStatus.setText("Repo or workflow file is not allowed.");
            return;
        }
        bg("Workflow run", outcome -> {
            String token = HubStore.vaultGet(this, "github-token");
            if (token.length() == 0) {
                outcome.detail = "No GitHub token saved.";
                return;
            }
            HubStore.Net net = HubStore.github("GET", "/repos/toniruffin27-wq/" + repo + "/actions/workflows/" + workflow + "/runs?per_page=1", token, "");
            outcome.bytes = net.bytes;
            String line = "HTTP " + net.code + " " + net.error;
            try {
                JSONObject root = new JSONObject(net.text);
                JSONArray runs = root.optJSONArray("workflow_runs");
                if (runs != null && runs.length() > 0) {
                    JSONObject run = runs.getJSONObject(0);
                    line = run.optString("status") + " / " + run.optString("conclusion") + "\n" + run.optString("html_url");
                }
            } catch (Exception e) {
                line = line + " " + HubJobs.clip(net.text);
            }
            String shown = line;
            outcome.detail = "Run HTTP " + net.code;
            TextView target = gitView;
            outcome.ui = () -> {
                if (target != null) target.setText(shown);
            };
        });
    }

    private void refreshRun(String repo, String workflow, TextView target) {
        if (!repoOk(repo) || workflow == null || !workflow.matches("[A-Za-z0-9._-]{1,80}")) {
            headerStatus.setText("Repo or workflow file is not allowed.");
            return;
        }
        bg("Workflow run", outcome -> {
            String token = HubStore.vaultGet(this, "github-token");
            if (token.length() == 0) {
                outcome.detail = "No GitHub token saved.";
                return;
            }
            HubStore.Net net = HubStore.github("GET", "/repos/toniruffin27-wq/" + repo + "/actions/workflows/" + workflow + "/runs?per_page=1", token, "");
            outcome.bytes = net.bytes;
            String line = "HTTP " + net.code + " " + net.error;
            try {
                JSONObject root = new JSONObject(net.text);
                JSONArray runs = root.optJSONArray("workflow_runs");
                if (runs != null && runs.length() > 0) {
                    JSONObject run = runs.getJSONObject(0);
                    line = run.optString("status") + " / " + run.optString("conclusion") + "\n" + run.optString("html_url");
                    if ("success".equals(run.optString("conclusion")) && "build-app.yml".equals(workflow)) {
                        line = line + "\n" + apkAddress();
                    }
                }
            } catch (Exception e) {
                line = line + " " + HubJobs.clip(net.text);
            }
            String shown = line;
            outcome.detail = "Run HTTP " + net.code;
            outcome.ui = () -> {
                if (target != null) target.setText(shown);
            };
        });
    }

    private void summarizeNotes() {
        String notes = HubStore.read(this, "meeting-notes.txt");
        if (notes.length() == 0) {
            headerStatus.setText("No notes yet.");
            return;
        }
        String model = modelName();
        bg("Summarize", outcome -> {
            JSONArray messages = new JSONArray();
            JSONObject system = new JSONObject();
            system.put("role", "system");
            system.put("content", "Summarize only what is in the notes. Do not add events that are not written there.");
            JSONObject user = new JSONObject();
            user.put("role", "user");
            user.put("content", notes.length() > 8000 ? notes.substring(0, 8000) : notes);
            messages.put(system);
            messages.put(user);
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("stream", false);
            body.put("messages", messages);
            HubStore.Net net = HubStore.localModel(body.toString());
            String answer = HubJobs.modelText(net);
            outcome.bytes = net.bytes;
            outcome.detail = "Summary HTTP " + net.code;
            outcome.ui = () -> {
                showText("Summary", answer);
                speak(answer, true);
            };
        });
    }

    private void installUrl(String name, String url) {
        approve("install-" + name, "Download " + name + " and open the Android installer if the file is an APK?\n" + url, () -> bg("Download " + name, outcome -> {
            HubStore.Net net = HubStore.https("GET", url, "", "", 40000000);
            outcome.bytes = net.bytes;
            if (!net.ok) {
                outcome.detail = "Download failed. " + net.error;
                String fallback = url;
                outcome.ui = () -> openWeb(fallback);
                return;
            }
            if (net.bytes >= 40000000) {
                outcome.detail = "Hit the 40MB cap. Not installing a partial file.";
                return;
            }
            boolean apk = net.raw.length >= 4 && net.raw[0] == 'P' && net.raw[1] == 'K';
            if (!apk) {
                outcome.detail = "Not an APK. HTTP " + net.code + ", " + net.bytes + " bytes. Opening the link in the browser.";
                String fallback = url;
                outcome.ui = () -> openWeb(fallback);
                return;
            }
            String file = name + ".apk";
            HubStore.saveCache(NativeActivity.this, file, net.raw);
            outcome.detail = "APK saved, " + net.bytes + " bytes. Opening the installer.";
            outcome.ui = () -> launchInstaller(file);
        }));
    }

    private void launchInstaller(String name) {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            headerStatus.setText("Allow installs from Source Hub, then tap the install button again.");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                headerStatus.setText("Cannot open install settings: " + e.getMessage());
            }
            return;
        }
        Uri uri = Uri.parse("content://com.source.hub.files/" + name);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.setClipData(ClipData.newRawUri("apk", uri));
        try {
            startActivity(intent);
            headerStatus.setText("Installer opened for " + name + ".");
        } catch (Exception e) {
            headerStatus.setText("Installer did not open: " + e.getMessage());
        }
    }

    private void dial(String number) {
        String digits = number == null ? "" : number.replaceAll("[^0-9+]", "");
        if (digits.length() < 3 || digits.length() > 16) {
            headerStatus.setText("Enter 3 to 16 digits.");
            return;
        }
        approve("dial", "Open the phone dialer with " + digits + "? Source Hub does not place the call.", () -> {
            try {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + digits)));
                headerStatus.setText("Phone app opened. It has not placed the call.");
            } catch (Exception e) {
                headerStatus.setText("No phone app: " + e.getMessage());
            }
        });
    }

    private void mail() {
        String to = mailTo.getText().toString().trim();
        if (!to.matches("[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9.-]{1,120}")) {
            headerStatus.setText("That is not an email address.");
            return;
        }
        String subject = mailSubject.getText().toString();
        String body = mailBody.getText().toString();
        approve("mail", "Open the email app to " + to + "?", () -> {
            try {
                Intent intent = new Intent(Intent.ACTION_SENDTO);
                intent.setData(Uri.parse("mailto:" + to));
                intent.putExtra(Intent.EXTRA_SUBJECT, subject);
                intent.putExtra(Intent.EXTRA_TEXT, body);
                startActivity(intent);
                headerStatus.setText("Email app opened. It has not sent the message.");
            } catch (Exception e) {
                headerStatus.setText("No email app: " + e.getMessage());
            }
        });
    }

    private void alarm() {
        int hour;
        int minute;
        try {
            hour = Integer.parseInt(alarmHour.getText().toString().trim());
            minute = Integer.parseInt(alarmMinute.getText().toString().trim());
        } catch (Exception e) {
            headerStatus.setText("Hour and minute must be numbers.");
            return;
        }
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            headerStatus.setText("Hour must be 0-23 and minute 0-59.");
            return;
        }
        String label = alarmLabel.getText().toString().trim();
        approve("alarm", "Open the clock app for " + hour + ":" + minute + "?", () -> {
            try {
                Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM);
                intent.putExtra(AlarmClock.EXTRA_HOUR, hour);
                intent.putExtra(AlarmClock.EXTRA_MINUTES, minute);
                intent.putExtra(AlarmClock.EXTRA_MESSAGE, label.length() == 0 ? "Source Hub" : label);
                startActivity(intent);
                headerStatus.setText("Clock app opened.");
            } catch (Exception e) {
                headerStatus.setText("Clock app did not open: " + e.getMessage());
            }
        });
    }

    private void book() {
        String title = bookTitle.getText().toString().trim();
        if (title.length() == 0) {
            headerStatus.setText("Type a calendar title.");
            return;
        }
        approve("calendar", "Open the calendar for " + title + "?", () -> {
            try {
                Intent intent = new Intent(Intent.ACTION_INSERT);
                intent.setData(CalendarContract.Events.CONTENT_URI);
                intent.putExtra(CalendarContract.Events.TITLE, title);
                startActivity(intent);
                headerStatus.setText("Calendar opened.");
            } catch (Exception e) {
                headerStatus.setText("Calendar did not open: " + e.getMessage());
            }
        });
    }

    private void share(String text) {
        if (text == null || text.trim().length() == 0) {
            headerStatus.setText("Nothing to share.");
            return;
        }
        String payload = text.length() > 5000 ? text.substring(0, 5000) : text;
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, payload);
            startActivity(Intent.createChooser(intent, "Source Hub"));
        } catch (Exception e) {
            headerStatus.setText("Share did not open: " + e.getMessage());
        }
    }

    private void where() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 22);
            headerStatus.setText("Location permission requested.");
            return;
        }
        try {
            LocationManager manager = (LocationManager) getSystemService(LOCATION_SERVICE);
            Location loc = manager == null ? null : manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            headerStatus.setText(loc == null ? "No last network location." : loc.getLatitude() + "," + loc.getLongitude());
        } catch (SecurityException e) {
            headerStatus.setText("Location permission is not granted.");
        }
    }

    private void tailscale() {
        Intent launch = getPackageManager().getLaunchIntentForPackage("com.tailscale.ipn");
        if (launch == null) {
            headerStatus.setText("Tailscale is not installed.");
            return;
        }
        try {
            startActivity(launch);
            headerStatus.setText("Tailscale opened.");
        } catch (Exception e) {
            headerStatus.setText("Tailscale did not open: " + e.getMessage());
        }
    }

    private void contact() {
        String name = contactName.getText().toString().trim();
        String phone = contactPhone.getText().toString().trim();
        if (name.length() < 1 || name.length() > 80) {
            headerStatus.setText("Type a contact name.");
            return;
        }
        approve("contact", "Open contacts to add " + name + "?", () -> {
            try {
                Intent intent = new Intent(ContactsContract.Intents.Insert.ACTION);
                intent.setType(ContactsContract.RawContacts.CONTENT_TYPE);
                intent.putExtra(ContactsContract.Intents.Insert.NAME, name);
                if (phone.length() > 0) intent.putExtra(ContactsContract.Intents.Insert.PHONE, phone);
                startActivity(intent);
                headerStatus.setText("Contacts opened. The contact is not saved until you save it there.");
            } catch (Exception e) {
                headerStatus.setText("Contacts did not open: " + e.getMessage());
            }
        });
    }

    private void listVoices() {
        if (!ttsReady || tts == null || tts.getVoices() == null || tts.getVoices().isEmpty()) {
            headerStatus.setText("No voices reported. Use Install voices.");
            return;
        }
        ArrayList<String> names = new ArrayList<String>();
        for (Voice voice : tts.getVoices()) if (voice.getName() != null) names.add(voice.getName());
        String[] items = names.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Voices on this tablet").setItems(items, (d, which) -> {
            voiceName = items[which];
            headerStatus.setText(HubStore.write(this, "voice.txt", voiceName) + " " + voiceName);
        }).setNegativeButton("Close", (d, w) -> d.dismiss()).show();
    }

    private void listModels() {
        bg("Tablet models", outcome -> {
            HubStore.Net net = HubStore.localTags();
            outcome.bytes = net.bytes;
            outcome.detail = net.ok ? "Models HTTP " + net.code : "Models failed. " + net.error;
            outcome.ui = () -> showText("Tablet models", outcome.detail + "\n" + net.text);
        });
    }

    private void testModel() {
        String model = modelName();
        bg("Test " + model, outcome -> {
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("stream", false);
            JSONArray messages = new JSONArray();
            JSONObject user = new JSONObject();
            user.put("role", "user");
            user.put("content", "Reply with the single word ready.");
            messages.put(user);
            body.put("messages", messages);
            HubStore.Net net = HubStore.localModel(body.toString());
            outcome.bytes = net.bytes;
            outcome.detail = "Test HTTP " + net.code + " " + (net.ok ? "" : net.error);
            outcome.ui = () -> showText("Tablet model", HubJobs.modelText(net) + "\nHTTP " + net.code + ", " + net.bytes + " bytes, " + net.ms + " ms");
        });
    }

    private void startListen(boolean loop, boolean meeting) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 21);
            headerStatus.setText("Microphone permission is not granted.");
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            headerStatus.setText("Speech recognition is not available on this tablet.");
            return;
        }
        keepListening = loop;
        meetingMode = meeting;
        if (recognizer != null) recognizer.destroy();
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLang);
        if (sessionStart == 0) sessionStart = System.currentTimeMillis();
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) { headerStatus.setText(meeting ? "Listening for notes." : "Listening."); }
            @Override public void onBeginningOfSpeech() {
                if (bargeIn == null || !bargeIn.isChecked()) stopSpeaking();
            }
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onError(int error) {
                headerStatus.setText("Listen error " + error);
                if (keepListening) handler.postDelayed(() -> { if (keepListening && recognizer != null) recognizer.startListening(intent); }, 600);
            }
            @Override public void onPartialResults(Bundle partial) {
                ArrayList<String> list = partial == null ? null : partial.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String heard = list == null || list.isEmpty() ? "" : list.get(0);
                if (heard.length() > 0 && !echoOfEve(heard)) stopSpeaking();
            }
            @Override public void onEvent(int eventType, Bundle params) {}
            @Override public void onResults(Bundle results) {
                ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String heard = list == null || list.isEmpty() ? "" : list.get(0);
                if (heard.length() > 0 && !echoOfEve(heard)) {
                    if (voiceNoteMode) {
                        voiceNoteMode = false;
                        appendFile("voice-note.txt", heard);
                        headerStatus.setText("Voice note saved.");
                    } else if (scriptArmed) captureScript(heard);
                    else if (meetingMode) appendMeeting(heard);
                    else {
                        eveAsk.setText(heard);
                        if (handsFree.isChecked()) send();
                    }
                }
                if (keepListening && recognizer != null) recognizer.startListening(intent);
            }
        });
        recognizer.startListening(intent);
    }

    private void stopListen() {
        keepListening = false;
        meetingMode = false;
        if (recognizer != null) recognizer.stopListening();
        stopSpeaking();
        if (headerStatus != null) headerStatus.setText("Stopped.");
    }

    private void stopSpeaking() {
        if (tts != null) tts.stop();
    }

    private void afterSpeech(String doneId) {
        if ("script".equals(doneId) && scriptArmed) startListen(false, false);
        else if ("eve-last".equals(doneId) && handsFree != null && handsFree.isChecked()) startListen(false, false);
    }

    private boolean echoOfEve(String heard) {
        if (heard == null || lastSpoken.length() < 12) return false;
        String h = heard.toLowerCase(Locale.US).replaceAll("[^a-z0-9 ]", "").trim();
        String s = lastSpoken.toLowerCase(Locale.US).replaceAll("[^a-z0-9 ]", "").trim();
        if (h.length() < 4) return false;
        return s.contains(h) || h.contains(s.substring(0, Math.min(40, s.length())));
    }

    private String forSpeech(String line) {
        String[] parts = line.split("\n");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            String bit = part.trim();
            String low = bit.toLowerCase(Locale.US);
            if (low.startsWith("note:") || low.startsWith("caveat:") || low.startsWith("however,") || low.startsWith("i don't know") || low.startsWith("i do not know")) continue;
            if (sb.length() > 0) sb.append(" ");
            sb.append(bit);
        }
        String out = sb.length() == 0 ? line.trim() : sb.toString().trim();
        return out.length() > 400 ? out.substring(0, 400) : out;
    }

    private void saveMode() {
        if (modeSpinner != null && modeSpinner.getSelectedItem() != null) {
            HubStore.write(this, "mode.txt", modeSpinner.getSelectedItem().toString());
        }
        if (customMode != null) HubStore.write(this, "custom-mode.txt", customMode.getText().toString());
    }

    private String modeInstruction() {
        String mode = modeSpinner == null || modeSpinner.getSelectedItem() == null ? "Assistant" : modeSpinner.getSelectedItem().toString();
        if ("Custom".equals(mode)) {
            String custom = customMode == null ? "" : customMode.getText().toString().trim();
            if (custom.length() == 0) return "Be direct.";
            return custom.length() > 400 ? custom.substring(0, 400) : custom;
        }
        if ("Therapist".equals(mode)) return "Respond like a supportive listener. You are not a clinician and you do not diagnose. If the person may be in danger, tell them to contact local emergency services.";
        if ("Meditation".equals(mode)) return "Use short calm lines. One instruction at a time.";
        if ("Storyteller".equals(mode)) return "Answer as a short story.";
        if ("Motivation".equals(mode)) return "Be direct and encouraging. Do not promise a result you cannot verify.";
        if ("Debate".equals(mode)) return "Argue the other side in a few sentences, then stop.";
        if ("Kids".equals(mode)) return "Use short simple words. No adult topics.";
        if ("Romantic".equals(mode)) return "Be warm. No explicit sexual content.";
        if ("Conspiracy".equals(mode)) return "You may discuss a claim. Call it a claim. Do not state an unverified claim as a fact.";
        if ("Unhinged".equals(mode)) return "Be blunt and playful. No slurs. No instructions for violence or crime.";
        return "Be direct. Dry humor is fine. Do not hedge every sentence.";
    }

    private void countVoices() {
        if (!ttsReady || tts == null || tts.getVoices() == null) {
            headerStatus.setText("Speech is not ready, so the voice count is unknown.");
            return;
        }
        headerStatus.setText("This tablet has " + tts.getVoices().size() + " voices. Source Hub has no 80-voice catalog and cannot clone a voice.");
    }

    private void pickLanguage() {
        if (!ttsReady || tts == null) {
            headerStatus.setText("Speech is not ready.");
            return;
        }
        Set<Locale> langs = tts.getAvailableLanguages();
        if (langs == null || langs.isEmpty()) {
            headerStatus.setText("This tablet reported no speech languages.");
            return;
        }
        final ArrayList<Locale> list = new ArrayList<Locale>(langs);
        String[] labels = new String[list.size()];
        for (int i = 0; i < list.size(); i++) labels[i] = list.get(i).toLanguageTag();
        new AlertDialog.Builder(this).setTitle("Speech languages on this tablet").setItems(labels, (d, which) -> {
            speechLocale = list.get(which);
            speechLang = speechLocale.toLanguageTag();
            int result = tts.setLanguage(speechLocale);
            HubStore.write(this, "speech-lang.txt", speechLang);
            headerStatus.setText(result >= TextToSpeech.LANG_AVAILABLE ? "Speech language set to " + speechLang : "This tablet has no voice for " + speechLang);
        }).show();
    }

    private void checkSession() {
        if (sessionStart == 0 || sessionWarned) return;
        if (System.currentTimeMillis() - sessionStart < 30L * 60L * 1000L) return;
        sessionWarned = true;
        String saved = writeSessionSummary();
        headerStatus.setText(saved);
        say("This voice session has run 30 minutes. I saved a summary of the stored lines.", "ack");
    }

    private String writeSessionSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("Session summary from stored turns only.\n");
        int shown = 0;
        for (int i = turns.size() - 1; i >= 0 && shown < 12; i--) {
            if (turns.get(i).startsWith("user:")) {
                sb.insert(0, turns.get(i).substring(5) + "\n");
                shown++;
            }
        }
        if (shown == 0) sb.append("(no stored user lines)\n");
        String body = "Session summary from stored turns only.\n" + sb;
        String saved = HubStore.write(this, "session-summary.txt", body);
        return saved + " session-summary.txt";
    }

    private void runScript() {
        scriptSays.clear();
        scriptPos = 0;
        String raw = scriptBox == null ? "" : scriptBox.getText().toString();
        for (String line : raw.split("\n")) {
            String item = line.trim();
            if (item.toLowerCase(Locale.US).startsWith("say:")) scriptSays.add(item.substring(4).trim());
        }
        if (scriptSays.isEmpty()) {
            headerStatus.setText("Add at least one line that starts with say:");
            return;
        }
        scriptArmed = true;
        say(scriptSays.get(scriptPos), "script");
        scriptPos++;
    }

    private void captureScript(String heard) {
        scriptArmed = false;
        String old = HubStore.read(this, "requests.txt");
        String next = (old.length() == 0 ? "" : old + "\n") + heard;
        HubStore.write(this, "requests.txt", next.length() > 20000 ? next.substring(next.length() - 20000) : next);
        String matched = "";
        String slots = slotBox == null ? "" : slotBox.getText().toString();
        for (String slot : slots.split(",")) {
            String bit = slot.trim();
            if (bit.length() > 0 && heard.toLowerCase(Locale.US).contains(bit.toLowerCase(Locale.US))) matched = bit;
        }
        if (matched.length() > 0) {
            headerStatus.setText("Saved " + matched + " in requests.txt. No business was contacted.");
            say("Saved " + matched + ".", "ack");
            return;
        }
        if (scriptPos < scriptSays.size()) {
            scriptArmed = true;
            say(scriptSays.get(scriptPos), "script");
            scriptPos++;
            return;
        }
        headerStatus.setText(slots.trim().length() == 0 ? "Script finished. Heard text is in requests.txt." : "None of the slots were in what I heard. Heard text is in requests.txt.");
    }

    private void placeCall(String number) {
        String digits = number == null ? "" : number.replaceAll("[^0-9+]", "");
        if (!digits.matches("[+0-9]{3,16}")) {
            headerStatus.setText("Enter 3 to 16 digits.");
            return;
        }
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, 22);
            headerStatus.setText("Call permission is not granted.");
            return;
        }
        approve("place-call", "Ask Android to place a call to " + digits + "? Source Hub cannot tell if someone answers.", () -> {
            try {
                startActivity(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + digits)));
                headerStatus.setText("Android was asked to place the call to " + digits + ".");
            } catch (Exception e) {
                headerStatus.setText("Call was not placed: " + (e.getMessage() == null ? "failed" : e.getMessage()));
            }
        });
    }

    private void openInstalled(String pkg, String name) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch == null) {
            headerStatus.setText(name + " is not installed. Source Hub did not enter a meeting.");
            return;
        }
        startActivity(launch);
        headerStatus.setText(name + " opened. Source Hub is not in its chat and cannot post there.");
    }

    private void recapNotes() {
        String notes = HubStore.read(this, "meeting-notes.txt");
        if (notes.length() == 0) {
            headerStatus.setText("No notes yet.");
            return;
        }
        String body = "Recap from tablet notes only. Source Hub was not in the meeting chat.\n" + notes;
        if (body.length() > 20000) body = body.substring(body.length() - 20000);
        headerStatus.setText(HubStore.write(this, "recap.txt", body) + " recap.txt");
        showText("Recap", body);
    }

    private void handOff() {
        if (personaSpinner == null || personaSpinner.getCount() == 0) return;
        int next = personaSpinner.getSelectedItemPosition() + 1;
        if (next >= personaSpinner.getCount()) next = 0;
        personaSpinner.setSelection(next);
        applyPersonaCadence();
        String last = "";
        for (int i = turns.size() - 1; i >= 0; i--) {
            if (turns.get(i).startsWith("user:")) {
                last = turns.get(i).substring(5);
                break;
            }
        }
        String saved = HubStore.write(this, "handoff.txt", personaSpinner.getSelectedItem() + "\n" + last);
        headerStatus.setText(saved + " handoff.txt. Persona is now " + personaSpinner.getSelectedItem() + ". No phone call was transferred.");
    }

    private void notifyMe() {
        String last = "";
        for (int i = turns.size() - 1; i >= 0; i--) {
            if (turns.get(i).startsWith("user:")) {
                last = turns.get(i).substring(5);
                break;
            }
        }
        if (last.length() == 0) last = "No stored line.";
        android.app.NotificationManager manager = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        String channel = "sourcehub-handoff";
        if (android.os.Build.VERSION.SDK_INT >= 26 && manager != null) {
            manager.createNotificationChannel(new android.app.NotificationChannel(channel, "Source Hub handoff", android.app.NotificationManager.IMPORTANCE_DEFAULT));
        }
        android.app.Notification.Builder builder = android.os.Build.VERSION.SDK_INT >= 26
                ? new android.app.Notification.Builder(this, channel)
                : new android.app.Notification.Builder(this);
        if (manager != null) {
            manager.notify(77, builder.setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle("Source Hub").setContentText(last.length() > 80 ? last.substring(0, 80) : last).setAutoCancel(true).build());
            headerStatus.setText("Notification posted. Nobody was called.");
        } else {
            headerStatus.setText("Notification was not posted.");
        }
    }

    private void loadChat() {
        turns.clear();
        String raw = HubStore.read(this, "chat.json");
        if (raw.length() > 0) {
            try {
                JSONArray arr = new JSONObject(raw).optJSONArray("turns");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        String turn = arr.optString(i);
                        if (turn.startsWith("user:") || turn.startsWith("eve:")) turns.add(turn);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        if (turns.isEmpty()) {
            String[] lines = HubStore.read(this, "eve-log.txt").split("\n");
            String role = "";
            StringBuilder current = null;
            for (String line : lines) {
                if (line.startsWith("You: ") || line.startsWith("Eve: ")) {
                    if (current != null && role.length() > 0) turns.add(role + current);
                    role = line.startsWith("You: ") ? "user:" : "eve:";
                    current = new StringBuilder(line.substring(5));
                } else if (current != null && line.length() > 0) {
                    current.append("\n").append(line);
                }
            }
            if (current != null && role.length() > 0) turns.add(role + current);
        }
        if (memoryCount != null) memoryCount.setText(turns.size() + " stored turns");
    }

    private void saveChat() {
        try {
            while (turns.size() > 200) turns.remove(0);
            JSONArray arr = new JSONArray();
            for (int i = 0; i < turns.size(); i++) arr.put(turns.get(i));
            JSONObject root = new JSONObject();
            root.put("turns", arr);
            String rawChat = root.toString();
            while (rawChat.length() > 150000 && turns.size() > 1) {
                turns.remove(0);
                arr = new JSONArray();
                for (int i = 0; i < turns.size(); i++) arr.put(turns.get(i));
                root = new JSONObject();
                root.put("turns", arr);
                rawChat = root.toString();
            }
            HubStore.write(this, "chat.json", rawChat);
            if (memoryCount != null) memoryCount.setText(turns.size() + " stored turns");
        } catch (Exception ignored) {
        }
    }

    private void rememberLine(String line) {
        if (line == null || line.trim().length() == 0) {
            headerStatus.setText("Type a line to remember.");
            return;
        }
        String old = HubStore.read(this, "memory.txt");
        String next = (old.length() == 0 ? "" : old + "\n") + line.trim();
        if (next.length() > 20000) next = next.substring(next.length() - 20000);
        headerStatus.setText(HubStore.write(this, "memory.txt", next) + " memory.txt");
        if (memoryBody != null) memoryBody.setText(next);
    }

    private void queueSteps() {
        if (stepBox == null) return;
        String[] lines = stepBox.getText().toString().split("\n");
        int queued = 0;
        int skipped = 0;
        for (String line : lines) {
            String item = line.trim();
            if (item.length() == 0) continue;
            String low = item.toLowerCase(Locale.US);
            String kind = "";
            String payload = "";
            if (low.startsWith("note:")) {
                kind = "note";
                payload = item.substring(5).trim();
            } else if (low.startsWith("http:")) {
                kind = "http";
                payload = item.substring(5).trim();
            } else if (low.startsWith("github:")) {
                kind = "github";
                payload = item.substring(7).trim();
            } else if (low.startsWith("model:")) {
                kind = "model";
                payload = item.substring(6).trim();
            } else if (low.startsWith("search:")) {
                kind = "search";
                payload = item.substring(7).trim();
            } else {
                skipped++;
                continue;
            }
            if ("queued".equals(HubJobs.enqueue(this, kind, payload, payload))) queued++;
            else skipped++;
        }
        headerStatus.setText(queued + " queued, " + skipped + " skipped.");
        if (queued > 0) startService(new Intent(this, TaskService.class));
        paintTasks();
    }

    private void dispatchBuild() {
        String name = buildName.getText().toString().trim();
        String pkg = buildPackage.getText().toString().trim();
        String title = buildTitle.getText().toString().trim();
        String screen = buildScreen.getText().toString();
        String link = buildLink.getText().toString().trim();
        if (!name.matches("[A-Za-z][A-Za-z0-9-]{0,30}") || name.equalsIgnoreCase("SourceHub")) {
            headerStatus.setText("App name must start with a letter. It cannot be SourceHub.");
            return;
        }
        if (!pkg.matches("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+")) {
            headerStatus.setText("Package must look like com.example.notes.");
            return;
        }
        if (title.length() == 0 || title.length() > 60) {
            headerStatus.setText("Title is empty or longer than 60 characters.");
            return;
        }
        if (screen.trim().length() == 0 || screen.length() > 2000) {
            headerStatus.setText("Screen text is empty or longer than 2000 characters.");
            return;
        }
        if (link.length() > 0 && (!link.startsWith("https://") || link.contains(" ") || link.contains("\n") || link.contains("\""))) {
            headerStatus.setText("The button link must be one https address, or empty.");
            return;
        }
        approve("github-dispatch", "Ask GitHub to compile " + name + "? This tablet will not compile it.", () -> bg("Dispatch build", outcome -> {
            String token = HubStore.vaultGet(this, "github-token");
            if (token.length() == 0) {
                outcome.detail = "No GitHub token saved.";
                return;
            }
            try {
                JSONObject inputs = new JSONObject();
                inputs.put("name", name);
                inputs.put("package_id", pkg);
                inputs.put("title", title);
                inputs.put("screen", screen);
                inputs.put("link", link);
                JSONObject root = new JSONObject();
                root.put("ref", "main");
                root.put("inputs", inputs);
                HubStore.Net net = HubStore.github("POST", "/repos/toniruffin27-wq/Source-Hub/actions/workflows/build-app.yml/dispatches", token, root.toString());
                outcome.bytes = net.bytes;
                outcome.detail = "Dispatch HTTP " + net.code + ". " + (net.ok ? "GitHub accepted the build. Refresh build for status. The APK is not ready until the run says success." : net.error + " " + HubJobs.clip(net.text));
            } catch (Exception e) {
                outcome.detail = e.getMessage() == null ? "Could not build the request." : e.getMessage();
            }
            outcome.ui = () -> {
                if (buildView != null) buildView.setText(outcome.detail + "\n" + apkAddress());
            };
        }));
    }

    private String apkAddress() {
        String name = buildName == null ? "" : buildName.getText().toString().trim();
        if (!name.matches("[A-Za-z][A-Za-z0-9-]{0,30}")) name = "App";
        return "https://github.com/toniruffin27-wq/Source-Hub/raw/main/download/built-" + name + ".apk";
    }

    private static String plainPage(String html) {
        if (html == null || html.length() == 0) return "";
        String no = html.replaceAll("(?s)<script.*?>.*?</script>", " ")
                .replaceAll("(?s)<style.*?>.*?</style>", " ")
                .replaceAll("<[^>]+>", " ")
                .replace("\u0026nbsp;", " ")
                .replace("\u0026amp;", "\u0026")
                .replace("\u0026quot;", "\"")
                .replaceAll("\\s+", " ")
                .trim();
        return no.length() > 2500 ? no.substring(0, 2500) : no;
    }

    private void appendMeeting(String line) {
        appendFile("meeting-notes.txt", line);
        meetLog.append(line + "\n");
    }

    private void appendFile(String name, String line) {
        String old = HubStore.read(this, name);
        String next = (old.length() == 0 ? "" : old + "\n") + line;
        if (next.length() > 100000) next = next.substring(next.length() - 100000);
        HubStore.write(this, name, next);
    }

    private void approve(String action, String message, Runnable allow) {
        if (HubStore.allowed(this, action)) {
            allow.run();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Approval")
                .setMessage(message)
                .setPositiveButton("Allow once", (d, w) -> allow.run())
                .setNeutralButton("Always allow", (d, w) -> {
                    String saved = HubStore.allow(this, action);
                    headerStatus.setText("saved".equals(saved) ? "Always allow saved for " + action : "Always allow was not saved: " + saved);
                    if ("saved".equals(saved)) allow.run();
                })
                .setNegativeButton("Deny", (d, w) -> headerStatus.setText("Denied."))
                .show();
    }

    private long begin(String label) {
        inflight++;
        inflightStart = System.currentTimeMillis();
        inflightLabel = label;
        handler.removeCallbacks(ticker);
        handler.post(ticker);
        return inflightStart;
    }

    private void endJob(String label, long start, int bytes, String detail) {
        inflight = Math.max(0, inflight - 1);
        if (headerStatus == null) return;
        String shortDetail = detail == null ? "" : detail;
        if (shortDetail.length() > 180) shortDetail = shortDetail.substring(0, 180);
        headerStatus.setText(label + " — " + (System.currentTimeMillis() - start) + " ms, " + bytes + " bytes. " + shortDetail);
    }

    private void bg(String label, Worker worker) {
        long start = begin(label);
        new Thread(() -> {
            Outcome outcome = new Outcome();
            try {
                worker.work(outcome);
            } catch (Exception e) {
                outcome.detail = e.getMessage() == null ? "failed" : e.getMessage();
            }
            runOnUiThread(() -> {
                if (isFinishing()) return;
                endJob(label, start, outcome.bytes, outcome.detail);
                if (outcome.ui != null) outcome.ui.run();
            });
        }).start();
    }

    private void showText(String title, String text) {
        ScrollView scroller = new ScrollView(this);
        TextView view = bodyText(text);
        view.setPadding(dp(16), dp(12), dp(16), dp(12));
        scroller.addView(view);
        new AlertDialog.Builder(this).setTitle(title).setView(scroller).setPositiveButton("Close", (d, w) -> d.dismiss()).show();
    }

    private String modelName() {
        String typed = modelName == null ? "" : modelName.getText().toString().trim();
        if (typed.length() > 0) return typed;
        String saved = HubStore.read(this, "model.txt").trim();
        return saved.length() == 0 ? "tinyllama" : saved;
    }

    private void applyVoiceSettings() {
        try {
            rate = Float.parseFloat(rateField.getText().toString().trim());
        } catch (Exception e) {
            rate = 1f;
        }
        try {
            pitch = Float.parseFloat(pitchField.getText().toString().trim());
        } catch (Exception e) {
            pitch = 1f;
        }
        if (rate < 0.5f || rate > 2f) rate = 1f;
        if (pitch < 0.5f || pitch > 2f) pitch = 1f;
    }

    private boolean repoOk(String repo) {
        return repo != null && repo.matches("[A-Za-z0-9._-]{1,80}");
    }

    private boolean pathOk(String path) {
        return path != null && path.matches("[A-Za-z0-9._/-]{1,180}") && !path.contains("..");
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private View buildSystems() {
        LinearLayout col = page();
        col.addView(label("Cart, flight, deck, vault handoff, and a spoken voice note."));
        addButton(col, "Take control", v -> {
            held = true;
            headerStatus.setText("Take control. Finish the step, then say resume.");
        });
        addButton(col, "Voice note", v -> {
            voiceNoteMode = true;
            startListen(false, false);
        });
        addButton(col, "Check 3 times", v -> checkThree());
        addButton(col, "1Password", v -> openWeb("https://my.1password.com"));
        addButton(col, "X", v -> openWeb("https://x.com"));
        EditText flight = field("Flight search");
        col.addView(flight);
        addButton(col, "Flight", v -> flightSearch(flight.getText().toString().trim()));
        EditText item = field("Cart item");
        col.addView(item);
        addButton(col, "Add to cart", v -> {
            String line = item.getText().toString().trim();
            if (line.length() == 0) {
                headerStatus.setText("Type an item.");
                return;
            }
            appendFile("cart.txt", line);
            headerStatus.setText("Added to cart.");
        });
        addButton(col, "Clear cart", v -> headerStatus.setText(HubStore.write(this, "cart.txt", "")));
        addButton(col, "Checkout", v -> approve("checkout", "Checkout needs you for the card. The full number is not stored.", () ->
                headerStatus.setText("Checkout waiting.\n" + HubStore.read(this, "cart.txt"))));
        EditText deck = field("One slide per line");
        col.addView(deck);
        addButton(col, "Save deck", v -> headerStatus.setText(HubStore.write(this, "deck.txt", deck.getText().toString())));
        EditText secret = field("Passkey, CAPTCHA, or QR text");
        secret.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        col.addView(secret);
        addButton(col, "Save passkey", v -> saveSecret("passkey", secret));
        addButton(col, "Save CAPTCHA", v -> saveSecret("captcha", secret));
        addButton(col, "Save QR", v -> saveSecret("qr", secret));
        return scroll(col);
    }

    private void saveSecret(String key, EditText box) {
        String value = box.getText().toString();
        if (value.length() == 0) {
            headerStatus.setText("Type it first.");
            return;
        }
        headerStatus.setText(HubStore.vaultPut(this, key, value));
        box.setText("");
    }

    private void flightSearch(String query) {
        if (query.length() == 0) {
            headerStatus.setText("Type a flight search.");
            return;
        }
        long now = System.currentTimeMillis();
        String raw = HubStore.read(this, "flights.txt");
        String[] parts = raw.length() == 0 ? new String[0] : raw.split("\n");
        int day = 0;
        int hour = 0;
        StringBuilder keep = new StringBuilder();
        for (String part : parts) {
            try {
                long t = Long.parseLong(part.trim());
                if (now - t >= 86400000L) continue;
                day++;
                if (now - t < 3600000L) hour++;
                if (keep.length() > 0) keep.append('\n');
                keep.append(t);
            } catch (Exception ignored) {
            }
        }
        if (hour >= 60 || day >= 200) {
            headerStatus.setText("Flight search is paused. The limit is 60 an hour and 200 a day.");
            return;
        }
        if (keep.length() > 0) keep.append('\n');
        keep.append(now);
        HubStore.write(this, "flights.txt", keep.toString());
        try {
            openWeb("https://www.google.com/travel/flights?q=" + java.net.URLEncoder.encode(query, "UTF-8"));
        } catch (Exception e) {
            headerStatus.setText("Flight search did not open.");
        }
    }

    private void fleet(String repo, String action) {
        approve("github-dispatch", action + " " + repo + " on GitHub?", () -> bg(action, outcome -> {
            String token = HubStore.vaultGet(this, "github-token");
            if (token.length() == 0) {
                outcome.detail = "No GitHub token saved.";
                outcome.ui = () -> headerStatus.setText(outcome.detail);
                return;
            }
            String body = "{\"title\":\"" + action + " " + repo + "\",\"body\":\"Asked from Source Hub on this tablet.\"}";
            HubStore.Net net = HubStore.github("POST", "/repos/toniruffin27-wq/Source-Hub/issues", token, body);
            outcome.bytes = net.bytes;
            outcome.detail = net.ok ? (action + " filed for " + repo + ".") : ("GitHub HTTP " + net.code);
            outcome.ui = () -> headerStatus.setText(outcome.detail);
        }));
    }

    private void checkThree() {
        StringBuilder failed = new StringBuilder();
        for (int pass = 1; pass <= 3; pass++) {
            String body = "pass-" + pass;
            if (!"saved".equals(HubStore.write(this, "check-pass.txt", body)) || !body.equals(HubStore.read(this, "check-pass.txt"))) {
                failed.append("Pass ").append(pass).append(": file check failed. ");
            }
            HubStore.remove(this, "check-pass.txt");
            String secret = "secret-" + pass;
            String put = HubStore.vaultPut(this, "check-secret", secret);
            String got = HubStore.vaultGet(this, "check-secret");
            HubStore.remove(this, "vault-check-secret.bin");
            if (!"saved".equals(put) || !secret.equals(got)) {
                failed.append("Pass ").append(pass).append(": vault check failed. ");
            }
            if (!HubStore.blockedHost("localhost") || HubStore.blockedHost("github.com")) {
                failed.append("Pass ").append(pass).append(": site rules failed. ");
            }
            if (pages == null || pages.findViewWithTag("systems") == null) {
                failed.append("Pass ").append(pass).append(": Systems screen missing. ");
            }
            if (tts == null) failed.append("Pass ").append(pass).append(": voice missing. ");
        }
        if (failed.length() == 0) {
            headerStatus.setText("3 checks clear");
            speak("Three checks clear.", true);
        } else {
            headerStatus.setText(failed.toString());
        }
    }

    private LinearLayout page() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(12), dp(16), dp(28));
        col.setBackgroundColor(PARCHMENT);
        return col;
    }

    private ScrollView scroll(LinearLayout child) {
        ScrollView scroller = new ScrollView(this);
        scroller.setBackgroundColor(PARCHMENT);
        scroller.addView(child, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroller;
    }

    private TextView label(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(INK);
        view.setTextSize(18);
        view.setPadding(0, dp(4), 0, dp(4));
        return view;
    }

    private TextView bodyText(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(PLASMA_TEXT);
        view.setBackgroundColor(PLASMA);
        view.setTextSize(16);
        view.setPadding(dp(12), dp(10), dp(12), dp(10));
        return view;
    }

    private EditText field(String hint) {
        EditText edit = new EditText(this);
        edit.setHint(hint);
        edit.setHintTextColor(0xFF8A7040);
        edit.setTextColor(INK);
        edit.setSingleLine(false);
        GradientDrawable box = new GradientDrawable();
        box.setColor(PARCHMENT);
        box.setCornerRadius(dp(12));
        box.setStroke(Math.max(1, dp(1)), 0xFFE6BE68);
        edit.setBackground(box);
        edit.setPadding(dp(12), dp(10), dp(12), dp(10));
        return edit;
    }

    private Button gold(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTransformationMethod(null);
        button.setTextColor(INK);
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFFFFF2B2, 0xFFE6BE68, 0xFFC89B3C});
        drawable.setCornerRadius(dp(22));
        drawable.setStroke(Math.max(1, dp(1)), 0xFFE6BE68);
        button.setBackground(drawable);
        button.setPadding(dp(14), dp(10), dp(14), dp(10));
        button.setOnClickListener(listener);
        return button;
    }

    private void addButton(LinearLayout col, String text, View.OnClickListener listener) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        col.addView(gold(text, listener), lp);
    }
}
