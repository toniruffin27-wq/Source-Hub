package com.source.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Fires scheduled native routines in the background queue.
 */
public class RoutineAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String name = intent.getStringExtra("routine_name");
        String cmd = intent.getStringExtra("routine_cmd");
        if (cmd != null && !cmd.isEmpty()) {
            HubJobs.enqueue(context, "note", "Routine: " + (name == null ? "Scheduled" : name), cmd);
        }
    }
}
