package com.cashy.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Posts a daily 9 AM notification with due / overdue items saved by the web page. */
public class ReminderReceiver extends BroadcastReceiver {
    static final String PREFS = "cashy_reminders";
    private static final String ACTION_DAILY = "com.cashy.app.DAILY_REMINDER";
    private static final String CHANNEL = "cashy_due";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            scheduleFromPrefs(context);
            return;
        }
        try {
            show(context);
        } catch (Exception ignored) {
        }
    }

    static void scheduleFromPrefs(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        schedule(c, p.getBoolean("on", false));
    }

    static void schedule(Context c, boolean on) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        Intent i = new Intent(c, ReminderReceiver.class);
        i.setAction(ACTION_DAILY);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (!on) {
            am.cancel(pi);
            return;
        }
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 9);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        if (cal.before(Calendar.getInstance())) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        am.setInexactRepeating(AlarmManager.RTC, cal.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
    }

    private static String dateStr(int plusDays) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, plusDays);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    private static void show(Context c) throws Exception {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!p.getBoolean("on", false)) {
            return;
        }
        JSONObject o = new JSONObject(p.getString("json", "{}"));
        JSONArray arr = o.optJSONArray("items");
        if (arr == null) {
            return;
        }
        String limit = dateStr(p.getInt("days", 3));
        List<String> lines = new ArrayList<String>();
        for (int k = 0; k < arr.length(); k++) {
            JSONObject it = arr.getJSONObject(k);
            if (it.optString("d", "9999").compareTo(limit) <= 0) {
                lines.add(it.optString("t"));
            }
        }
        if (lines.isEmpty()) {
            return;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Cashy", NotificationManager.IMPORTANCE_DEFAULT));
            b = new Notification.Builder(c, CHANNEL);
        } else {
            b = new Notification.Builder(c);
        }
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 2, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.InboxStyle style = new Notification.InboxStyle();
        for (int k = 0; k < lines.size() && k < 6; k++) {
            style.addLine(lines.get(k));
        }
        b.setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(o.optString("title", "Cashy"))
                .setContentText(lines.get(0) + (lines.size() > 1 ? "  +" + (lines.size() - 1) : ""))
                .setStyle(style)
                .setAutoCancel(true)
                .setContentIntent(pi);
        nm.notify(2001, b.build());
    }
}
