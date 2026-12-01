package ru.sip.reminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

public class BootReceiver extends BroadcastReceiver {
    private static final String PREFS = "sip_reminders";
    private static final String KEY_ITEMS = "items";

    @Override public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) &&
                !"android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(intent.getAction())) return;
        try {
            JSONArray items = new JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, "[]"));
            AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                long time = item.getLong("time");
                if (time <= System.currentTimeMillis()) continue;
                String id = item.getString("id");
                Intent alarm = new Intent(context, ReminderReceiver.class);
                alarm.putExtra("id", id);
                alarm.putExtra("title", item.getString("title"));
                alarm.putExtra("description", item.optString("description", ""));
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
                PendingIntent pending = PendingIntent.getBroadcast(context, id.hashCode(), alarm, flags);
                if (Build.VERSION.SDK_INT >= 31 && manager.canScheduleExactAlarms()) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending);
                } else {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending);
                }
            }
        } catch (Exception ignored) { }
    }
}
