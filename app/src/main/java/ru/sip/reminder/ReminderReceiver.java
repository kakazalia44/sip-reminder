package ru.sip.reminder;

import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;

public class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        String id=intent.getStringExtra("id");
        String title=intent.getStringExtra("title");
        String description=intent.getStringExtra("description");
        boolean daily=false; long originalTime=0; boolean valid=false;
        try {
            JSONArray items=new JSONArray(context.getSharedPreferences("sip_reminders",Context.MODE_PRIVATE).getString("items","[]"));
            for(int n=0;n<items.length();n++){
                JSONObject item=items.getJSONObject(n);
                if(item.optString("id").equals(id)){
                    valid=!item.optBoolean("archived",false)&&item.optLong("completedAt",0)==0;
                    daily=item.optBoolean("daily",false);originalTime=item.optLong("time",0);
                    title=item.optString("title",title);description=item.optString("description",description);
                    break;
                }
            }
        } catch(Exception ignored) {}
        if(!valid)return;
        if(title==null||title.trim().isEmpty())title="Напоминание";
        Intent open=new Intent(context,MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int requestCode=id==null?title.hashCode():id.hashCode();
        int flags=PendingIntent.FLAG_UPDATE_CURRENT;
        if(Build.VERSION.SDK_INT>=23)flags|=PendingIntent.FLAG_IMMUTABLE;
        PendingIntent content=PendingIntent.getActivity(context,requestCode,open,flags);
        Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(context,"sip_reminders"):new Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title)
            .setContentText(description==null||description.isEmpty()?"Время выполнить задуманное":description)
            .setStyle(new Notification.BigTextStyle().bigText(description==null||description.isEmpty()?"Время выполнить задуманное":description))
            .setAutoCancel(true).setContentIntent(content).setPriority(Notification.PRIORITY_HIGH);
        NotificationManager manager=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        manager.notify(requestCode,builder.build());
        if(daily&&originalTime>0){
            java.util.Calendar next=java.util.Calendar.getInstance();
            next.setTimeInMillis(originalTime);
            java.util.Calendar now=java.util.Calendar.getInstance();
            next.set(java.util.Calendar.YEAR,now.get(java.util.Calendar.YEAR));
            next.set(java.util.Calendar.MONTH,now.get(java.util.Calendar.MONTH));
            next.set(java.util.Calendar.DAY_OF_MONTH,now.get(java.util.Calendar.DAY_OF_MONTH));
            next.add(java.util.Calendar.DAY_OF_MONTH,1);
            Intent again=new Intent(context,ReminderReceiver.class);
            again.putExtra("id",id);again.putExtra("title",title);again.putExtra("description",description);
            int af=PendingIntent.FLAG_UPDATE_CURRENT;if(Build.VERSION.SDK_INT>=23)af|=PendingIntent.FLAG_IMMUTABLE;
            PendingIntent alarm=PendingIntent.getBroadcast(context,requestCode,again,af);
            AlarmManager am=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
            if(Build.VERSION.SDK_INT>=31&&am.canScheduleExactAlarms())am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),alarm);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),alarm);
        }
    }
}