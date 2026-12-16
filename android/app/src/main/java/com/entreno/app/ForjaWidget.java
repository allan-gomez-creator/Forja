package com.entreno.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Widget de la pantalla de inicio: racha, días de esta semana y qué día toca. La app le pasa los datos. */
public class ForjaWidget extends AppWidgetProvider {

    private static final String PREFS = "widget";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        RemoteViews v = build(context);
        for (int id : ids) manager.updateAppWidget(id, v);
    }

    /** Guarda los datos que manda la app y redibuja los widgets. */
    static void save(Context c, String json) {
        if (json == null || json.length() > 2000) return;
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("data", json).apply();
        updateAll(c);
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, ForjaWidget.class));
        if (ids != null && ids.length > 0) m.updateAppWidget(ids, build(c));
    }

    private static RemoteViews build(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_forja);
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        JSONObject j;
        try {
            j = new JSONObject(p.getString("data", "{}"));
        } catch (JSONException e) {
            j = new JSONObject();
        }
        int streak = Math.max(0, j.optInt("streak", 0));
        int week = Math.max(0, j.optInt("week", 0));
        int goal = Math.max(1, j.optInt("goal", 4));
        LocalDate today = LocalDate.now();
        String monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();
        if (!monday.equals(j.optString("mon", ""))) week = 0;   // empezó otra semana
        String next = j.optString("next", "");
        String status = j.optString("status", "");
        String line;
        if (next.isEmpty()) line = "Abre Forja para empezar";
        else if (today.toString().equals(j.optString("date", "")) && !status.isEmpty()) line = status + ": " + next;
        else line = "Próximo: " + next;

        v.setTextViewText(R.id.w_streak, String.valueOf(streak));
        v.setTextViewText(R.id.w_streak_l, streak == 1 ? "semana\nseguida" : "semanas\nseguidas");
        v.setTextViewText(R.id.w_week, week + "/" + goal + " días");
        v.setTextViewText(R.id.w_next, line);

        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(c, 30, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.w_root, pi);
        return v;
    }
}
