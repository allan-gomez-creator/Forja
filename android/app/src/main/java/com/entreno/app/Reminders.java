package com.entreno.app;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Guarda la configuración del recordatorio, programa la próxima alarma y muestra la notificación. */
public final class Reminders {

    private static final String PREFS = "recordatorios";
    private static final String CHANNEL = "recordatorios";
    static final String ACTION = "com.entreno.app.RECORDATORIO";

    private Reminders() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** La página manda: {on, h, m, days:[1..7] (1 = lunes), title, text, done:"aaaa-mm-dd"} */
    static void save(Context c, String json) {
        try {
            JSONObject o = new JSONObject(json);
            StringBuilder days = new StringBuilder();
            JSONArray d = o.optJSONArray("days");
            if (d != null) {
                for (int i = 0; i < d.length(); i++) {
                    int v = d.optInt(i, 0);
                    if (v >= 1 && v <= 7) days.append(v);
                }
            }
            prefs(c).edit()
                    .putBoolean("on", o.optBoolean("on", false))
                    .putInt("h", clamp(o.optInt("h", 18), 0, 23))
                    .putInt("m", clamp(o.optInt("m", 0), 0, 59))
                    .putString("days", days.toString())
                    .putString("title", o.optString("title", "Hora de entrenar"))
                    .putString("text", o.optString("text", ""))
                    .putString("done", o.optString("done", ""))
                    .apply();
        } catch (JSONException ignored) {
            return;
        }
        schedule(c);
    }

    /** Hora (en milisegundos) del próximo aviso programado, o 0 si no hay. */
    static long next(Context c) {
        return prefs(c).getLong("next", 0L);
    }

    /** Programa la siguiente alarma (o la cancela si el recordatorio está apagado). */
    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = alarmIntent(c);
        am.cancel(pi);

        SharedPreferences p = prefs(c);
        p.edit().putLong("next", 0L).apply();
        String days = p.getString("days", "");
        if (!p.getBoolean("on", false) || days.isEmpty()) return;

        Calendar now = Calendar.getInstance();
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, p.getInt("h", 18));
        t.set(Calendar.MINUTE, p.getInt("m", 0));
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);

        for (int i = 0; i < 8; i++) {
            // Calendar: domingo = 1 ... sábado = 7  ->  ISO: lunes = 1 ... domingo = 7
            int iso = ((t.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1;
            if (t.after(now) && days.indexOf((char) ('0' + iso)) >= 0) {
                long when = t.getTimeInMillis();
                // Alarma exacta: suena a la hora aunque el celular esté en reposo.
                // Si el sistema no la permite, usa una ventana de 10 minutos.
                boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
                try {
                    if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
                    else am.setWindow(AlarmManager.RTC_WAKEUP, when, 10 * 60 * 1000L, pi);
                } catch (SecurityException e) {
                    am.setWindow(AlarmManager.RTC_WAKEUP, when, 10 * 60 * 1000L, pi);
                }
                p.edit().putLong("next", when).apply();
                return;
            }
            t.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    private static PendingIntent alarmIntent(Context c) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(ACTION);
        return PendingIntent.getBroadcast(c, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static boolean canNotify(Context c) {
        return Build.VERSION.SDK_INT < 33
                || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Muestra la notificación, salvo que hoy ya se haya guardado una sesión (force = prueba). */
    static void notifyNow(Context c, boolean force) {
        SharedPreferences p = prefs(c);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        if (!force && today.equals(p.getString("done", ""))) return;
        if (!canNotify(c)) return;

        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Recordatorios de entreno", NotificationManager.IMPORTANCE_DEFAULT));

        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 2, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_entreno)
                .setColor(0xFFDC3019)
                .setContentTitle(p.getString("title", "Hora de entrenar"))
                .setContentText(p.getString("text", ""))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build();
        nm.notify(7, n);
    }
}
