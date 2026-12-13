package com.entreno.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Lo despierta la alarma: muestra el recordatorio y programa el siguiente. */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Reminders.ACTION.equals(intent.getAction())) return;
        Reminders.notifyNow(context, false);
        Reminders.schedule(context);
    }
}
