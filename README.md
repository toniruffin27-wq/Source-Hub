# Source Hub 2.3.0

Source Hub is the personal Android hub for Kate's Source app family. It is separate from Great Source AI.
The app uses a matte gold band with champagne and light peach pages, dark text, rounded gold buttons and
fine-line sacred geometry.

- **Package:** `com.source.hub`
- **Version:** 2.3.0, version code 29
- **Android:** 8.0 or newer (API 26), compile and target API 34
- **CPU:** 64-bit ARM (`arm64-v8a`)
- **Lock code:** `0110`
- **Language:** Java + Android views. Zero spend by default. No ads or tracking.

Status: all 87 JVM tests pass, the Node checks pass (16 action checks and 86 platform controls), the debug APK
builds, and lint passes with 0 errors and 141 warnings. **UNTESTED on physical tablets.** Use
[HARDWARE-TEST-CHECKLIST.md](HARDWARE-TEST-CHECKLIST.md) before calling a release finished.

The full screen-by-screen guide is in [MANUAL.md](MANUAL.md). It covers the classic native screens and
the legacy **Web desk** behind the button of that name.

The shared manual for the four Source apps is [SOURCE-APPS-MANUAL.md](SOURCE-APPS-MANUAL.md). It covers what
each app can do and how to build, test, sign, and install each app by hand. A PDF copy is attached to the
[latest release](../../releases/latest).

## What it does

The native app has these main pages:

| Page | What it does |
|---|---|
| Chat & Live Call | Chat with Eve, SEVZ, SourceBots or Great Source AI. Attach files and pictures, use the live call bar, mute, switch bots, keep call audio in the background, and reopen saved chats. Copy or share any message, long-press text to select it, copy or export the full chat, find words in the chat, and use free Plan Mode (`/plan`) to get a plan before any tool runs. |
| Reasoning Brain & App Creator | Pick Auto, Cloud, Ollama or On-Device routing. Cloud providers are OpenRouter, OpenAI, Anthropic and Gemini with keys in the encrypted vault. Discover the Termux Ollama server, toggle reasoning trace, Think, DeepSearch and Always-On Cloud, create a new Android app from scratch through GitHub, and install the latest built APK. |
| Ecosystem Hub | Manage every repo in `toniruffin27-wq`: refresh the list, AI edit a file on a `bots/<task-id>` work branch with a pull request, upgrade CI, self-heal a repo, install the latest release APK, and launch installed sister apps. |
| Cloud Services | Shows honest status for six cloud extensions, saves HTTPS endpoint URLs and optional bearer tokens, tests the shared Cloudflare Bridge health, and stores webhook, Linux VM and telephony endpoints. |
| Browser & Takeover | Opens a built-in browser for public HTTPS pages. Private and local addresses are blocked. |
| Multi-Agent & Code | Runs a small parallel worker fleet and shows each result. |
| Connectors & MCP | Lists tools from an HTTPS MCP JSON-RPC 2.0 server. |
| Interactive Pages | Builds a self-contained HTML report and saves it for preview. |
| Skills & Routines | Shows installed skills, active routines and the web watcher. |
| Calls, Mail & X | Stores Do Not Call entries and opens system screens for approved calls, mail, alarms and calendar. It does not place a call or send mail by itself. |
| Cart & Travel | Groups saved cart items by store and keeps travel details. |
| Memory & Vault | Keeps long-term memory and chat history, and stores secrets in an AES-256-GCM vault backed by the Android keystore. |
| Settings & 3-Checks | Language, voice catalog, cloned voices, Studio and Google cloud voice keys, notification permission, app lock, and built-in health checks. |
| Issue & Health | Polls GitHub Issues labelled `issue-event` from the five apps, validates and de-duplicates each event, posts a notification for new events, and lets you move an event through triage states or open it on GitHub. |

The classic native screens in [MANUAL.md](MANUAL.md) also include Eve with the local tablet model, tasks,
files, GitHub read/write/actions, web search and fetch, meeting notes, device shortcuts, memory, research,
multi-step jobs, talk modes and build dispatch.

### Brains and voice

- Eve can use the model already running in Termux at `http://127.0.0.1:11434/api/chat` (default model
  `tinyllama`). A saved HTTPS API URL can be tried second when the tablet model does not answer.
- The newer pages route through Auto, Cloud, Ollama or On-Device. A Source Cloud bridge is baked in, so
  chat works with no key to paste. Paid providers run only when you save a key and pick them.
- The voice library uses on-device sherpa-onnx voices, Android text-to-speech, and optional cloud or cloned
  voices. A clone needs a saved ElevenLabs key or a local Termux cloning server. If synthesis returns no
  audio, the app says so.
- Speech is turn-based. The app does not claim a full-duplex phone call when the transport is not connected.

### Ecosystem role

Source Hub is the center for the shared Source schemas in
[docs/ecosystem/schemas.json](docs/ecosystem/schemas.json): `IdeaBrief`, `BotPlan`, `BuildPacket`,
`GitHubRun`, `BuildReport` and `IssueEvent`. Every producer validates before sending and every consumer
validates before accepting. Secrets, emails, bearer tokens and GitHub tokens are redacted from issue text.

Other apps send work in through `com.sourceai.action.ECOSYSTEM_EVENT` and
`com.sourceai.action.ECOSYSTEM_HANDOFF`. The shared signature permission keeps other apps out.

GitHub features use a fine-grained PAT saved in the encrypted vault under the label **GitHub**. The token stays
encrypted in app-private storage, is masked in the UI, and is never written to a URL or log.

## Approval and safety rules

The classic approval windows ask **Allow once**, **Always allow** or **Deny** before mail, dial, alarm,
calendar, contacts, file delete, GitHub writes, workflow dispatch and installs. Always allow is stored in the
app's Android keystore. Deny does nothing. The app does not invent a yes.

- Every GitHub change goes to a work branch such as `bots/<task-id>` or `overhaul/<id>` with a pull request.
  A direct change to `main` needs an explicit target and confirmation.
- Code changes, releases, installs, Termux commands and secret hand-over keep their review screens.
- Payments and hard-to-undo deletes belong to Source Bots; Source Hub only opens the GitHub or system screen
  you approved.
- A status line reports success only after an HTTP code, saved file or system app that opened. A model sentence
  does not count as proof.

## Free copy and Plan Mode

Source Hub has local, zero-cost text tools modeled on the free Grok Build chat workflow:

- Every message has **Copy** and **Share** buttons.
- Long-press text in chat or on any information card to select and copy it.
- The **•••** chat menu has **Copy full conversation**, **Copy last reply**, **Share full conversation**, **Find in conversation**, and **Plan Mode**.
- Slash commands: `/copy`, `/copy 2`, `/export`, `/find words`, `/plan`, `/plan task`, and `/help`.
- **Plan Mode** only asks the model for a plan. It does not run tools, edit files, send messages, buy anything, or change settings until you turn it off. A bar in the chat shows when Plan Mode is on.

## Install on Android

The build produces a debug APK at `app/build/outputs/apk/debug/app-debug.apk` (about 53 MB). It is signed with
the Android debug key and contains the `arm64-v8a` native libraries and offline ASR model.

1. Copy `Source-Hub-2.3.0-debug.apk` to the tablet.
2. Allow "Install unknown apps" for your file manager.
3. Tap the APK and install it.
4. Open Source Hub and enter `0110`.

The debug APK is for direct install only. It is not a Play Store build and has not been checked on a real
tablet yet.

## Build and test

Needs JDK 17, Android SDK Platform 34 and build-tools 34.0.0, and Gradle 8.9. The repo has no Gradle wrapper;
CI installs Gradle 8.9.

```sh
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
gradle --no-daemon testDebugUnitTest assembleDebug lintDebug
node tools/check-actions.mjs
node tools/check-platform.mjs
```

The APK ships the sherpa-onnx engine only. CI runs `scripts/fetch-asr-model.sh --aar-only` to fetch the
engine AAR with a pinned SHA-256 check. The streaming Zipformer voice model is not in the APK: download it
once in Settings → Offline Speech & Diagnostics (about 70 MB, SHA-256 pinned, progress notification).
Until then, voice input uses the system speech dialog.

Release builds require all four signing values (`SIGNING_KEYSTORE`, `SIGNING_STORE_PASSWORD`,
`SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`). There is no debug-key fallback: a release build fails with
a clear message when the values are missing. CI decodes `SIGNING_KEYSTORE_B64` and fails if it is missing.

## Privacy and permissions

- All remote traffic uses HTTPS. Plain HTTP is allowed only for `127.0.0.1` and `localhost` for the Termux
  model, cloning server and local tests.
- Secrets, provider keys and the GitHub token are stored in the AES-256-GCM vault or app-private storage.
  The app never logs secrets and never puts them in chat or issue reports.
- Android permissions are requested when a feature needs them: microphone for voice, camera for scan/photo,
  notifications, call permission only when you place a call, location only when you tap Location, and
  install permission for an APK update.
- See [legal/PRIVACY_POLICY.md](legal/PRIVACY_POLICY.md) and
  [legal/THIRD_PARTY_TERMS.md](legal/THIRD_PARTY_TERMS.md).

## Limits

- It does not compile an arbitrary app on the tablet. Build dispatch asks GitHub to compile a one-screen app
  from your title, text and one optional HTTPS button.
- It does not send email, place phone calls, or sit inside Zoom, Meet or Teams.
- It does not change Termux, install Source Music, track location in the background, or fake connected
  accounts.
- The cloud computer is the GitHub Action `cloud.yml`, not the tablet.
- Voice cloning needs a key or a local cloning server. Cloud models and GitHub features need the matching
  saved key or PAT.

## Docs

- [MANUAL.md](MANUAL.md) — full user manual
- [HARDWARE-TEST-CHECKLIST.md](HARDWARE-TEST-CHECKLIST.md) — manual test list
- [docs/ecosystem/schemas.json](docs/ecosystem/schemas.json) — shared ecosystem schemas
- [LICENSE](LICENSE) — personal-use license
- [legal/PRIVACY_POLICY.md](legal/PRIVACY_POLICY.md) — privacy policy
- [legal/THIRD_PARTY_TERMS.md](legal/THIRD_PARTY_TERMS.md) — third-party terms
