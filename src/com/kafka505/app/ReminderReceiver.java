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
    static final int TIMER_ID=990001;
    private static PendingIntent alarmPi(Context c,int id,String title,String body){
        Intent in=new Intent(c,ReminderReceiver.class);
        in.putExtra("id",id); in.putExtra("title",title); in.putExtra("body",body);
        return PendingIntent.getBroadcast(c,id,in,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private static void setAlarm(Context c,long at,PendingIntent pi){
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi);
        if(at<=System.currentTimeMillis()+500) return;
        boolean exact=false;
        if(Build.VERSION.SDK_INT>=31){
            try{ exact=am.canScheduleExactAlarms(); }catch(Exception ignored){}
        }else exact=true;
        try{
            if(exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
        }catch(SecurityException e){
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
        }
    }
    static void scheduleAll(Context c,String json){
        try{
            AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            JSONArray arr=new JSONArray(json);
            java.util.HashSet<Integer> keep=new java.util.HashSet<>();
            for(int i=0;i<arr.length();i++){
                JSONObject o=arr.optJSONObject(i);
                if(o!=null)keep.add(o.optInt("id",i+1));
            }
            // Cancel every alarm from the previous list that is no longer
            // wanted (homework done or deleted) — including any already
            // shown notification for it. v17: the previous list is read
            // BEFORE it is overwritten below.
            try{
                String prev=c.getSharedPreferences("reminders",Context.MODE_PRIVATE).getString("list","[]");
                JSONArray old=new JSONArray(prev);
                for(int i=0;i<old.length();i++){
                    JSONObject oo=old.optJSONObject(i); if(oo==null)continue;
                    int oid=oo.optInt("id",i+1);
                    if(!keep.contains(oid)){
                        am.cancel(alarmPi(c,oid,"",""));
                        if(nm!=null) nm.cancel(oid);
                    }
                }
            }catch(Exception ignored){}
            for(int i=0;i<arr.length();i++){
                try{
                    JSONObject o=arr.optJSONObject(i); if(o==null)continue;
                    int id=o.optInt("id",i+1); long at=o.optLong("at",0);
                    setAlarm(c,at,alarmPi(c,id,o.optString("title","Glom"),o.optString("body","")));
                }catch(Exception ignored){}
            }
            c.getSharedPreferences("reminders",Context.MODE_PRIVATE).edit().putString("list",json).apply();
        }catch(Exception e){}
    }
    // v17: focus-timer completion alarm — fires even if Glom is closed.
    static void scheduleTimer(Context c,long at,String title,String body){
        try{
            c.getSharedPreferences("timer",Context.MODE_PRIVATE).edit()
                .putLong("at",at).putString("title",title).putString("body",body).apply();
            setAlarm(c,at,alarmPi(c,TIMER_ID,title,body));
        }catch(Exception e){}
    }
    static void cancelTimer(Context c){
        try{
            c.getSharedPreferences("timer",Context.MODE_PRIVATE).edit().clear().apply();
            AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
            am.cancel(alarmPi(c,TIMER_ID,"",""));
        }catch(Exception e){}
    }
    static void rearmTimer(Context c){
        try{
            android.content.SharedPreferences sp=c.getSharedPreferences("timer",Context.MODE_PRIVATE);
            long at=sp.getLong("at",0);
            if(at>System.currentTimeMillis())
                setAlarm(c,at,alarmPi(c,TIMER_ID,sp.getString("title","Glom"),sp.getString("body","")));
        }catch(Exception e){}
    }
    @Override public void onReceive(Context c,Intent in){
        show(c,in.getIntExtra("id",1),in.getStringExtra("title"),in.getStringExtra("body"));
    }
}
