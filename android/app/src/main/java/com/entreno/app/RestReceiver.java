package com.entreno.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Lo despierta la alarma del descanso: muestra el aviso de que terminó. */
public class RestReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Rest.ACTION_DONE.equals(intent.getAction())) return;
        Rest.done(context, intent.getStringExtra("t"), intent.getStringExtra("x"));
    }
}
