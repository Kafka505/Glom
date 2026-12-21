package com.kafka505.app;
import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.util.Calendar;

/**
 * v14: daily adhkar reminders.
 * 06:00 morning adhkar, 12:00 salawat verse, 20:00 evening adhkar
 * (times editable + each toggleable from Settings), plus extra Friday
 * salawat at 10:00 and 16:00. Each alarm reschedules its next occurrence
 * when it fires; BootReceiver re-arms everything after a reboot.
 * Exact alarms are used when the platform permits them (USE_EXACT_ALARM
 * on API 33+, or a user-granted SCHEDULE_EXACT_ALARM on API 31-32);
 * otherwise we fall back to inexact setAndAllowWhileIdle, which needs no
 * permission and may fire a few minutes late rather than not at all.
 */
public class AdhkarReceiver extends BroadcastReceiver {
    static final String VERSE="إِنَّ اللَّهَ وَمَلَائِكَتَهُ يُصَلُّونَ عَلَى النَّبِيِّ ۚ يَا أَيُّهَا الَّذِينَ آمَنُوا صَلُّوا عَلَيْهِ وَسَلِّمُوا تَسْلِيمًا";
    // kind, request id
    private static final String[] KINDS={"morning","salawat","evening","friday1","friday2"};
    private static final int[] IDS={9101,9102,9103,9104,9105};

    static JSONObject config(Context c){
        try{
            String raw=c.getSharedPreferences("adhkar",Context.MODE_PRIVATE).getString("config","{}");
            return new JSONObject(raw);
        }catch(Exception e){ return new JSONObject(); }
    }
    static void saveConfig(Context c,String json){
        c.getSharedPreferences("adhkar",Context.MODE_PRIVATE).edit().putString("config",json).apply();
        scheduleAll(c);
    }
    static void ensureChannel(Context c){
        if(Build.VERSION.SDK_INT>=26){
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel ch=new NotificationChannel("adhkar","Adhkar reminders",NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Glom morning/evening adhkar and salawat reminders");
            nm.createNotificationChannel(ch);
        }
    }
    private static int[] parseTime(String t,int dh,int dm){
        try{
            String[] p=t.split(":");
            int h=Integer.parseInt(p[0].trim()),m=Integer.parseInt(p[1].trim());
            if(h<0||h>23||m<0||m>59)throw new Exception();
            return new int[]{h,m};
        }catch(Exception e){ return new int[]{dh,dm}; }
    }
    /** Next occurrence strictly in the future. dow<0 = daily, else Calendar day-of-week. */
    private static long nextAt(int hour,int minute,int dow){
        Calendar cal=Calendar.getInstance();
        cal.set(Calendar.SECOND,0); cal.set(Calendar.MILLISECOND,0);
        cal.set(Calendar.HOUR_OF_DAY,hour); cal.set(Calendar.MINUTE,minute);
        long now=System.currentTimeMillis();
        if(dow<0){
            if(cal.getTimeInMillis()<=now)cal.add(Calendar.DAY_OF_YEAR,1);
        }else{
            while(cal.get(Calendar.DAY_OF_WEEK)!=dow||cal.getTimeInMillis()<=now)
                cal.add(Calendar.DAY_OF_YEAR,1);
        }
        return cal.getTimeInMillis();
    }
    private static PendingIntent pending(Context c,int idx){
        Intent in=new Intent(c,AdhkarReceiver.class);
        in.putExtra("kind",KINDS[idx]);
        return PendingIntent.getBroadcast(c,IDS[idx],in,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void scheduleAll(Context c){
        try{
            if(!c.getSharedPreferences("adhkar",Context.MODE_PRIVATE).contains("config"))return;
            ensureChannel(c);
            AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
            JSONObject cfg=config(c);
            boolean exactOk=Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms();
            // kind -> enabled, time, dow
            Object[][] plan={
                {cfg.optBoolean("morningOn",true), parseTime(cfg.optString("morningTime","06:00"),6,0), -1},
                {cfg.optBoolean("salawatOn",true), parseTime(cfg.optString("salawatTime","12:00"),12,0), -1},
                {cfg.optBoolean("eveningOn",true), parseTime(cfg.optString("eveningTime","20:00"),20,0), -1},
                {cfg.optBoolean("fridayOn",true),  new int[]{10,0}, Calendar.FRIDAY},
                {cfg.optBoolean("fridayOn",true),  new int[]{16,0}, Calendar.FRIDAY},
            };
            for(int i=0;i<KINDS.length;i++){
                PendingIntent pi=pending(c,i);
                am.cancel(pi);
                if(!(Boolean)plan[i][0])continue;
                int[] hm=(int[])plan[i][1];
                long at=nextAt(hm[0],hm[1],(Integer)plan[i][2]);
                try{
                    if(exactOk)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
                    else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
                }catch(SecurityException se){
                    // Exact-alarm permission revoked between check and set: stay inexact, never crash.
                    try{am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);}catch(Exception ignored){}
                }
            }
        }catch(Exception ignored){}
    }
    static void show(Context c,String kind){
        ensureChannel(c);
        boolean en="en".equals(config(c).optString("lang","ar"));
        String title,body,open;
        if("morning".equals(kind)){
            title=en?"🌅 Morning adhkar":"🌅 أذكار الصباح";
            body=en?"Good morning, start your day with the morning adhkar 🤍":"صباح الخير يا بطل، ابدأ يومك بأذكار الصباح 🤍";
            open="morning";
        }else if("evening".equals(kind)){
            title=en?"🌙 Evening adhkar":"🌙 أذكار المساء";
            body=en?"Good evening, end your day with the evening adhkar 🤍":"مساء الخير، اختم يومك بأذكار المساء 🤍";
            open="evening";
        }else if(kind!=null&&kind.startsWith("friday")){
            title=en?"🤍 Blessed Friday":"🤍 جمعة مباركة";
            body=VERSE;
            open="morning";
        }else{
            title=en?"🤍 Salawat on the Prophet ﷺ":"🤍 الصلاة على النبي ﷺ";
            body=VERSE;
            open=(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)<12)?"morning":"evening";
        }
        Intent openIntent=new Intent(c,MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        openIntent.putExtra("openAdhkar",open);
        int id=9200+Math.abs(kind==null?0:kind.hashCode()%100);
        PendingIntent pi=PendingIntent.getActivity(c,id,openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26
            ?new Notification.Builder(c,"adhkar"):new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_dialog_info)
         .setContentTitle(title).setContentText(body)
         .setStyle(new Notification.BigTextStyle().bigText(body))
         .setContentIntent(pi).setAutoCancel(true)
         .setDefaults(Notification.DEFAULT_ALL);
        ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id,b.build());
    }
    @Override public void onReceive(Context c,Intent in){
        String kind=in.getStringExtra("kind");
        show(c,kind);
        scheduleAll(c); // arm the next occurrence
    }
}
