# Source Hub privacy policy

Source Hub is a single-user app for Kate. It has no accounts, ads, analytics or tracking.

## Data kept on this device

- Chats, memory, tasks, notes, files, cart and travel details, routines, pages, skills and settings live in
  app-private storage on the tablet.
- Secrets, API keys and the GitHub token are stored in the app's AES-256-GCM vault backed by an Android
  keystore key. Values stay masked in the UI and are never logged.
- The app lock code and lock state are stored locally. The lock keeps casual hands out; it does not encrypt
  the whole library.
- Photos, PDFs or other files you pick stay on the tablet unless you choose to upload them to a service.

## Network and services

- Remote traffic uses HTTPS. Plain HTTP is allowed only on loopback (`127.0.0.1`, `localhost`) for the Termux
  model, local cloning server and tests.
- The shared Source Cloud bridge URL and baked bridge secret are part of the app. The secret is never shown
  in chat, logs, issue reports or this repository.
- Optional services include GitHub, the Source Cloud bridge, Cloudflare, OpenRouter, OpenAI, Anthropic,
  Gemini, ElevenLabs, Google Cloud voice, DuckDuckGo, X, and any MCP server or webhook you add. Their own
  terms and privacy policies apply. Data goes only to the service configured for that feature.
- GitHub issue sync reads issues labelled `issue-event` from `toniruffin27-wq/Source-Hub`. Outgoing issue
  text redacts emails, bearer tokens, GitHub tokens, bridge tokens and API keys before send.

## Approvals and sharing

Mail, dial, alarm, calendar, contacts, file delete, GitHub writes, workflow dispatch and installs open an
Allow once / Always allow / Deny window first. The app does not send mail or place calls by itself. It never
sells or shares data with third parties.

## Contact

This is a personal app for Kate. There is no third-party data sale or sharing.
