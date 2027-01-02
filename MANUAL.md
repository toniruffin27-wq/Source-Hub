# Source Hub manual

This is the manual for the native Source Hub build. It lists only what the app actually does. If a button is not named here, it is not in this build.

## Install

1. Download `SourceHub.apk`.
2. On the tablet, allow install from the browser or file app if Android asks.
3. Open Source Hub. The first screen is a lock. The code is `0110`.
4. Android will ask for the microphone. Allow it if you want Listen and Notes. Location is asked only when you tap Location.

The icon opens the native screens, not the old page. The old page is still there behind the button named **Web desk**.

## What you see

A thin matte gold band sits at the top. The pages are champagne and light peach with dark text. Buttons are rounded and gold. Dark panels use deep matte peach. This is the look only. Source Hub is not the Great Source AI app.

The line under the title shows elapsed time and byte counts while a real request is running, then the result. A result is real only when that line shows an HTTP code, a saved file, or the system app that opened. The app does not mark work done by itself.

## Copy text and Plan Mode

- Tap **Copy** or **Share** under any chat message.
- Long-press text in chat or on any information card to select and copy it.
- Tap **•••** in the chat top bar for **Copy full conversation**, **Copy last reply**, **Share full conversation**, **Find in conversation**, and **Plan Mode**.
- In the message box, type `/copy`, `/copy 2`, `/export`, `/find words`, `/plan`, `/plan task`, or `/help`.
- **Plan Mode** asks the model for a plan only. It does not run tools or change anything. A bar in the chat shows when it is on; tap **Turn off** or type `/plan off` to leave it.

## Eve

Eve sends your text to the model already running on this tablet at `http://127.0.0.1:11434/api/chat`. Termux and the model are not changed by this app. The default model name is `tinyllama`. Change it in Settings if you pulled a different model, then tap **Save settings**.

- **Send** asks that model. The reply is spoken with the tablet's text-to-speech.
- **Listen** uses the tablet speech recognizer and puts the words in the box. It does not send them unless Hands-free is checked.
- **Stop** stops listening and stops speaking.
- **Search** sends the box text to the DuckDuckGo instant-answer API and opens a window. Close dismisses it. If a picture URL comes back and the bytes decode, the picture is in that window. If DuckDuckGo has no answer, the window says so.
- **Queue** stores the box text as a tablet-model task and starts the queue.
- **Hands-free** listens again after you send by voice. This is turn by turn. It is not full-duplex. The mic can hear the speaker.

You can also type these and tap Send:

- `search ...` or `look up ...`
- `browse https://...` or `open https://...`
- `fetch https://...`
- `dial` or `call` plus a number
- `remember ...` and `forget`
- `report`
- `queue ...`
- `repos`
- `install source hub`, `install sevz`, `install sourcebots`, `install great source`

Eve, Ara, Rex, Sal, Leo, and Gork change the name and the instruction sent to the model. They are not cloned voices. **Apply persona cadence** writes a speech rate and pitch for the selected name into Settings and saves those numbers. You can still type different numbers and tap **Save settings**. **List voices** shows the voices installed on the tablet. Picking one saves it.

If the tablet model does not answer and you saved an `https://` API URL, that URL is tried second. The status line says which one answered.

## Approval windows

Mail, dial, alarm, calendar, contacts, deleting a file, GitHub writes, workflow dispatch, and installs open a window:

- **Allow once**
- **Always allow**
- **Deny**

Always allow is stored in the Android keystore under this app. Deny does nothing. The app does not invent a yes.

## Tasks

Kinds are Note, Web GET, GitHub GET, and Tablet model.

- **Add task** stores it in `tasks.json` on the tablet.
- **Run queue** runs queued tasks one at a time. A notification titled **Source Hub queue** stays up while that work runs, including after you leave the app. Force-stopping Source Hub stops it.
- **Resume unfinished** puts a task that was left `running` or `paused` back to queued and runs it.
- **Write report** writes `report-YYYY-MM-DD.txt` from memory and the task list. It does not email itself.

A task is `done` only after the HTTP call or file write succeeds. Otherwise it is `stuck` and the result text is the error.

## Files

The hub folder is private to Source Hub. **Refresh** lists names and sizes. The filter box hides names that do not match. **Open**, **Save**, and **Delete** use the file name box. **Test files** writes `check.txt`, reads it back, and deletes it, then shows those three results.

## GitHub

Save a token in Settings first. The token is not shown again.

- **List repos** calls GitHub `/user/repos` and prints the names and the HTTP code.
- **Load file** reads `toniruffin27-wq/<repo>/<path>`.
- **Save file** writes that file after approval. Load it first when the file already exists so the saved copy has the current sha.
- **Dispatch workflow** asks GitHub to run that workflow file on `main` after approval. HTTP 204 means GitHub accepted the request. It does not mean the run finished.
- **Refresh run** reads the latest run status and the run URL.
- **Dispatch cloud.yml** does that for Source Hub's cloud workflow.

Repos this screen can write are the ones under `toniruffin27-wq`, including sevz, sourcebots, great-source-ai, source-music, and Source-Hub. A failed token or a GitHub error is shown. It is not reported as a success.

## Web

- **Open** opens an `https://` address in the in-app browser. Private and local addresses are blocked. `127.0.0.1` is blocked here on purpose. The tablet model is the only local exception, and it is not a browser page.
- **Fetch** downloads the address and shows the HTTP code, the size, and the start of the text.
- **Search web** is the same DuckDuckGo window as Eve's Search.

## Notes

- **Start notes** keeps listening and appends the words to `meeting-notes.txt`.
- **Stop notes** stops the microphone.
- **Summarize notes** sends the saved notes to the tablet model and opens the reply. The model is told not to add events that are not in the notes. If the model is down, you get the error.
- **Share notes** opens the tablet share sheet.

This does not join Zoom, Meet, or Teams.

## Device

These open a system screen or a real download. They do not complete the outside action for you.

- **Dial** opens the phone app with the number filled. It does not place the call.
- **Mail** opens the email app. It does not send the message.
- **Alarm** opens the clock app.
- **Calendar** opens a new event with your title.
- **Share** opens the share sheet.
- **Location** shows the last coarse network location, or says there isn't one.
- **Tailscale** opens Tailscale if that app is installed. Otherwise it says not installed.
- **Install voices** opens the system voice-data installer.
- **Add contact** opens contacts with the name you typed. The contact is not saved until you save it there.
- **Install Source Hub** downloads `download/SourceHub.apk` from this GitHub repo. If the bytes are an APK, the Android installer opens. You still confirm the install. If the download is not an APK, the link opens in the browser instead.
- **Install SEVZ**, **Install SourceBots**, and **Install Great Source AI** download the Drive file ids already stored in Source Hub. Same rule: an APK opens the installer; anything else opens in the browser. Drive often returns a warning page instead of the file.
- **Source Music** has no install file in this app. There is no button for it.
- **Web desk** opens the previous Source Hub page. That page still talks to the same tablet bridge: speech, files, vault, GitHub, browser, mail, alarm, contacts, share, location, and the tablet model. Use the native pages for the work listed in this manual.

## Settings

- Model name, speech rate, and pitch.
- Optional `https://` API URL and key, used only if the tablet model does not answer.
- GitHub token.
- **Save settings**
- **Clear saved approvals** deletes Always allow for mail, dial, installs, GitHub writes, and the other approval windows. It does not delete the GitHub token.
- **List voices**
- **List tablet models** calls `http://127.0.0.1:11434/api/tags`.
- **Test tablet model** sends one short request and shows the HTTP code, the byte count, the time, and the text or the error.

## What this build does not do

- It does not clone a voice without an ElevenLabs key or a local Termux cloning server. If synthesis returns no audio, it says so.
- It does not keep a full-duplex call with overlap the way a phone call does.
- It does not place phone calls, send email, or sit inside Zoom, Meet, or Teams.
- It does not contain fake connector accounts. There is no list of thirty connected apps.
- It does not pretend to be Grok or Max. Eve can ask the local model, search DuckDuckGo's instant answer, fetch an https page, and run the jobs above.
- It does not change Termux.
- It does not install Source Music.
- The cloud computer is the GitHub Action `cloud.yml`. Dispatch starts it. Refresh run shows its status. The tablet is not that computer.

## A normal test on the tablet

1. Open the app and enter `0110`.
2. Settings, **Test tablet model**. You want an HTTP code in the 200s and a short reply. If it says the model failed, start the model you already installed in Termux and try again.
3. Files, **Test files**. The line should include `saved`, `read ok`, and `removed`.
4. Eve, type `search saturn` and tap Search. The window should be a DuckDuckGo result or a clear no-answer line, with Close.
5. Do not trust a sentence from the model that says it sent mail or edited a repo. Trust the status line and the GitHub or system screen.


## Memory

The Memory page is a text window for notes you want kept.

- **Save memory** writes `memory.txt` on the tablet.
- **Reload memory** reads that file again and counts the stored conversation turns.
- **Forget memory** clears `memory.txt` after you allow it. It does not delete the conversation.
- Eve's **Remember** button appends the message box to `memory.txt`.
- `remember ...` and `forget` in the message box do the same.
- The full conversation is stored in `chat.json`, up to the last 200 turns, and it is loaded again when you reopen the app. The model is sent the saved memory plus the last 16 turns, with each turn cut to 500 characters. TinyLlama cannot take the whole history in one request. The conversation window still shows the saved log.

## Research and pictures

Eve and Web both have a search bar.

- **Search** asks DuckDuckGo's instant-answer API. The result opens in a window and is also written in the Web result window. If a picture comes back and the bytes decode, it is shown in that window and in the Picture area on the Web page.
- **Research** does that search and, when DuckDuckGo returns an https page, fetches that page and adds the HTTP code plus the start of the page text. It does not browse the whole web like a research agent, and it does not invent sources.
- **Fetch** and **Open** are unchanged. Open is the in-app browser. Fetch shows the response this app received.

## Multi-step work

On Tasks, the steps window takes one real job per line:

- `note: text`
- `http: https://...`
- `github: /repos/toniruffin27-wq/Source-Hub`
- `model: prompt`
- `search: words`

**Queue steps** stores the lines that match and starts the queue. A line that does not match is skipped and counted. The result window shows status, milliseconds, and bytes. A search task is done only after DuckDuckGo answers. It stores the text, not a picture.

## Mail

Mail is on the Device page. The address, subject, and message window are filled, then **Mail** opens the email app after approval. Source Hub does not send the message itself.

## Build

Build does not compile on the tablet. There is no Android SDK on the device.

**Dispatch build** sends the app name, package, title, screen text, and optional https button to GitHub's `build-app.yml` workflow. GitHub generates a one-screen app and compiles it. HTTP 204 means GitHub accepted the request. **Refresh build** reads the run. The download address is shown after the run says success:

`https://github.com/toniruffin27-wq/Source-Hub/raw/main/download/built-<AppName>.apk`

This is not a way to build any app you describe. It builds one screen with your title, your text, and one optional https button. The name cannot be SourceHub. Editing an existing repository and running that repository's own workflow is still the GitHub page: load file, save file, dispatch workflow, refresh run.

## What this build still does not do

- It does not compile an arbitrary app on the tablet.
- It does not turn a paragraph into a finished multi-screen product.
- It does not send email by itself.
- It does not place phone calls.


## Talk

Talk is the tablet speech recognizer and the tablet text-to-speech voice. It is not a full-duplex speech engine.

- **Keep the mic open while Eve speaks** leaves the microphone on during speech. If what it hears is not Eve's own line, speech stops. Use headphones, or the speaker will cut her off.
- **Hands-free** listens again after a spoken line finishes.
- Research says "Looking that up" while the page request runs, then shows the result.
- Speech skips lines that start with a caveat. The conversation window keeps the full text.
- Sentence length changes the speech rate a little. It is still one tablet voice.
- **Save mode** stores Assistant, Therapist, Meditation, Storyteller, Motivation, Debate, Kids, Romantic, Conspiracy, Unhinged, or Custom. The next model reply uses that instruction. The voice does not change. Therapist is not a clinician. Conspiracy mode must call a claim a claim. Kids mode stays off adult topics.
- **Count tablet voices** shows how many voices are installed. There is no 80-voice catalog and no voice cloning.
- **Pick speech language** lists languages this tablet can speak. If it has no voice for that language, the status line says so.
- After 30 minutes of a voice session, Source Hub writes `session-summary.txt` from stored lines and speaks that it did so. **Save session summary** does that on demand.
- **Run script** speaks lines that start with `say:`, listens, and appends what it heard to `requests.txt`. If a slot you typed is in the reply, it says it saved that slot. It does not contact a business.
- **Place call** asks Android to dial the number after you allow it and after call permission. Source Hub cannot tell if someone answers.
- **Open Zoom**, **Open Meet**, and **Open Teams** open those apps if they are installed. Source Hub does not enter their chat.
- **Recap notes** writes `recap.txt` from the tablet notes only.
- **Hand to next persona** changes the persona and writes `handoff.txt`. It does not transfer a live call.
- **Notify me** posts a notification with the last stored line.
