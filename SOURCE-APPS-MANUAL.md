# Source Apps Manual: Use and Manual Builds

This manual covers four apps:

1. Source Hub
2. Great Source AI
3. Source AI Reader
4. Source Bots

It does not cover Source Music.

The manual has two parts for each app:
- **What the app can do.** It tells you what each screen and feature does and how to use it.
- **Manual build.** It tells you how to build, test, sign, install, and publish the app by hand.

**Status:** The UI steps come from the current source code and repo docs. The apps have **not been checked on a physical tablet**. Use each repo's `HARDWARE-TEST-CHECKLIST.md` before you mark a build as device-verified.

---

## 0. Shared information

### 0.1 Versions and requirements

| App | Package | Version (code) | Minimum Android | CPU | Build needs |
|---|---|---|---|---|---|
| Source Hub | `com.source.hub` | 2.3.0 (29) | Android 8.0 (API 26) | `arm64-v8a` | JDK 17, SDK Platform 34, build-tools 34.0.0, Gradle 8.9 (no wrapper), Node for checks |
| Great Source AI | `com.unfiltered.chat` | 1.1.0 (38) | Android 7.0 (API 24) | `arm64-v8a` | JDK 17, SDK Platform 34, NDK `26.3.11579264`, CMake `3.22.1`, Gradle wrapper 8.7 |
| Source AI Reader | `ai.sourcereader.app` | 1.4.1 (7) | Android 8.0 (API 26) | `arm64-v8a`, `armeabi-v7a`, `x86_64` | JDK 17, SDK Platform 35, build-tools 35.0.0, Gradle wrapper 8.9, Node 20+ for bridge tests |
| Source Bots | `com.sourcebots.app` | 0.9.0 (39) | Android 10 (API 29) | No native libs | JDK 17, SDK Platform 35, build-tools 35.0.0, Gradle wrapper 8.9 |

All four apps use the same release signing key. The certificate SHA-256 is:

`74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683`

The common default app lock code is `0110`. Source AI Reader then asks you to change to a 6 to 12 digit PIN.

### 0.2 One-time computer setup

Install these tools:
- JDK 17 (for example Temurin 17).
- Android SDK command-line tools.
- Android SDK Platform 34 and 35.
- Android build-tools 34.0.0 and 35.0.0.
- Android platform-tools (for `adb`).
- NDK `26.3.11579264` and CMake `3.22.1` (Great Source AI only).
- Gradle 8.9 (Source Hub only; the other apps use their wrapper).
- Node.js 20 or later (optional; for Source Hub checks and Reader bridge tests).

Set your shell variables:

```sh
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
```

Install SDK packages if needed:

```sh
sdkmanager "platforms;android-34" "platforms;android-35" \
  "build-tools;34.0.0" "build-tools;35.0.0" "platform-tools" \
  "ndk;26.3.11579264" "cmake;3.22.1"
```

In each repo, create `local.properties` (it is ignored by Git):

```properties
sdk.dir=/path/to/android-sdk
```

### 0.3 Debug builds and release builds

**Debug build**
- Uses the Android debug key.
- Needs no signing secrets.
- Installs directly on a tablet for testing.
- Cannot update an app that was signed with the shared release key.

**Release build**
- Needs all four signing values:

| Variable | Meaning |
|---|---|
| `SIGNING_KEYSTORE` | Absolute path to the shared `.jks` file |
| `SIGNING_STORE_PASSWORD` | Keystore password |
| `SIGNING_KEY_ALIAS` | Key alias |
| `SIGNING_KEY_PASSWORD` | Key password |

- There is **no debug-key fallback**. The build fails with a clear message when any value is missing.
- Keep the keystore and passwords outside the repo. Never commit them.
- Great Source AI and Source Bots also read an optional, git-ignored `signing.properties` file at the repo root with keys `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Source Hub and Source AI Reader read only the environment variables.
- GitHub Actions stores the keystore as `SIGNING_KEYSTORE_B64` (base64 of the `.jks`) plus the same three password/alias secrets.

If you have the base64 keystore text, write it to a file outside the repo:

```sh
mkdir -p ~/keys
printf '%s' "$SIGNING_KEYSTORE_B64" | base64 -d > ~/keys/shared-release.jks
export SIGNING_KEYSTORE="$HOME/keys/shared-release.jks"
export SIGNING_STORE_PASSWORD='...'
export SIGNING_KEY_ALIAS='...'
export SIGNING_KEY_PASSWORD='...'
```

### 0.4 Install an APK on a tablet

1. Copy the APK to the tablet, or use `adb install -r app.apk`.
2. On the tablet, allow "Install unknown apps" for the file app or browser if Android asks.
3. Tap the APK and confirm the install.
4. Open the app and enter `0110` (Reader may ask you to set a 6+ digit PIN).

If Android refuses an update, the installed app has a different signing key. Uninstalling removes app data, so export a backup first where the app supports it.

---

## 1. Source Hub

Repo: `Source-Hub`  
Docs inside the repo: `README.md`, `MANUAL.md`, `HARDWARE-TEST-CHECKLIST.md`

### 1.1 What Source Hub can do

Source Hub is the center of the Source app family. It uses Java and Android views. It has no ads or tracking and needs no paid service by default.

#### Main native pages

| Page | What it does | How to use it |
|---|---|---|
| Chat & Live Call | Chat with Eve, SEVZ, SourceBots, or Great Source AI. Attach files and pictures. Use the live call bar, mute, switch bots, keep call audio in the background, and reopen saved chats. | Pick a bot, type or use voice. Use the call bar to mute, switch, or end a call. |
| Reasoning Brain & App Creator | Pick Auto, Cloud, Ollama, or On-Device routing. Cloud providers are OpenRouter, OpenAI, Anthropic, and Gemini with keys in the encrypted vault. Discover the Termux Ollama server. Toggle reasoning trace, Think, DeepSearch, and Always-On Cloud. Create a new one-screen Android app through GitHub, and install the latest built APK. | Save provider keys first. Pick the route and switches. To create an app, fill the app title, text, and optional HTTPS button, dispatch the build, then refresh the run. |
| Ecosystem Hub | Manage every repo in `toniruffin27-wq`: refresh the list, AI edit a file on a `bots/<task-id>` work branch with a pull request, upgrade CI, self-heal a repo, install the latest release APK, and launch installed sister apps. | Tap Refresh, pick a repo, then choose the action. GitHub writes open a work branch and pull request. |
| Cloud Services | Shows honest status for six cloud extensions. Saves HTTPS endpoint URLs and optional bearer tokens. Tests the shared Cloudflare Bridge health. Stores webhook, Linux VM, and telephony endpoints. | Open the service, enter an HTTPS URL and optional token, then save and test. |
| Browser & Takeover | Opens a built-in browser for public HTTPS pages. Private and local addresses are blocked. | Enter an HTTPS address and open it. |
| Multi-Agent & Code | Runs a small parallel worker fleet and shows each result. | Give the job, start the fleet, then read each worker result. |
| Connectors & MCP | Lists tools from an HTTPS MCP JSON-RPC 2.0 server. | Add the server URL and token if needed, then load the tool list. |
| Interactive Pages | Builds a self-contained HTML report and saves it for preview. | Choose the report content and save it, then open the preview. |
| Skills & Routines | Shows installed skills, active routines, and the web watcher. | Open the page to view what is installed and active. |
| Calls, Mail & X | Stores Do Not Call entries and opens system screens for approved calls, mail, alarms, and calendar. It does not place calls or send mail by itself. | Add entries, then open the system app when the page asks. |
| Cart & Travel | Groups saved cart items by store and keeps travel details. | Add items with their store, and add travel details. |
| Memory & Vault | Keeps long-term memory and chat history. Stores secrets in an AES-256-GCM vault backed by the Android keystore. | Open the vault to save keys. Save the GitHub token under the label **GitHub**. The token stays masked. |
| Settings & 3-Checks | Language, voice catalog, cloned voices, Studio and Google cloud voice keys, notification permission, app lock, and built-in health checks. | Open Settings to change values and run the checks. |
| Issue & Health | Polls GitHub Issues labelled `issue-event` from the five apps. Validates and de-duplicates each event, posts a notification for new events, lets you move an event through triage states, or opens it on GitHub. | Open the page, tap an event, and choose a triage state or **Open in GitHub**. |

#### Classic native screens

These screens are still present. See `MANUAL.md` for the full screen-by-screen guide.

- **Eve and local tablet model.** Eve calls the model running in Termux at `http://127.0.0.1:11434/api/chat`. The default model name is `tinyllama`. Change it in Settings if you pulled another model. If the tablet model does not answer and you saved an HTTPS API URL, the app tries that URL second.
- **Voice and voice model.** The app ships the sherpa-onnx engine only. To use offline voice input, open **Settings → Offline Speech & Diagnostics** and tap **Download Offline Voice Model**. It downloads about 70 MB from the pinned release, checks the pinned SHA-256, shows progress, and posts a status notification. Until the model is installed, voice input offers a download prompt or the **Use system speech** dialog. You can also download the model from the Live Call prompt.
- **Eve commands.** Type and send phrases such as `search ...`, `look up ...`, `browse https://...`, `fetch https://...`, `dial ...`, `remember ...`, `forget`, `report`, `queue ...`, `repos`, `install source hub`, `install sevz`, `install sourcebots`, or `install great source`.
- **Tasks.** Task kinds are Note, Web GET, GitHub GET, and Tablet model. Add task stores it in `tasks.json`. Run queue runs queued tasks one at a time and keeps a **Source Hub queue** notification up while it runs. Resume unfinished puts a stuck or paused task back to queued. Write report writes `report-YYYY-MM-DD.txt`. A task is `done` only after the HTTP call or file write succeeds.
- **Files.** Uses a private hub folder. Refresh lists names and sizes. Open, Save, and Delete use the file name box. Test files writes `check.txt`, reads it back, deletes it, and shows the three results.
- **GitHub.** Save a token in Settings first. List repos, Load file, Save file, Dispatch workflow, Refresh run, and Dispatch `cloud.yml` are on this page. Load a file before you save it so the write has the current SHA. HTTP 204 means GitHub accepted the dispatch; it does not mean the run finished.
- **Web.** Open opens an HTTPS address in the in-app browser (private and local addresses are blocked). Fetch downloads the address and shows the HTTP code, size, and start of the text. Search web uses the DuckDuckGo instant-answer window.
- **Notes.** Start notes listens and appends to `meeting-notes.txt`. Stop notes stops the mic. Summarize notes sends the notes to the tablet model. Share notes opens the share sheet. It does not join Zoom, Meet, or Teams.
- **Device.** Dial opens the phone app with the number filled in. Mail opens the email app. Alarm opens the clock app. Calendar opens a new event. Share opens the share sheet. Location shows the last coarse network location. Tailscale opens the app if installed. Install voices opens the system voice-data installer. Add contact opens contacts. Install Source Hub, SEVZ, SourceBots, and Great Source AI download their APK or file and open the installer or browser.
- **Memory.** Save memory writes `memory.txt`. Reload memory reads it again and counts saved conversation turns. Forget memory clears `memory.txt` after approval. Eve's Remember button appends the message box to `memory.txt`. The chat log is kept in `chat.json` up to the last 200 turns.
- **Research and pictures.** Search, Research, Fetch, and Open are on the Web page. Research fetches the top HTTPS page and shows the HTTP code plus the start of the text. It does not invent sources.
- **Multi-step work.** The Tasks steps window takes one real job per line: `note: text`, `http: https://...`, `github: /repos/...`, `model: prompt`, or `search: words`. Queue steps runs matching lines and skips others.
- **Build.** Dispatch build asks GitHub's `build-app.yml` workflow to generate and compile a one-screen app with your title, text, and optional HTTPS button. Refresh build shows the run. The APK link appears after success.
- **Talk.** Talk mode has tablet speech recognition and text-to-speech, keep-mic-open while Eve speaks, hands-free, modes (Assistant, Therapist, Meditation, Storyteller, Motivation, Debate, Kids, Romantic, Conspiracy, Unhinged, Custom), language picker, session summary after 30 minutes, scripts, and call buttons that open Zoom, Meet, or Teams if installed. Speech is turn-based; it is not a full-duplex phone call.
- **Web desk.** The button named **Web desk** opens the previous Source Hub page. Use the native pages for the work listed above.

#### Approval and safety rules

- Mail, dial, alarm, calendar, contacts, file delete, GitHub writes, workflow dispatch, and installs open an approval window with **Allow once**, **Always allow**, and **Deny**.
- **Always allow** is stored in the app's Android keystore. **Deny** does nothing.
- GitHub changes go to a work branch such as `bots/<task-id>` or `overhaul/<id>` with a pull request. A direct change to `main` needs an explicit target and confirmation.
- A status line reports success only after an HTTP code, a saved file, or a system app that opened. A model sentence is not proof.

#### Limits

- Source Hub does not compile an arbitrary app on the tablet. It asks GitHub to build a one-screen app.
- It does not send email, place phone calls, or sit inside Zoom, Meet, or Teams.
- It does not change Termux, install Source Music, track location in the background, or fake connected accounts.
- Voice cloning needs an ElevenLabs key or a local Termux cloning server. Cloud models and GitHub features need the matching saved key or token.
- The cloud computer is the GitHub Action `cloud.yml`, not the tablet.

### 1.2 Manual build for Source Hub

Source Hub has **no Gradle wrapper**. Install Gradle 8.9 and run `gradle`.

#### Step 1: Get the sherpa-onnx engine files

```sh
cd Source-Hub
bash scripts/fetch-asr-model.sh --aar-only
```

This downloads `app/libs/sherpa-onnx-2.0.4.aar` with a pinned SHA-256 check. The voice model is **not** put in the APK; the app downloads it on demand.

#### Step 2: Run tests and build debug

```sh
gradle --no-daemon testDebugUnitTest assembleDebug lintDebug
node tools/check-actions.mjs
node tools/check-platform.mjs
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

Install on a connected tablet:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

#### Step 3: Build a signed release

```sh
export SIGNING_KEYSTORE=/absolute/path/to/shared-release.jks
export SIGNING_STORE_PASSWORD='...'
export SIGNING_KEY_ALIAS='...'
export SIGNING_KEY_PASSWORD='...'
gradle --no-daemon assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk`

Check the signature and version:

```sh
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
aapt dump badging app/build/outputs/apk/release/app-release.apk | head -3
```

The signer SHA-256 must be `74e8ddb4...0683`.

#### Step 4: What CI does

Workflow: `.github/workflows/blank.yml` (name **Source Hub**)

- Triggers on push to `main` and on manual dispatch.
- Runs static checks, fetches the AAR with `--aar-only`, runs JVM unit tests, builds the signed release, checks the APK has `arm64-v8a` native libs and no `assets/asr/`, verifies the certificate, uploads the APK artifact, and creates or updates release `v2.3.0` with `SourceHub-v2.3.0.apk`.
- Manual dispatch inputs: `action` (`build`, `check-only`, `upgrade`, `fix`) and optional `request`.
- Needs repo secrets: `SIGNING_KEYSTORE_B64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.

Version files to update before a new release: `app/build.gradle` (`versionName`, `versionCode`) and the version text shown in About/Settings.

---

## 2. Great Source AI

Repo: `great-source-ai`  
Docs inside the repo: `README.md`, `HARDWARE-TEST-CHECKLIST.md`  
Note: the in-app **More → Manual** page still shows older 1.0.16 text. This section describes the current 1.1.0 app.

### 2.1 What Great Source AI can do

Great Source AI is a tablet-first assistant. Its assistant is called MUI. It uses Java and Android views and has a day/night sky with gold, champagne, and peach colors.

#### Chat and replies

- Type in **Ask MUI** and tap **SEND**.
- Replies stream as they arrive. **Stop** cancels a reply.
- Each reply has actions such as **Copy**, **Edit**, **Retry**, **Regenerate**, and feedback. Replies show first-token timing.
- Earlier turns and memory carry forward. Markdown is sanitized.
- HTML, SVG, or code answers can open in a sealed preview panel on wide screens.
- If a reply cites a source without a real lookup, the app gives an honest "no verified source" reply.

#### Models and routes

- The model chip above the composer opens the model picker.
- The Source Cloud AI Bridge works on first run with no key. The default is Source Cloud GPT-4o Mini. The list also has Claude Haiku 4.5, Gemini 2.5 Flash Lite, DeepSeek Chat, Llama 3.3 70B, Qwen 2.5 72B, Dolphin Mistral 24B Venice, and Grok 4.7.
- You can add One AI API Key models, custom OpenRouter model IDs, or a local GGUF model.
- The route pill in the composer cycles **Cloud / Local / Auto**.
  - **Cloud** uses the Source Cloud AI Bridge.
  - **Local** sends prompts only to a downloaded on-device GGUF model.
  - **Auto** picks what is available.
- **Private mode** forces the local route and pauses web tools and picture search.
- **On-device model:** add a GGUF file by Hugging Face link in Settings → Add a model. The app checks for a supported ARM64 processor before loading it. It runs through llama.cpp in `libgsllm.so`, has no built-in weights, and is free and offline.
- The brain pill cycles **Auto / Online only / Sev only**. Long-press it (or More → Brain) to open the Brain page. Sev's brain is the Termux server; if it is missing, run `sh ~/sev/sev-start` in Termux.

#### Reply modes (v1.1.0)

Tap the mode chip above the composer to cycle:

1. **Grounded** — stay with verified facts.
2. **Imaginative** — the model marks speculation with `[Speculation]` and keeps it apart from verified facts.
3. **Think** — the model shows short step-by-step reasoning before the answer.

#### Voice

- **Talk mode** toggles spoken input and replies. **Open Dialogue** starts a live voice call screen.
- Spoken replies use the Studio Cloud Voice picker (Eve, Ara, Rex, Sal, Leo, or Una) through the bridge, with preview buttons. Markdown is stripped before speech.
- Barge-in stops speech and cancels the reply when you start talking.
- **Live voice transcript:** the screen and controls exist. The sherpa-onnx engine and model files are not bundled, so the transcript shows an honest setup message instead of words until those files are added on the tablet.
- Microphone input is available from the composer mic button.
- **Continuous/Tap to talk**, pause before answering, barge-in, and mic beep are in Settings → Microphone.

#### Pictures, clips, and local slideshow video

The **+** button opens:
- Attach a photo
- Take a photo
- Paste image
- Draw a picture (FLUX, 1024×1024)
- Picture library
- Animated clip from pictures (free)
- Create a picture (other models)
- Create a video

**Local slideshow video (new in 1.1.0):**
1. Type or say `make a video of ...`.
2. The app plans a three-scene storyboard with shot cues and narration lines.
3. It draws the scenes with the picture tools, then renders an 8-second 1024×1024 slideshow on the tablet.
4. A checkbox adds tablet TTS voice narration. The narration is encoded as AAC and muxed into the MP4. If the tablet has no AAC encoder, the video stays silent.
5. The result is labeled **Local slideshow video**. It is a slideshow made on the tablet, not true AI video.

**Pictures:**
- FLUX pictures go through Cloudflare when credentials are set, otherwise through the free no-key picture service. Paid image models are not used.
- Web tools and web pictures use HTTPS and the allowlist.

#### Attachments, memory, and data

- Attach photos, images, PDFs, and files from the **+** button. Pictures can be described by a vision model, or their text is read on the tablet with ML Kit when no vision model is available. PDFs are read by their text layer or OCR.
- Short-term and long-term memory can be turned off. Memory writes, removes, and clears ask for confirmation.
- **Deletion audit log** is under Settings. It shows every deletion with time, item, how it was confirmed, and the outcome.
- **Export this chat** saves `.txt` or `.md`.
- **Back up chats & settings** and **Restore from a backup** save or load a backup file.
- **Usage** shows tokens and cost. **About** shows the version.

#### MUI controls (accessibility)

- MUI is an optional accessibility service. It is off until you turn it on in Android Settings.
- When enabled, MUI can read the screen and tap or type in other apps after you ask.
- It asks before send, post, delete, or install actions.
- Password/PIN fields need a confirm tap. Card fields need another confirm tap.
- Key reads use an explicit **Reveal** step and are never auto-sent.

#### Ecosystem

- Under each reply: **Send to SourceBots** opens SourceBots' bot picker. **Send to Sevz** hands the reply to SEVZ.
- To send to a named bot, say or type: `send that to my bot Robert` (also "send it to Robert", "give this to my bot Robert", "pass that to Robert"). The app sends the last reply, or the words after a colon, to the named SourceBots bot. It needs SourceBots with send-by-name. Older SourceBots opens its picker.
- SourceBots bot list/delete works over `127.0.0.1:8097` when the SourceBots runtime token is pasted once.
- Settings → GitHub issue reporting saves an encrypted fine-grained PAT. Issue reports go to Source Hub Issues through a local outbox. Without a PAT or network they wait and retry.
- Shared message contracts are in `docs/ecosystem/schemas.json`.
- Known limit: `com.sourceai.permission.ECOSYSTEM_AUTH` is signature-level. It works only when apps share the release signing key. SEVZ's broker also lists `com.sourceai.greatsource`, not `com.unfiltered.chat`.

#### App lock and settings

- Default lock code is `0110`. Unlock lasts for the app process, so rotation, DeX, and Multi-Window do not ask again. Leaving the app for the set time locks it. Locking also ends the SourceBots session.
- **Settings** has a search field and separate pages with a Back button. Sections: Connection, Models, Replies & style, MUI controls & web, Sev's brain, Memory & privacy, Voices, Microphone, Appearance, Security, Pictures, Your data.
- **All settings on one page** opens the classic list with Save / Cancel.

#### Limits

- Deletes (chat, memory, model), memory writes/removes, key reads, APK installs, and picture generation ask for a fresh confirmation.
- Remote traffic uses HTTPS with the system certificate store. Plain HTTP is only for `127.0.0.1` and `localhost`.
- The preview WebView has file access, DOM storage, and network loads off, a strict CSP, and no JavaScript bridge.
- Release signing uses CI secrets. There is no local release keystore in the repo.
- The live voice transcript has no bundled ASR model.
- The on-device model needs a downloaded GGUF file and a supported CPU.

### 2.2 Manual build for Great Source AI

#### Requirements

- JDK 17
- Android SDK Platform 34
- NDK `26.3.11579264`
- CMake `3.22.1`
- Gradle wrapper 8.7 (included)

#### Step 1: Fast tests without native code

```sh
cd great-source-ai
./gradlew --no-daemon testDebugUnitTest -PnoNative
./gradlew --no-daemon lintDebug -PnoNative
```

`-PnoNative` skips the llama.cpp native build. Use it for fast Java tests and lint.

#### Step 2: Build debug

Full debug build with the on-device model library:

```sh
./gradlew --no-daemon assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

This builds `libgsllm.so` for `arm64-v8a` and needs the NDK and CMake. For a Java-only debug APK without the local model library:

```sh
./gradlew --no-daemon assembleDebug -PnoNative
```

Install on a connected tablet:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Note: do not use `-PbakeKeys` unless you really want keys from `OPENROUTER_API_KEY`, `CF_ACCOUNT_ID`, and `CF_API_TOKEN` baked into `BuildConfig`. Leave it off for normal builds.

#### Step 3: Build a signed release

```sh
export SIGNING_KEYSTORE=/absolute/path/to/shared-release.jks
export SIGNING_STORE_PASSWORD='...'
export SIGNING_KEY_ALIAS='...'
export SIGNING_KEY_PASSWORD='...'
./gradlew --no-daemon assembleRelease -Pabis=arm64-v8a
./gradlew --no-daemon bundleRelease -Pabis=arm64-v8a
```

Outputs:
- APK: `app/build/outputs/apk/release/app-release.apk`
- AAB: `app/build/outputs/bundle/release/app-release.aab`

Check the APK:

```sh
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
aapt dump badging app/build/outputs/apk/release/app-release.apk | head -3
```

The APK must show `arm64-v8a` and the shared certificate `74e8ddb4...0683`.

#### Step 4: What CI does

Workflow: `.github/workflows/build.yml` (name **Build signed APK**)

- Triggers on push to `main`, pull requests to `main`, and manual dispatch.
- Runs unit tests with `-PnoNative`.
- Decodes `SIGNING_KEYSTORE_B64`, builds signed release APK and AAB with `-Pabis=arm64-v8a`.
- Checks `arm64-v8a` and the certificate, uploads artifacts, and creates or updates release `v1.1.0` with `GreatSourceAI-v1.1.0.apk` and `.aab` on non-PR runs.
- Another optional workflow, `play.yml`, does nothing unless its Play service-account secret exists.
- Needed secrets: `SIGNING_KEYSTORE_B64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.

Version files to update before a new release: `app/build.gradle` (`versionName`, `versionCode`) and `app/src/main/java/com/unfiltered/chat/ReleaseInfo.java` (`VERSION`, `CODE`).

---

## 3. Source AI Reader

Repo: `source-reader-ai`  
Docs inside the repo: `README.md`, `docs/ARCHITECTURE.md`, `docs/release-signing.md`, `HARDWARE-TEST-CHECKLIST.md`

### 3.1 What Source AI Reader can do

Source AI Reader reads English text aloud with neural voices on the device. All reading features are unlocked. There are no accounts, prices, ads, trials, or required servers. It uses Kotlin and Jetpack Compose.

#### First launch and lock

- A fresh install opens on the lock screen. The default PIN is `0110`.
- New PINs must have 6 to 12 digits. The app stores the PIN with PBKDF2-HMAC-SHA256 and a per-install salt.
- Existing 4-digit installs can unlock with `0110`; then the app asks for a 6+ digit upgrade.
- After 5 wrong tries, the lock screen gives a 30-second lock. Later failures grow longer. The lockout survives restarts.
- When the tablet has an enrolled fingerprint or face and the auth library is present, the lock screen shows **USE BIOMETRICS**. Biometrics are also blocked during a PIN lockout.
- The lock keeps casual hands out. It does not encrypt the library.

#### Home

- Paste or write text in the box. Use **Paste**, **Paste & listen**, or **Listen now**.
- While listening, use pause, emphasis, slow, and soft controls on the text.
- **Open file / link** opens PDF, EPUB, DOCX, TXT, Markdown, or HTML files; pastes a web link; scans pages with the camera; or reads photos from the gallery.
- You can also share text or a file to the app from another app.
- Document details show what cleaning removed from the document.

#### Library and Research

- **Library** lists all documents stored on the tablet. Open a document, see its reading progress, listen to it, view the source link, and check the cleaning report.
- **Research** searches OpenAlex, Crossref, Semantic Scholar, arXiv, Europe PMC, and Wikipedia.
- Tap a result to queue it with its citation. **Listen now** starts it at once. You can turn on automatic play of the next queued item.
- Optional free keys for OpenAlex and another source raise shared limits in Settings.

#### Reader

- Play and pause. Skip sentences or chapters. Change speed from 0.25× to 4× without changing pitch. Set a sleep timer.
- Words highlight as they are read. Touch and hold text to:
  - correct who says a line,
  - change its delivery,
  - fix a pronunciation,
  - add a bookmark, highlight, or note,
  - or play from that point.
- **Cast** assigns voices to characters, footnotes, and headings. You can cast a MUI and KAY duet for a whole document. Manual corrections always win.
- **Marks** keeps bookmarks, highlights, notes, and saved clips.
- **Contents** shows chapters, lets you prepare a document for offline use, and exports audio as **M4A** or **WAV**.

#### Voices

- **Studio Eight** is bundled. It speaks offline from first launch.
- **MUI** and **KAY** are cloned signature narrators. Download them once. The pack downloads with progress, cancel, and delete, and is checked with SHA-256.
- Other English voices download on demand from their public release pages, each with its licence shown first.
- Filter voices by accent, timbre, pace, and range. Hear each voice before downloading.
- **Voice design** lets you describe a narrator in words, then fine-tune it with sliders.
- The app is English-only. There is no language selector.

#### Dictionary and Settings

- **Dictionary** teaches words, proper nouns, acronyms, and patterns. Rules apply everywhere or in one document.
- **Settings** covers pauses, cadence, breaths, loudness, text size and style, contrast, motion, storage, voice servers, notifications, and app lock.
- **Settings → Ecosystem** stores a fine-grained GitHub token encrypted with an Android Keystore key. It is masked and never logged. The app can send `IssueEvent` reports to Source Hub Issues. Reports never contain document text. Without a token or network, reports wait in a local outbox and retry after 1 minute, 5 minutes, 15 minutes, then 1 hour. One warning notification is shown per fingerprint.
- **Settings → Before you uninstall** reminds you to export a library backup. Uninstalling deletes your library, notes, saved audio, and downloaded voices.
- Home-screen widgets: paste, continue, playback, and shelf.
- Notification channels: `source_status`, `ecosystem_issues`, `playback`. Android 13+ asks once for notification permission; saying no does not block reading.

#### Optional servers

Nothing here is required.
- Add a **voice server** in Settings. It must offer `POST /v1/audio/speech` and `GET /v1/audio/voices`.
- Or run the included bridge in `server/` (needs Node.js 20+):

```sh
cd server
cp .env.example .env
node --env-file=.env index.mjs
```

- Add a **language model** with `/v1/chat/completions` only to point at leftover clutter. It cannot change a word of the text.
- Remote traffic must be HTTPS. Plain HTTP is allowed only for loopback (`127.0.0.1`, `localhost`, `::1`). LAN and public HTTP addresses are refused.

#### Privacy and limits

- No accounts, ads, analytics, or tracking. Documents, notes, audio cache, voice packs, and lock state stay on the tablet.
- Network use is optional: links, research, voice downloads, a server you add, or GitHub issue reports.
- A failed voice server or quota falls back to an offline voice and tells you why.
- The audio cache is 1 GB by default; least recently played sentences are removed first.
- Uninstalling erases the library. Export a library backup first.

### 3.2 Manual build for Source AI Reader

#### Requirements

- JDK 17
- Android SDK Platform 35
- build-tools 35.0.0
- Gradle wrapper 8.9 (included)
- Node.js 20+ for the optional bridge tests

#### Step 1: Run tests and lint

```sh
cd source-reader-ai
./gradlew --no-daemon testDebugUnitTest
node --test server/test/*.test.mjs
./gradlew --no-daemon lintDebug
```

To save a picture of every screen during the JVM tests:

```sh
SCREENSHOTS="$PWD/app/build/screenshots" ./gradlew --no-daemon testDebugUnitTest
```

#### Step 2: Build debug

```sh
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-universal-debug.apk`  
Per-ABI debug APKs may also be in the same folder.

Install on a connected tablet:

```sh
adb install -r app/build/outputs/apk/debug/app-universal-debug.apk
```

The first build downloads the speech runtime and the bundled Studio Eight voice pack. The pack is checked against a pinned SHA-256.

#### Step 3: Build signed release

Release signing is strict. Without all four values, `assembleRelease` fails.

```sh
export SIGNING_KEYSTORE=/absolute/path/to/shared-release.jks
export SIGNING_STORE_PASSWORD='...'
export SIGNING_KEY_ALIAS='...'
export SIGNING_KEY_PASSWORD='...'
./gradlew assembleRelease
```

Outputs in `app/build/outputs/apk/release/`:
- `app-arm64-v8a-release.apk` — most current tablets and phones
- `app-armeabi-v7a-release.apk` — older 32-bit devices
- `app-x86_64-release.apk` — emulators and Chromebooks
- `app-universal-release.apk` — any of them

Verify every APK:

```sh
for f in app/build/outputs/apk/release/*.apk; do
  apksigner verify --print-certs "$f" | grep -i "certificate SHA-256"
done
```

The digest must be `74e8ddb4...0683`.

#### Step 4: Version bump and release tag

Update all three places so they match:
- `app/build.gradle`: `versionName`, `versionCode`
- `app/src/main/java/ai/sourcereader/app/AppInfo.kt`: `VERSION_NAME`, `VERSION_CODE`

`VersionConsistencyTest` reads `app/build.gradle` and fails if they drift. Then:

```sh
git commit -am "Bump version to X.Y.Z"
git tag vX.Y.Z
git push origin main vX.Y.Z
```

#### Step 5: What CI does

Workflow: `.github/workflows/android.yml` (name **Android**)

- Push to `main`, PRs, and manual dispatch run `build-test`: unit/interface tests with screenshots, Node voice bridge tests, `lintDebug`, `assembleDebug`, and upload the debug APK plus screenshots/test report.
- A tag `v*` or manual dispatch also checks signing secrets. With all secrets present, `release-build` runs `assembleRelease`, verifies the shared certificate, and uploads all release APKs.
- A tag `v*` then runs `release`, which publishes plain downloads named `source-ai-reader.apk` (arm64) and `source-ai-reader-universal.apk`.
- Needed secrets: `SIGNING_KEYSTORE_B64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.

#### Step 6: Termux note (optional, untested)

Google ships Android build tools for desktop CPUs only. On an ARM tablet you need an ARM build of `aapt2` and SDK Platform 35 installed.

```sh
pkg install git openjdk-17 aapt2
export ANDROID_HOME="$HOME/android-sdk"
./gradlew assembleRelease -Pandroid.aapt2FromMavenOverride="$PREFIX/bin/aapt2"
```

This route is not tested here. The GitHub Actions artifact is the reliable way to get the app without a computer.

---

## 4. Source Bots

Repo: `sourcebots`  
Docs inside the repo: `README.md`, `docs/SOURCE-BOTS-PLAN.md`, `HARDWARE-TEST-CHECKLIST.md`

### 4.1 What Source Bots can do

Source Bots is a personal app where you create bots. Each bot has its own look, instructions, chat, tasks, and tools. It uses Java and Android views.

#### Lock and first start

- The app starts on the `0110` pad. Failed tries and lockout deadlines are saved and survive restart.
- Fingerprint or face unlock can also be used if the tablet has it. It sits beside the code.
- **More → Lock now** locks the app.
- The Helper bubble hides while the app is locked.

#### Create and chat with bots

1. Open **Your bots**.
2. Tap the create card to make a new bot. Give it a name, look, instructions, model, voice, and memory.
3. Tap a bot card to chat. Tap **Edit** on its card to change its name, picture, color, or card style.
4. Use text or the microphone button. Typed chats stream replies as they arrive.
5. Attach files or photos with the paperclip next to the microphone. Pictures can be described or read. PDFs use their text layer; scanned or encrypted PDFs are reported plainly.
6. Share text from another app into Source Bots. After the lock it waits as a draft in a bot you pick. Nothing sends until you tap **SEND**.
7. Share a file, invoice, or clip out to another app.

#### Brains and voice

- The Source Cloud bridge works on first install with no key paste.
- You can also use free online models, the tablet brain on loopback, or tablet-only mode.
- Paid models run only if you allow them. Labels show which route is active.
- **Open dialogue** (phone button next to the microphone) starts a live spoken call with a bot. It keeps going in other apps, you can talk over it, and it never runs actions.
- Spoken replies use Source Voice on `127.0.0.1:8096` (Kokoro-82M) first, then Android TextToSpeech as fallback. You can pick voice, pitch, and speed.
- The **Brain** pill switches the brain with one tap. Long-press for brain settings.

#### Autonomy

- When you give a bot a task or goal, it plans and runs normal steps in apps and accounts you allowed without asking for every step.
- Safe steps run without a prompt: email, post, API connections, local records, reminders, research, and normal Hands tasks in allowed apps.
- It **always asks first** for `BUY`, `DELETE`, `ITEM_REMOVE`, and Hands money or delete tasks. Payments name the amount, merchant or recipient, and source. Hands money and delete tasks also need the app lock code again.
- Every step is written to a plain text log under **More → Activity log**. Secrets and message bodies stay out of the log.
- **Stop:**
  - the red **STOP** bar in the app,
  - **Stop** on the ongoing notification,
  - or the STOP button on the Hands overlay.
  - Stop works between steps and closes an open confirmation.
- App code changes, Play uploads, installs, Termux commands, and secret hand-over keep their own review screens.
- Scheduled jobs do not use autonomous mode.

#### Hands (screen control)

- Hands lets a bot read the screen and tap, type, scroll, or open an allowed app through Android accessibility.
- You turn the accessibility service on yourself in Android Settings.
- It reads accessibility text only, never pictures.
- It never works in Settings, installers, banking, payment, or wallet apps, and never types passwords.
- Normal Hands tasks in allowed apps start without the old "Let bot use the tablet?" prompt.
- Money and delete tasks ask first and need the lock code.

#### Tasks, business records, and tools

- **Your bots**: cards for each bot, create card, status (Ready/Working, open tasks, messages), Edit, Delete (two-step confirmation with lock code). Also lists bots made through the local runtime API.
- **Business** tab: customers, stock, orders, invoices, reminders, and money records kept on the tablet. You can create PDF invoices saved to `Download/SourceBots` and open or share them.
- **Tasks** tab: task lists per bot or all bots, filters, status changes, reminders, and notifications. Tapping a task notification opens Source Bots (lock first).
- **Schedules:** run a bot at times you pick, including after a reboot. Scheduled jobs cannot run money, delete, install, Hands, or app-build steps by themselves. Email, Post, and Do can run alone.
- **Recurring payments with a PIN:** More → Payments. One merchant per rule, weekly or monthly. Every payment shows amount, merchant, and source and asks for the payment PIN before it runs. A 2FA step from the merchant also waits for you. This is not a certified payment system.
- **Email:** SMTP/IMAP after you save a connection. Inbox and write; you confirm Send.
- **SMS and chat drafts:** drafts a message in another app (`smsto:`, `mailto:`, `https://wa.me`). You send it in that app.
- **Calendar:** opens your Calendar app with a new event filled in; you tap Save there.
- **Google Drive:** list files, download a copy to `Download/SourceBots`, and upload after you confirm.
- **Files:** pick a file with Android's file picker for uploads, clips, or other tools.
- **Picture → video clip:** More → Picture → video clip makes an 8-second zoom-and-pan clip from 1 to 3 photos on the tablet. It is not generated video.
- **Photos:** take a photo for a bot or pick one. A vision model can describe it or read its text. This does not work through the Helper bubble or Hands.
- **Web:** More → Web search, Web pictures (safe search), and Browser. The in-app browser is HTTPS only, with no file access and no saved passwords. Safe search is on. Online access can be turned off in Settings.
- **Weather, maps, dial, contacts:** a named place opens the map; weather uses wttr.in; dial opens the Phone app with the number filled in (no call is placed); contact lookup opens the Contacts picker.
- **Translation, clipboard, print, research notes:** through the bot's brain or Android tools. Helper and Hands never translate password or money screens and never use secrets or payment text.
- **Picture and video generation:** through an online Picture or Video connection you add and approve. The card stays until you confirm.
- **Notifications from other apps:** optional NotificationListenerService. You turn it on in Settings. One-time codes, password apps, and banking/payment/wallet apps are refused.
- **Floating windows:** replies, references, pictures, and pages in movable in-app windows. Drag the title bar, resize from the corner, double-tap to fill. They hide when the app locks.
- **Helper bubble:** over other apps, reads the text on the screen aloud. It refuses password fields, secure windows, banking/payment/wallet apps, and money or secret screens. It never reads pictures.
- **Home-screen widget, Quick Settings tile, assistant button:** open Source Bots (lock first). This is not a wake word from sleep.
- **Bot runtime API:** bound to `127.0.0.1:8097` with a Bearer token. Local apps can create bots, send prompts, read transcripts, and schedule wakes. Loopback only; delete needs `confirmed=true`.
- **Sister apps:** Great Source AI can send to a named bot (`send that to my bot Robert`). Source Hub and SEVZ can hand work in after the app lock. Non-matching apps are refused.

#### More menu (main list)

Web search, Web pictures (safe search), Browser, Search all bots, Email, Post, Buy, Delete, Do, Schedules, Activity log, Connections, Change or create apps (GitHub), GitHub & Play Store setup, Hands, Updates, GSAI and Sevz knowledge, Google Drive, Gmail, Termux, Picture → video clip, Today's report, Permissions, Floating windows, Helper bubble, Secure hand-over, Payments, Rundown, Bot runtime panel, Research notes, Print, Weather, Look up a contact, Clipboard to this bot, Notifications from other apps, Lock now, What works and what's not yet, About Source Bots.

- **Connections:** how Source Bots sends email, posts, buys, deletes, or calls an API. Secrets are encrypted with Android Keystore. The brain sees names, not passwords or URLs.
- **Secure hand-over:** logins and cards are encrypted on the tablet. Bots see placeholders like `{{login:netflix}}` or `{{card:name}}`. Card security codes are never saved. Copying a password or card number asks for the lock code first. The sensitive clipboard clears after 45 seconds.
- **Rundown:** More → Rundown lists what was logged today and reads it aloud entry by entry with Play, Pause, Previous, Next, Stop. It reads only real log entries. An empty day says nothing was logged today.
- **What works:** More → What works lists Built, Doable later, and Declined features with the Android tool for each one.
- **GitHub work:** add a fine-grained PAT in the app. Changes commit to a `bots/<task-id>` work branch and open a pull request. The build runs on GitHub Actions, not on the tablet. Revert also uses a work branch and pull request. A direct change to `main` needs an explicit target and confirmation. Build failure logs hide tokens.
- **Updates:** More → Updates checks and installs updates. The app checks the package and signing key; you tap Install, then Android asks again. Nothing installs by itself.
- **Termux:** More → Termux runs one command after you confirm, such as starting or stopping the tablet brain.

#### Declined items and limits

Source Bots refuses these by design:
- Turning a permission on by itself (it only opens the Android Settings page).
- Reading password fields, protected system windows, banking/payment/wallet apps or screens, or OCR through Helper/Hands.
- Showing a saved password or card number to a bot or writing it to a log.
- Saving a card security code or one-time code.
- Installing anything by itself.
- Paying without a payment rule; answering 2FA codes for you.
- Scheduled jobs that buy, delete, install, use Hands, or build apps by themselves.
- Building apps on the tablet.
- A wake word from sleep; device owner or administrator; root; reading other apps' private files; reading the SMS inbox or call log; background location; changing secure system settings; reading one-time codes from notifications or password managers; team accounts; bypassing the app lock.

### 4.2 Manual build for Source Bots

#### Requirements

- JDK 17
- Android SDK Platform 35
- build-tools 35.0.0
- Android platform-tools for `adb`
- Gradle wrapper 8.9 (included)
- No NDK or CMake needed (CI checks for native config and skips it)

#### Step 1: Run the JVM tests

```sh
cd sourcebots
bash tests/run.sh
```

This compiles and runs the pure-Java test suites with `javac`/`java`. It needs no Android SDK. If `tests/libs/json-20240303.jar` is missing, the script downloads it.

#### Step 2: Build debug

```sh
./gradlew --no-daemon assembleDebug
./gradlew --no-daemon lintDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

Install on a connected tablet:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

#### Step 3: Build signed release

```sh
export SIGNING_KEYSTORE=/absolute/path/to/shared-release.jks
export SIGNING_STORE_PASSWORD='...'
export SIGNING_KEY_ALIAS='...'
export SIGNING_KEY_PASSWORD='...'
./gradlew --no-daemon assembleRelease bundleRelease
```

Outputs:
- APK: `app/build/outputs/apk/release/app-release.apk`
- AAB: `app/build/outputs/bundle/release/app-release.aab`

Without the four values (or a root `signing.properties`), the release build fails with a clear message. There is no unsigned or debug-key fallback.

Check the APK:

```sh
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
aapt dump badging app/build/outputs/apk/release/app-release.apk | head -3
```

The signer SHA-256 must be `74e8ddb4...0683`.

#### Step 4: What CI does

Workflows:
- `.github/workflows/ci.yml` (name **CI**): on push to `main` and PRs. Builds debug, runs `tests/run.sh`, and runs `lintDebug`.
- `.github/workflows/build.yml` (name **Build signed APK**): on push to `main` and manual dispatch. Runs `tests/run.sh`, decodes the keystore, builds `assembleRelease bundleRelease`, checks and names the APK/AAB, uploads artifacts, and creates or updates release `v0.9.0` with `SourceBots-v0.9.0.apk` and `.aab`.
- `.github/workflows/play.yml`: optional Play upload. It does nothing unless its service-account secret exists.
- Needed release secrets: `SIGNING_KEYSTORE_B64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.

Version files to update before a new release:
- `app/build.gradle`: `versionName`, `versionCode`
- `app/src/main/java/com/sourcebots/app/AppVersion.java`: `NAME`, `CODE`
- `app/src/main/java/com/sourcebots/app/FeatureList.java`: `VERSION` (keep equal to `AppVersion.NAME`)

---

## 5. Common problems and checks

| Problem | Cause and fix |
|---|---|
| `Release signing secrets are missing` | Set `SIGNING_KEYSTORE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, and `SIGNING_KEY_PASSWORD` (or `signing.properties` for Great Source AI / Source Bots). |
| GitHub Actions fails at "Decode release keystore" | Add `SIGNING_KEYSTORE_B64` and the other three signing secrets under repo **Settings → Secrets and variables → Actions**. |
| Hub: `gradle: command not found` | Source Hub has no wrapper. Install Gradle 8.9, or run CI. |
| Hub build has no ASR engine | Run `bash scripts/fetch-asr-model.sh --aar-only` first. |
| Great Source AI native build fails | Install NDK `26.3.11579264` and CMake `3.22.1`. For fast Java-only tests or lint, add `-PnoNative`. |
| Android refuses to install an update | The APK key differs from the installed key. Use the shared release key for release updates, or uninstall the old app (this deletes its data). |
| Reader build cannot find Platform 35 | Install `platforms;android-35` and `build-tools;35.0.0`. |
| Maven download fails with HTTP 429 | Transient rate limit. Wait and run the build again. |
| Reader APK says "not compatible" | Use `source-ai-reader-universal.apk`. |

### Last observed local checks in this workspace

These checks ran when the functional fixes were built and pushed:
- Source Hub: 91 JVM tests passed, debug APK built, 0 `assets/asr/` entries in the APK.
- Great Source AI: 208 JVM tests passed, debug APK built with `-PnoNative`.
- Source AI Reader: 123 tests passed (3 skipped), debug APK built, version consistency test passed.
- Source Bots: `bash tests/run.sh` exited 0, Gradle `testDebugUnitTest assembleDebug` passed.
- Release guards were tested without signing values for Hub, GSAI, Bots, and Music; each failed with the missing-secrets message.
- All four release builds were run again by GitHub Actions and published with the shared certificate `74e8ddb4...0683`.

### Not verified yet

- Touch, voice, call, camera, accessibility, biometric, and tablet layout behavior on physical tablets.
- Source Hub offline voice model download on a real network and device.
- Great Source AI local slideshow narration with a real tablet TTS voice, and the on-device GGUF model on a supported tablet.
- Reader biometric unlock and voice pack downloads on a real device.
- Source Bots Hands, schedules after reboot, and payment confirmations on a real device.

Use each app's `HARDWARE-TEST-CHECKLIST.md` on the Galaxy Tab A9+ 5G and Galaxy Tab S11 before signing off a release.
