# Source Hub hardware test checklist — v2.3.0

Status: **not signed off on physical hardware yet**. Do not mark a release as hardware-verified until every
box is checked on both tablets.

Target devices:
- Samsung Galaxy Tab A9+ 5G (64-bit ARM)
- Samsung Galaxy Tab S11

## Install and build

- [ ] Install the debug APK on both tablets.
- [ ] Confirm the package is `com.source.hub` and About/version shows `v2.3.0 (versionCode 29)`.
- [ ] Confirm the app opens on the `0110` lock screen and rotates/resizes on a tablet window.
- [ ] Confirm the matte gold band, champagne/peach pages and fine-line sacred geometry render correctly in
      day and night modes.
- [ ] Confirm the shared Source Cloud bridge works on first install with no key paste.
- [ ] Confirm no secret, token, bridge value or password appears in logcat.

## Chat, voice and permissions

- [ ] Ask Eve a question through the tablet model at `127.0.0.1:11434` and confirm the status line shows the
      real HTTP result.
- [ ] Allow microphone when asked; test Listen, Stop, and spoken replies.
- [ ] Start a live call, move the app to the background, and confirm the call bar/foreground notification
      stays up and STOP/Mute work.
- [ ] Confirm voice preview plays from the voice catalog; test a cloud voice only after saving its key.
- [ ] Confirm notification permission is asked once and refusing it does not block chat.

## Safety and approvals

- [ ] Mail, dial, alarm, calendar, contact, file delete, GitHub write, workflow dispatch and install each show
      Allow once / Always allow / Deny before acting.
- [ ] Deny does nothing; Allow once runs once; Always allow persists after restart.
- [ ] A GitHub change goes to a `bots/<task-id>` work branch with a pull request.
- [ ] A direct change to `main` asks for explicit confirmation.
- [ ] No model sentence is treated as proof of an action without an HTTP code, saved file or system screen.

## Files, GitHub and ecosystem

- [ ] Files Test files shows `saved`, `read ok`, `removed`.
- [ ] Save a fine-grained GitHub PAT in Memory & Vault under label **GitHub**; it stays masked.
- [ ] List repos, load a file, save a file, dispatch a workflow and refresh the run show real GitHub results.
- [ ] Ecosystem Hub lists the repos in the account; Edit/Fix opens a pull request; Upgrade CI and Self-Heal
      report real dispatch results.
- [ ] Issue & Health shows events from GitHub Issues; Add Local Test Event stays local and does not loop.
- [ ] Triage buttons move an event state; Open in GitHub opens the issue.

## Classic manual flows

- [ ] Search and Research show a real result or a clear no-answer line.
- [ ] Tasks queue runs a Note, Web GET, GitHub GET and Tablet model job; a failed job is marked `stuck`.
- [ ] Meeting notes start, stop, summarize, share.
- [ ] Browser blocks `127.0.0.1` and private HTTP addresses; HTTPS pages open.
- [ ] Web desk opens from its button and its old page still loads.
- [ ] Build dispatch creates a one-screen app through GitHub and Refresh build reports the real run.

## Limits and unverified

- [ ] Release build with `SIGNING_KEYSTORE` uses the real release cert; without it, the debug-key fallback is
      reported as not release-signed.
- [ ] Cloud endpoints without a saved URL or key show an honest not-connected status.
- [ ] Physical tablet UI, live calls, offline ASR model and GitHub flows remain unverified until this list is
      signed off.
