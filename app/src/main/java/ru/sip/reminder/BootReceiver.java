package ru.sip.reminder;

import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent) {
        if(!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())&&!"android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(intent.getAction()))return;
        try {
            JSONArray items=new JSONArray(context.getSharedPreferences("sip_reminders",Context.MODE_PRIVATE).getString("items","[]"));
            AlarmManager manager=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
            for(int n=0;n<items.length();n++){
                JSONObject item=items.getJSONObject(n);
                if(!"task".equals(item.optString("kind","task"))||item.optBoolean("archived",false)||item.optLong("completedAt",0)>0)continue;
                long time=item.optLong("time",0);boolean daily=item.optBoolean("daily",false);
                if(daily&&time<=System.currentTimeMillis()){
                    java.util.Calendar next=java.util.Calendar.getInstance();next.setTimeInMillis(time);
                    java.util.Calendar now=java.util.Calendar.getInstance();
                    next.set(java.util.Calendar.YEAR,now.get(java.util.Calendar.YEAR));next.set(java.util.Calendar.MONTH,now.get(java.util.Calendar.MONTH));next.set(java.util.Calendar.DAY_OF_MONTH,now.get(java.util.Calendar.DAY_OF_MONTH));
                    if(next.getTimeInMillis()<=System.currentTimeMillis())next.add(java.util.Calendar.DAY_OF_MONTH,1);
                    time=next.getTimeInMillis();
                }
                if(time<=System.currentTimeMillis())continue;
                String id=item.optString("id");Intent alarm=new Intent(context,ReminderReceiver.class);
                alarm.putExtra("id",id);alarm.putExtra("title",item.optString("title","Напоминание"));alarm.putExtra("description",item.optString("description",""));
                int flags=PendingIntent.FLAG_UPDATE_CURRENT;if(Build.VERSION.SDK_INT>=23)flags|=PendingIntent.FLAG_IMMUTABLE;
                PendingIntent pending=PendingIntent.getBroadcast(context,id.hashCode(),alarm,flags);
                if(Build.VERSION.SDK_INT>=31&&manager.canScheduleExactAlarms())manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,pending);
                else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,pending);
            }
        }catch(Exception ignored){}
    }
}