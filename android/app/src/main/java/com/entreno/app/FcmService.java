package com.entreno.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

/** Recibe las notificaciones push de Forja (solicitudes de amistad) y guarda el token del celular. */
public class FcmService extends FirebaseMessagingService {
    static final String CHANNEL = "amigos";
    static final String EXTRA_OPEN = "forja_open";
    private static final String PREFS = "forja_push";

    interface TokenCallback {
        void onToken(String token);
    }

    static String savedToken(Context c) {
        return c.getSharedPreferences(PREFS, MODE_PRIVATE).getString("token", "");
    }

    private static boolean validToken(String t) {
        return t != null && t.matches("[A-Za-z0-9_:\\-]{20,4096}");
    }

    /** Pide el token a Firebase; solo lo entrega si tiene un formato seguro para pasarlo a la web. */
    static void fetchToken(Context c, TokenCallback cb) {
        try {
            FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                if (!task.isSuccessful()) return;
                String t = task.getResult();
                if (!validToken(t)) return;
                c.getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("token", t).apply();
                cb.onToken(t);
            });
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onNewToken(@NonNull String token) {
        if (validToken(token)) getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("token", token).apply();
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage msg) {
        Map<String, String> d = msg.getData();
        String title = d.get("title");
        String body = d.get("body");
        if ((title == null || body == null) && msg.getNotification() != null) {
            title = msg.getNotification().getTitle();
            body = msg.getNotification().getBody();
        }
        if (title == null) return;
        show(this, clip(title, 80), clip(body == null ? "" : body, 200));
    }

    private static String clip(String v, int n) {
        return v.length() > n ? v.substring(0, n) : v;
    }

    static void show(Context c, String title, String body) {
        if (!Reminders.canNotify(c)) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Amigos", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Solicitudes de amistad y avisos de tus amigos");
        nm.createNotificationChannel(ch);

        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_OPEN, "amigos");
        PendingIntent tap = PendingIntent.getActivity(c, 3, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_entreno)
                .setColor(0xFFDC3019)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build();
        nm.notify((int) (System.currentTimeMillis() % 100000) + 100, n);
    }
}
