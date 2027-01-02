package com.source.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Receives signature-verified EcosystemBus events from SEVZ, SourceBots, and Great Source AI
 * and syncs them into CrossBotThreadStore + MemoryStore.
 */
public class EcosystemEventReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !EcosystemEvents.ACTION_EVENT.equals(intent.getAction())) return;
        String raw = intent.getStringExtra(EcosystemEvents.EXTRA_EVENT);
        if (raw == null || raw.isEmpty()) raw = intent.getStringExtra("envelope");
        if (raw == null || raw.isEmpty()) return;
        EcosystemEvents.Event ev = EcosystemEvents.decodeFlexible(raw, null, System.currentTimeMillis());
        if (ev == null || ev.from == null || ev.from.isEmpty()) return;
        if (EcosystemPins.SOURCEHUB.equals(ev.from)) return;
        if (!EcosystemBus.pinned(context, ev.from)) return;

        CrossBotThreadStore threads = new CrossBotThreadStore(HubStore.hubDir(context));
        threads.appendMessage(ev.from, ev.type.name(), ev.data.toString());

        if (ev.type == EcosystemEvents.Type.MEMORY_FACT) {
            String fact = ev.data.optString("text", "");
            if (!fact.isEmpty()) {
                MemoryStore mem = new MemoryStore(HubStore.hubDir(context));
                mem.add("[" + ev.from + "] " + fact);
            }
        } else if (ev.type == EcosystemEvents.Type.ISSUE_EVENT) {
            EcoIssueReporter.ingestIncoming(context, ev.data);
        }
    }
}
