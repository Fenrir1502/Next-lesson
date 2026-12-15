package com.nextlesson.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class WidgetUtil {
    static final String PREFS = "nl_widget";
    static final String KEY = "data";
    static final String ACTION_REFRESH = "com.nextlesson.app.WIDGET_REFRESH";
    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final Locale RU = new Locale("ru");

    static class Lesson {
        long s, e;
        String n = "", r = "", t = "";
    }

    static class Data {
        int bg = 0xFF181E26, ink = 0xFFEEF1F4, mut = 0xFF8B95A1, acc = 0xFFFFCF4D, accInk = 0xFF14181F;
        List<Lesson> les = new ArrayList<Lesson>();
    }

    static void save(Context c, String json) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json).apply();
    }

    static Data load(Context c) {
        Data d = new Data();
        try {
            SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String s = p.getString(KEY, null);
            if (s == null) return d;
            JSONObject o = new JSONObject(s);
            d.bg = o.optInt("bg", d.bg);
            d.ink = o.optInt("ink", d.ink);
            d.mut = o.optInt("mut", d.mut);
            d.acc = o.optInt("acc", d.acc);
            d.accInk = o.optInt("accInk", d.accInk);
            JSONArray a = o.optJSONArray("les");
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    JSONObject x = a.getJSONObject(i);
                    Lesson l = new Lesson();
                    l.s = x.getLong("s");
                    l.e = x.getLong("e");
                    l.n = x.optString("n", "");
                    l.r = x.optString("r", "");
                    l.t = x.optString("t", "");
                    d.les.add(l);
                }
            }
        } catch (Exception ex) {
            // keep defaults
        }
        return d;
    }

    static void updateAll(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            Data d = load(c);
            long now = System.currentTimeMillis();
            int[] a = m.getAppWidgetIds(new ComponentName(c, NextLessonWidget.class));
            for (int id : a) m.updateAppWidget(id, buildNext(c, d, now));
            int[] b = m.getAppWidgetIds(new ComponentName(c, DayWidget.class));
            for (int id : b) m.updateAppWidget(id, buildDay(c, d, now));
            scheduleNext(c, d, now, a.length + b.length > 0);
        } catch (Exception ex) {
            // never crash the receiver
        }
    }

    // ---------- helpers ----------
    static long dayStart(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static long daysBetween(long a, long b) {
        return Math.round((dayStart(b) - dayStart(a)) / (double) DAY);
    }

    static String hm(long ms) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ms));
    }

    static String cap(String s) {
        return s.length() == 0 ? s : s.substring(0, 1).toUpperCase(RU) + s.substring(1);
    }

    static String dayLabel(long now, long t) {
        long k = daysBetween(now, t);
        if (k == 0) return "Сегодня";
        if (k == 1) return "Завтра";
        return cap(new SimpleDateFormat("EEE", RU).format(new Date(t)));
    }

    static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.length() == 0) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(p);
        }
        return sb.toString();
    }

    static String name(Lesson l) {
        return l.n.length() == 0 ? "Урок" : l.n;
    }

    static PendingIntent openApp(Context c) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (i == null) i = new Intent();
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // ---------- "next lesson" widget ----------
    static RemoteViews buildNext(Context c, Data d, long now) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_next);
        v.setInt(R.id.bg, "setColorFilter", d.bg);
        v.setOnClickPendingIntent(R.id.root, openApp(c));
        v.setTextColor(R.id.label, d.mut);
        v.setTextColor(R.id.name, d.ink);
        v.setTextColor(R.id.info, d.mut);
        v.setTextColor(R.id.chrono, d.acc);
        v.setTextColor(R.id.after, d.mut);

        Lesson cur = null, nxt = null, after = null;
        for (int i = 0; i < d.les.size(); i++) {
            Lesson l = d.les.get(i);
            if (l.s <= now && now < l.e) {
                cur = l;
                if (i + 1 < d.les.size() && daysBetween(now, d.les.get(i + 1).s) == 0) after = d.les.get(i + 1);
                break;
            }
            if (l.s > now) {
                nxt = l;
                break;
            }
        }
        Lesson main = cur != null ? cur : nxt;
        if (main == null) {
            v.setTextViewText(R.id.label, "Следующий урок");
            v.setTextViewText(R.id.name, d.les.isEmpty() ? "Нет данных" : "Уроков больше нет");
            v.setTextViewText(R.id.info, d.les.isEmpty() ? "Открой приложение, чтобы обновить" : "Отдыхай");
            v.setViewVisibility(R.id.chrono, View.GONE);
            v.setViewVisibility(R.id.after, View.GONE);
            return v;
        }
        long target = cur != null ? cur.e : nxt.s;
        String label;
        if (cur != null) label = after != null ? "Урок идёт · до перемены" : "Урок идёт · до конца";
        else if (daysBetween(now, nxt.s) == 0) label = "Следующий урок";
        else label = dayLabel(now, nxt.s) + " · первый урок";
        v.setTextViewText(R.id.label, label);
        v.setTextViewText(R.id.name, name(main));
        v.setTextViewText(R.id.info, join(hm(main.s) + "–" + hm(main.e), main.r, main.t));

        boolean useChrono = Build.VERSION.SDK_INT >= 24 && (target - now) < 12L * 60 * 60 * 1000;
        if (useChrono) {
            v.setViewVisibility(R.id.chrono, View.VISIBLE);
            v.setChronometerCountDown(R.id.chrono, true);
            v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + (target - now), null, true);
        } else {
            v.setViewVisibility(R.id.chrono, View.GONE);
        }
        if (after != null) {
            v.setViewVisibility(R.id.after, View.VISIBLE);
            v.setTextViewText(R.id.after, "Дальше: " + name(after) + " в " + hm(after.s));
        } else if (cur == null && !useChrono) {
            v.setViewVisibility(R.id.after, View.VISIBLE);
            v.setTextViewText(R.id.after, "Начало: " + dayLabel(now, nxt.s).toLowerCase(RU) + " в " + hm(nxt.s));
        } else {
            v.setViewVisibility(R.id.after, View.GONE);
        }
        return v;
    }

    // ---------- "day schedule" widget ----------
    static RemoteViews buildDay(Context c, Data d, long now) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_day);
        v.setInt(R.id.bg, "setColorFilter", d.bg);
        v.setOnClickPendingIntent(R.id.root, openApp(c));
        v.setTextColor(R.id.title, d.ink);
        int[] rows = {R.id.r1, R.id.r2, R.id.r3, R.id.r4, R.id.r5, R.id.r6, R.id.r7, R.id.r8};
        for (int id : rows) v.setViewVisibility(id, View.GONE);

        long key = -1;
        for (Lesson l : d.les) {
            if (l.e > now) {
                key = dayStart(l.s);
                break;
            }
        }
        if (key < 0) {
            v.setTextViewText(R.id.title, "Расписание");
            v.setViewVisibility(rows[0], View.VISIBLE);
            v.setTextColor(rows[0], d.mut);
            v.setTextViewText(rows[0], d.les.isEmpty() ? "Нет данных. Открой приложение." : "Уроков больше нет");
            return v;
        }
        List<Lesson> day = new ArrayList<Lesson>();
        for (Lesson l : d.les) if (dayStart(l.s) == key) day.add(l);

        long k = daysBetween(now, key);
        String head = k == 0 ? "Сегодня" : (k == 1 ? "Завтра" : cap(new SimpleDateFormat("EEEE", RU).format(new Date(key + DAY / 2))));
        v.setTextViewText(R.id.title, head + ", " + new SimpleDateFormat("d MMM", RU).format(new Date(key + DAY / 2)));

        int max = rows.length;
        for (int i = 0; i < day.size() && i < max; i++) {
            Lesson l = day.get(i);
            String text;
            int color;
            if (i == max - 1 && day.size() > max) {
                text = "… ещё " + (day.size() - max + 1);
                color = d.mut;
            } else {
                boolean isCur = l.s <= now && now < l.e;
                boolean past = l.e <= now;
                text = (isCur ? "▶ " : "") + hm(l.s) + "  " + name(l) + (l.r.length() > 0 ? " · " + l.r : "");
                color = isCur ? d.acc : (past ? d.mut : d.ink);
            }
            v.setViewVisibility(rows[i], View.VISIBLE);
            v.setTextViewText(rows[i], text);
            v.setTextColor(rows[i], color);
        }
        return v;
    }

    // ---------- refresh alarm at lesson boundaries ----------
    static void scheduleNext(Context c, Data d, long now, boolean any) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, NextLessonWidget.class).setAction(ACTION_REFRESH);
        PendingIntent pi = PendingIntent.getBroadcast(c, 7001, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (!any) {
            am.cancel(pi);
            return;
        }
        long t = dayStart(now) + DAY + 5000;
        for (Lesson l : d.les) {
            if (l.s > now && l.s < t) t = l.s;
            if (l.e > now && l.e < t) t = l.e;
        }
        t = Math.max(t + 1000, now + 5000);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
            }
        } catch (SecurityException ex) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        }
    }
}
