# Source Hub manual

Source Hub is the Android app for the Samsung tablet. It stays on the tablet. It talks to GitHub with a token you save. It can edit a file in a repository, start that repository's build, open an install file, place a call, open mail, join a meeting link, and send a job to a cloud computer on GitHub.

It does not invent a result. If a repository does not answer, it says so. If the text you named is not in the file, it does not change the file.

Build: `d2acb5b` on `main`. Package: `com.source.hub`.

## Install from GitHub

On the tablet, open this link and download the file:

https://github.com/toniruffin27-wq/Source-Hub/raw/main/download/SourceHub.apk

Open the downloaded file. Allow install from that source. The unlock code is `0110`.

If the tablet says the app was not installed, delete the old Source Hub first, then install this file. A new install clears the saved token. Put the token back in Settings.

The repository page is https://github.com/toniruffin27-wq/Source-Hub

## First time

1. Enter `0110`. The ring stays whole.
2. Open Settings.
3. Paste a GitHub token that is allowed to see `Source-Hub`, `sevz`, `sourcebots`, `great-source-ai`, and `source-music`. Contents and Actions must be allowed, or edits and builds will be refused.
4. Tap Save, then Connect. Connect names the account and says which of those repositories answered.
5. The token stays on the tablet. It is not printed in the chat.

## The screen

- Eve is the voice in Source Hub. Tap Eve to move through Eve, Ara, Rex, Sal, Leo, and Gork. Those change pace and pitch on the tablet voice. They are not cloned voices.
- The mode pill changes the speaking pace: Direct, Story, Debate, Calm, Meditation.
- The microphone stays on until you tap it again. If you start talking while it is speaking, it stops and listens.
- Quiet turns the voice off. The words still appear.
- List opens the long written description stored in the app.
- Check runs the on-tablet control check three times.
- Lock returns to the code screen.
- Past messages shows the recent conversation.
- Chat colors are under Settings: Mine, Source Hub, Sky, and Dusk. They change as you pick them. Save keeps them. Great Source AI restores orange, gray, blue, and peach.

## How to operate it

Type or speak one instruction. You will be asked to allow a change, a build, an install, a call, or a cloud job before it runs. Allow once runs it this time. Always allow remembers that choice. Deny drops it. Saying yes approves the one open card.

### Edit a file

Say it in one line:

`change sevz app/src/main/assets/www/index.html find old text replace new text`

Use `sourcebots`, `great-source-ai`, `source-music`, or `Source-Hub` the same way.

Or do it in steps:

1. `change Great Source AI`
2. `file app/src/main/assets/www/index.html`
3. `find old text`
4. `replace new text`

Source Hub reads that file. If the old text is there, it writes the new text back and tries to start `build.yml` in that repository. If the old text is not there, nothing is written. If the repository does not answer, nothing is written.

The Change and Fix buttons start this same edit. They do not file a note and call it a change.

### Upgrade and self-heal

`upgrade SEVZ` starts that repository's GitHub build. Upgrade all, Self-heal, and `heal` do that for each app that answers. A build starts only when the repository has a workflow named `build.yml`.

### Cloud computer

`cloud run the check`

Anything else you say, that is not an edit, an install, a call, or one of the other commands, is sent as itself. You do not say where to click or what to type.

Source Hub writes that sentence to `cloud/inbox.txt` in Source-Hub and starts the Cloud computer workflow. That workflow runs on a GitHub-hosted Ubuntu machine. A check records the job, runs the app checks, and writes `cloud/outbox.txt`. Any other sentence is the whole request. The cloud computer searches, opens the public page, and follows the link that matches. You allow it once. It does not run a free-form shell command from the chat. It does not sign in, solve a CAPTCHA, or type a card number. It does not keep the browser logged in after the job ends. It is not a Firecracker machine.

### Install an app

`install SEVZ`, `install SourceBots`, or `install Great Source AI` opens that app's file from Google Drive. You confirm the install on the tablet.

Source Music is in the fleet as `toniruffin27-wq/source-music`. There is no Drive install file for it yet, so Install will say so. An edit can still be sent there when the token can see that repository.

### Create a new app

Tasks, then Create. Give a name and a description. Source Hub creates a new private repository under `toniruffin27-wq` and writes a short README. The new app is not placed inside Source-Hub.

### Talk

If a model is running on the tablet, ordinary sentences go to it. It must answer with a short line and, when needed, one action: edit, install, cloud, mail, or open. Source Hub performs that action. It does not treat the model's sentence as proof that the action already happened.

Until the model is running, use the commands above. Source Hub will say the model is not running instead of pretending to converse.

Install the model in Termux, and leave the first session open:

```
pkg update
pkg install ollama
ollama serve
```

Second session:

```
ollama pull tinyllama
```

Source Hub calls only `http://127.0.0.1:11434/api/chat`, and it asks for the model named tinyllama.

### Calls, mail, and meetings

- `email name@example.com your message` opens the tablet mail app with that address and message. It does not send the mail by itself.
- Call opens the phone app. A number on the Do Not Call list is refused, including when the last digits match.
- A voice note is saved on the tablet and handed to Eve.
- Join accepts a Google Meet, Zoom, or Teams link and opens it. Transcribe keeps what the tablet microphone hears. Summarize keeps lines that start with todo, action, please, follow up, or we should. Source Hub does not sit in the meeting as its own participant.
- Share hands text to another app on the tablet.

### Computer on the tablet

Tasks, then Computer.

- The browser opens an https address. Local and private network addresses are refused.
- Files stay on the tablet, in the current agent's screen. Copy to shared lets another agent read that file.
- Terminal words that work: help, ls, date, pwd, echo, cat, write, rm, sessions, whoami, memory, routines, history. `sudo` is refused. Removing a file asks first.
- Take control / Take over holds the screen for a sign-in, a passkey, a CAPTCHA, a QR code, or a bank check. You finish that step. Say resume. Source Hub does not solve CAPTCHAs.
- A CA certificate you paste is saved on the tablet. It is not installed as a system certificate.

### Agents

Handoff sends a note to Eve, SEVZ, SourceBots, Great Source AI, or Source Music. A coding task files a GitHub issue on the repository you name. If you do not name one, the issue goes to Source-Hub. Track pull request records the number and whether it merged.

### Connected apps

A connector with a saved token calls that service's https API after you allow it. Without a token, it opens the site or the tablet app. The secret stays in the vault. The chat shows a hint, not the secret.

- Gmail and Outlook open the mail app. Mail you paste can be saved as an .eml file and can wake an email routine. Source Hub does not read the inbox by itself.
- Calendar and Reminders open the calendar and file an event.
- Drive, Docs, Slides, OneDrive, SharePoint, OneNote, Notion, Granola, Greenhouse, and Salesforce open the site.
- Slack, Linear, Sentry, and PagerDuty call their API when a token is saved. Otherwise they open the site.
- Alarms open the clock with the time filled in.
- Contacts open a new contact.
- Location returns the tablet's last coarse location after you allow it.
- Tailscale opens the Tailscale app when it is installed.
- Apple Home saves a scene. It can call an https bridge only if you stored that bridge. The tablet does not speak HomeKit by itself.
- X search stores the posts it fetched and the lists you name.
- MCP sends an approved request to an https server you name.
- 1Password stores the item name and opens 1Password. The password is not copied into the chat.

### Pages, decks, and drawings

Save page keeps the title and text in the library. Map opens OpenStreetMap for the text you typed. Save deck stores one slide per line. Publish app stores a plain app and rejects script tags. A picture or video is not generated in this build. A media prompt is kept and is sent only after you save an https endpoint in the vault.

### Cart, flights, and reservations

Add an item with a store name. The list is grouped by store. Checkout asks first, then opens the https checkout page you entered. Source Hub stores a card hint and the last 4 only. It never types a full card number. Cancel marks the checkout cancelled. Confirm fraud check records that you confirmed a mail. It does not read the inbox. Flight search opens Google Flights and stops after 60 in an hour or 200 in a day. Reservation opens a search and files a calendar event.

### Routines, skills, and memory

Teach a task saves the request and the last browser address as a skill. A routine can repeat after the number of minutes you set, or wait for `email`, `github:merged`, `github:opened`, `webhook:NAME`, or another trigger you type. Routines run while Source Hub is open. They stop when you leave the app. Say `remember ...` to keep a line. Say `forget` to clear them.

### Vault and rules

Secure Form saves a secret in the Android vault. A team-scoped request cannot read a personal secret. A rule is `ask`, `allow`, or `deny`, then the action, for example `deny dial`. A saved deny overrides a personal allow.

## What this build does not do

- It does not clone a voice, and it does not run a full-duplex speech engine. It uses the tablet voice and microphone.
- It does not keep a Firecracker machine. The cloud job is the GitHub workflow described above.
- It does not edit a repository the token cannot see.
- It does not type a full card number, solve a CAPTCHA, or bypass a sign-in.
- It does not keep routines running after you leave the app.
- There is no separate Mac or Windows app in this repository.

The Check button must say three checks clear. That run covers 86 controls, three times.
