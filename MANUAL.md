# Source Hub manual

Lock code: 0110.

Source Hub is the tablet app. Eve stays in Source Hub. SEVZ, SourceBots, and Great Source AI are separate private repositories. Source Music is listed, and it does not have a repository yet. Work for those three apps is written into their own repositories when a GitHub token is saved. Source Hub's own notes stay in Source-Hub.

Open Tasks for Computer, Handoff, Connectors, Cart, and Routines. Open List for the long description. The Check button runs every control three times. Unlocking the tablet does the same check.

## 1. Computer

The computer is this tablet, not a remote virtual machine.

- Open browser loads an https address on the tablet. A site you block under Network policy does not open. Addresses on the local network, including 127.0.0.1 and 169.254.169.254, do not open.
- Filesystem saves notes on the current agent's screen. Copy to shared puts a file where the other agents can read it. That shared set is how a sign-in note made by one agent is reused by another.
- Terminal commands: help, ls, date, pwd, echo, cat, write, rm, sessions, whoami, memory, routines, history. `sudo` is refused. Removing a file asks first.
- Each agent has its own screen. The history under the terminal is the live view of that screen.
- Take control / Take over holds the screen for SSO, a passkey, a CAPTCHA, a QR code, or a bank check. You finish that step. Say resume, or tap Resume, and the screen continues. The agent does not solve CAPTCHAs.
- A CA certificate you paste is saved on the tablet. It is not installed as a system certificate.
- Point keeps a note with the next task. That is the tablet version of pointing at something and asking.

## 2. Agents and coding

- Handoff sends the note to the agent you name: Eve, SEVZ, SourceBots, Great Source AI, or Source Music.
- Team messages can be acknowledged. An acknowledgement wakes that agent.
- Coding task files a GitHub issue on the repository you name. If you do not name one, it uses toniruffin27-wq/Source-Hub. Track pull request records the number and state, including merged, and can wake a routine named `github:merged`.
- A change edits a file in that app's repository. Say change, the app, the file path, find, the old text, replace, and the new text. Upgrade starts that repository's build in the cloud. Cloud sends the job to the cloud computer, which runs the check and writes the result. Talk uses a live model. On the tablet, Termux needs: pkg update, pkg install ollama, ollama serve, and ollama pull llama3.2. The GitHub token must be allowed to see sevz, sourcebots, great-source-ai, and source-music or those repositories will not answer.
- Install opens the real copy in Drive and hands it to the tablet installer after you allow it. SEVZ is com.sourceai.sevz, SourceBots is com.sourcebots.app, and Great Source AI is com.unfiltered.chat.
- Create makes a new private repository under toniruffin27-wq. It does not put the new app inside Source-Hub.
- Connect, in Settings, tells you whether each of those three repositories answered.

## 3. Connected apps

Tap a connector to open it. Tokens go in the vault. The chat never shows the token.

| Connector | What it does on this tablet |
|---|---|
| Gmail, Outlook | Opens a message in the mail app. Incoming mail you paste is saved as an .eml file and can wake an email routine. |
| Google Calendar, Calendar, Reminders | Opens the calendar and files an event on the tablet. |
| Drive, Docs, Slides, OneDrive, SharePoint, OneNote, Notion, Granola, Greenhouse, Salesforce | Opens the real site. |
| Slack | With a token, posts to `chat.postMessage`. Without one, opens Slack. |
| Linear | With a token, creates an issue through the Linear API. Without one, opens Linear. |
| GitHub | Uses the token in Settings. |
| Sentry, PagerDuty | With a token, calls the API. Without one, opens the site. |
| Alarms | Opens the clock with the alarm filled in. |
| Contacts | Opens a new contact. |
| Location | Returns the tablet's last coarse location after you allow it. |
| Tailscale | Opens the Tailscale app when it is installed. Otherwise says it is not installed. |
| Apple Home | Saves a scene. If you store a bridge token and an https address, an approved call is sent to that bridge. |
| Action Button | Stores a phrase. The next time you run it, that phrase is the task. |
| X | Searches live posts and stores lists you name. |
| MCP | Sends an approved request to an https server you name. |
| 1Password | Stores the item name and opens 1Password. The password is not copied into the chat. |
| Shared team login | A team-scoped token is separate from your personal vault. Team agents cannot read personal secrets. |

## 4. Calls, meetings, and mail

- Call opens the phone app. Auto Review asks first. Do Not Call refuses a number you have listed, including when the digits match the end of the saved number.
- Save voice note assigns that text to Eve.
- Join accepts a Google Meet, Zoom, or Teams link and opens it. Transcribe keeps the words on the tablet. Summarize pulls lines that start with todo, action, please, follow up, or we should.
- Agent mailbox ids look like `eve-hub-07`. They live on the tablet. Paste a message into Routines and File incoming mail. If the sender or domain is allowed, the email routine runs. This is not a public internet inbox.
- Share sends text to another app on the tablet, which is how iMessage or another messenger gets it when that app is installed.

## 5. Pages, decks, and apps

- Save page keeps the title and text in the library. Filter narrows the lines. Map opens OpenStreetMap for the text you typed.
- Save deck stores one slide per line.
- Publish app stores a plain app in the library. Script tags are rejected.
- Save drawing stores the drawing. A media prompt is queued. It is sent only after you save an https endpoint in the vault under the media token. Until then, nothing is pretending to have generated a picture.

## 6. Cart, flights, and reservations

- Add items with a store name. The list is grouped by store.
- Checkout asks Auto Review, then opens the https checkout page you entered. The card on file is the last 4 and the hint only. The full card number is never stored and is never typed into the page.
- Cancel marks the checkout cancelled. Clear cart empties the items.
- Confirm fraud check records that you confirmed the fraud-check mail. It does not read your inbox by itself.
- Flight search opens Google Flights. The rate limit is 60 an hour and 200 a day. Past that, it stops.
- Reservation opens a search for the place and files a calendar event. If you mark the try blocked, it pauses and keeps the reason.

## 7. Skills, routines, and memory

- Teach a task saves a skill from the current request and the last browser address.
- A routine names that skill. It can repeat after the number of minutes you set, or it can wait for `email`, `github:merged`, `github:opened`, `webhook:NAME`, or another trigger you type.
- Routines run while Source Hub is open. Fire webhook runs the matching routine immediately.
- Say remember, or use the Memory control, to keep a line. Say forget to clear them. You can update a memory by replacing the matching line from the platform.

## 8. Vault, Auto Review, and rules

- Secure Form saves a secret in the Android vault. The chat and the saved state receive the hint, not the secret.
- Personal vault items are not readable by a team-scoped request.
- Auto Review asks before a call, checkout, mail send, posted API call, or file delete. Allow once runs it this time. Always allow remembers that action. Deny drops it. Replying yes approves the one open card.
- A rule is `ask`, `allow`, or `deny`, then the action, for example `deny dial`. Enterprise rules are saved from the vault sheet and override a personal allow.

## Settings

Settings holds the GitHub token, a vault hint, and the chat colors. Mine, Source Hub, Sky, and Dusk change as soon as you pick them. Save keeps them on this tablet. Great Source AI puts the original sky, dusk, orange, and gray back. Connect checks the token against GitHub and says whether SEVZ, SourceBots, and Great Source AI answered. The token stays on the tablet.

## What this build does not pretend to do

- There is no Firecracker machine in the cloud. Screens, files, and the terminal are on the tablet.
- Source Hub does not type a full card number into a website.
- Source Hub does not solve CAPTCHAs or bypass sign-in. Those steps wait for you.
- A separate macOS or Windows app is not in this repository. Local files and commands are the tablet's.
- Routines do not keep running after you leave the app.
- Apple Home scenes run only if you give them an https bridge. The tablet cannot speak HomeKit by itself.

The Check button must say three checks clear. That run covers 86 controls, three times.
