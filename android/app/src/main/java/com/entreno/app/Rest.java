package com.entreno.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

/**
 * Descanso en la pantalla bloqueada: una notificación con la cuenta regresiva
 * y una alarma exacta que avisa con sonido y vibración cuando termina,
 * aunque la app esté en segundo plano o el celular bloqueado.
 */
public final class Rest {

    static final String ACTION_DONE = "com.entreno.app.DESCANSO_FIN";
    private static final String CH_RUN = "descanso";
    private static final String CH_DONE = "descanso_fin";
    private static final int ID_RUN = 21;
    private static final int ID_DONE = 22;
    private static final String EXTRA_TITLE = "t";
    private static final String EXTRA_TEXT = "x";

    private Rest() {}

    private static void channels(NotificationManager nm) {
        NotificationChannel run = new NotificationChannel(CH_RUN, "Descanso en curso", NotificationManager.IMPORTANCE_DEFAULT);
        run.setDescription("Cuenta regresiva del descanso en la pantalla bloqueada");
        run.setSound(null, null);
        run.enableVibration(false);
        run.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(run);

        NotificationChannel done = new NotificationChannel(CH_DONE, "Fin del descanso", NotificationManager.IMPORTANCE_HIGH);
        done.setDescription("Avisa cuando termina el descanso");
        done.enableVibration(true);
        done.setVibrationPattern(new long[]{0, 400, 150, 400});
        done.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
        done.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(done);
    }

    private static PendingIntent openApp(Context c) {
        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 20, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent doneIntent(Context c, String title, String text) {
        Intent i = new Intent(c, RestReceiver.class).setAction(ACTION_DONE)
                .putExtra(EXTRA_TITLE, title).putExtra(EXTRA_TEXT, text);
        return PendingIntent.getBroadcast(c, 21, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Muestra la cuenta regresiva y programa el aviso final. */
    static void start(Context c, long end, String title, String text, String doneTitle) {
        if (end <= System.currentTimeMillis() || !Reminders.canNotify(c)) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        channels(nm);
        nm.cancel(ID_DONE);

        Notification n = new Notification.Builder(c, CH_RUN)
                .setSmallIcon(R.drawable.ic_stat_entreno)
                .setColor(0xFFDC3019)
                .setContentTitle(title == null || title.isEmpty() ? "Descanso" : title)
                .setContentText(text == null ? "" : text)
                .setWhen(end)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(openApp(c))
                .setTimeoutAfter(Math.max(1000L, end - System.currentTimeMillis() + 2000L))
                .build();
        nm.notify(ID_RUN, n);

        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = doneIntent(c, doneTitle, text);
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi);
        }
    }

    /** Quita la cuenta regresiva y cancela el aviso (se saltó o se detuvo el descanso). */
    static void stop(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(ID_RUN);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(doneIntent(c, null, null));
    }

    /** Lo llama la alarma: cambia la cuenta regresiva por un aviso con sonido y vibración. */
    static void done(Context c, String title, String text) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || !Reminders.canNotify(c)) return;
        channels(nm);
        nm.cancel(ID_RUN);
        Notification n = new Notification.Builder(c, CH_DONE)
                .setSmallIcon(R.drawable.ic_stat_entreno)
                .setColor(0xFFDC3019)
                .setContentTitle(title == null || title.isEmpty() ? "¡A la siguiente serie!" : title)
                .setContentText(text == null ? "" : text)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(openApp(c))
                .setAutoCancel(true)
                .setTimeoutAfter(90_000L)
                .build();
        nm.notify(ID_DONE, n);
    }

    /** Al volver a la app ya no hace falta el aviso. */
    static void clearDone(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(ID_DONE);
    }
}
