package com.kafka505.app;
import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;

public class ReminderReceiver extends BroadcastReceiver {
    static void ensureChannel(Context c){
        if(Build.VERSION.SDK_INT>=26){
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel ch=new NotificationChannel("homework","Homework reminders",NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Glom homework and study reminders");
            nm.createNotificationChannel(ch);
        }
    }
    static void show(Context c,int id,String title,String body){
        ensureChannel(c);
        Intent open=new Intent(c,MainActivity.class); open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi=PendingIntent.getActivity(c,id,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"homework"):new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body)
         .setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true)
         .setDefaults(Notification.DEFAULT_ALL);
        ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id,b.build());
    }
    static void scheduleAll(Context c,String json){
        try{
            AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
            // Cancel every alarm from the previous list first (also clears v1 alarms after the v2 data wipe).
            try{
                String prev=c.getSharedPreferences("reminders",Context.MODE_PRIVATE).getString("list","[]");
                JSONArray old=new JSONArray(prev);
                for(int i=0;i<old.length();i++){
                    int oid=old.getJSONObject(i).optInt("id",i+1);
                    Intent oi=new Intent(c,ReminderReceiver.class);
                    PendingIntent opi=PendingIntent.getBroadcast(c,oid,oi,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                    am.cancel(opi);
                }
            }catch(Exception ignored){}
            c.getSharedPreferences("reminders",Context.MODE_PRIVATE).edit().putString("list",json).apply();
            JSONArray arr=new JSONArray(json);
            for(int i=0;i<arr.length();i++){
                JSONObject o=arr.getJSONObject(i);
                int id=o.optInt("id",i+1); long at=o.optLong("at",0);
                Intent in=new Intent(c,ReminderReceiver.class);
                in.putExtra("id",id); in.putExtra("title",o.optString("title","Glom")); in.putExtra("body",o.optString("body",""));
                PendingIntent pi=PendingIntent.getBroadcast(c,id,in,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                am.cancel(pi);
                if(at>System.currentTimeMillis()+5000){
                    // Inexact alarm: no exact-alarm permission needed; may fire a few minutes late.
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
                }
            }
        }catch(Exception e){}
    }
    @Override public void onReceive(Context c,Intent in){
        show(c,in.getIntExtra("id",1),in.getStringExtra("title"),in.getStringExtra("body"));
    }
}
