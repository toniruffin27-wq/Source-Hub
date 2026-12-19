package com.source.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Re-registers all native scheduled routines after tablet reboot or app upgrade.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        RoutineScheduler scheduler = new RoutineScheduler(HubStore.hubDir(context));
        scheduler.scheduleAll(context);
    }
}
