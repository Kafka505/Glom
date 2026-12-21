package com.kafka505.app;
import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/**
 * v21: announcements from Mohamed, without an app update.
 * announcement.json at the repo root carries {id,title_ar,title_en,
 * body_ar,body_en} with a {name} placeholder. The app checks on launch
 * (MainActivity bridge) and roughly every 6 hours in the background
 * (inexact repeating alarm). A new unseen id posts ONE native
 * notification (personalized with the Settings name + app language,
 * synced into prefs by the WebView on every save); tapping it opens
 * Glom to the in-app announcement dialog. Dismissing the dialog marks
 * the id seen forever — same id never re-notifies or re-shows.
 */
public class AnnouncementReceiver extends BroadcastReceiver {
    static final String URL="https://raw.githubusercontent.com/Kafka505/Luma/main/announcement.json";
    static final int NOTIF_ID=990021;
    static final long INTERVAL=6L*60*60*1000;
    private static volatile boolean busy=false;

    static SharedPreferences prefs(Context c){
        return c.getSharedPreferences("announcements",Context.MODE_PRIVATE);
    }
    static void ensureChannel(Context c){
        if(Build.VERSION.SDK_INT>=26){
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm!=null){
                NotificationChannel ch=new NotificationChannel(
                    "announcements","Glom announcements",NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("Messages from Mohamed about Glom");
                nm.createNotificationChannel(ch);
            }
        }
    }
    private static PendingIntent alarmPi(Context c){
        Intent in=new Intent(c,AnnouncementReceiver.class);
        return PendingIntent.getBroadcast(c,NOTIF_ID,in,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    /** Cheap ~6h background check; inexact so it batches with other work. */
    static void schedulePeriodic(Context c){
        try{
            AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
            if(am==null)return;
            long now=System.currentTimeMillis();
            long next=prefs(c).getLong("nextPeriodic",0);
            if(next<=now){ next=now+INTERVAL;
                prefs(c).edit().putLong("nextPeriodic",next).apply(); }
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP,next,INTERVAL,alarmPi(c));
        }catch(Exception ignored){}
    }
    static String personalize(Context c,String template){
        String name=prefs(c).getString("name","");
        if(name==null)name="";
        return template==null?"":template.replace("{name}",name.trim());
    }
    private static String pick(Context c,JSONObject o,String key){
        boolean ar="ar".equals(prefs(c).getString("lang","ar"));
        String v=o.optString(key+(ar?"_ar":"_en"),"");
        if(v.isEmpty())v=o.optString(key+(ar?"_en":"_ar"),"");
        return v;
    }
    static void showNotification(Context c,JSONObject o){
        ensureChannel(c);
        String title=personalize(c,pick(c,o,"title"));
        String body=personalize(c,pick(c,o,"body"));
        if(title.isEmpty())title="Glom";
        Intent open=new Intent(c,MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        open.putExtra("openAnnouncement",o.optString("id",""));
        PendingIntent pi=PendingIntent.getActivity(c,NOTIF_ID,open,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26
            ?new Notification.Builder(c,"announcements"):new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_dialog_info)
         .setContentTitle(title).setContentText(body)
         .setStyle(new Notification.BigTextStyle().bigText(body))
         .setContentIntent(pi).setAutoCancel(true)
         .setDefaults(Notification.DEFAULT_ALL);
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm!=null)nm.notify(NOTIF_ID,b.build());
    }
    interface Callback{ void onResult(JSONObject announcementOrNull); }

    /**
     * Fetch announcement.json (cache-busted). If it carries a new unseen
     * id, store it as pending; when fromBackground, also post the
     * notification once for that id. Callback (may be null) receives the
     * pending announcement to show in-app, or null when there is nothing
     * new / the fetch failed.
     */
    static void check(final Context ctx,final boolean fromBackground,final Callback cb){
        final Context c=ctx.getApplicationContext();
        if(busy){ if(cb!=null)cb.onResult(pending(c)); return; }
        busy=true;
        new Thread(()->{
            JSONObject result=null;
            try{
                HttpURLConnection conn=(HttpURLConnection)
                    new URL(URL+"?t="+System.currentTimeMillis()).openConnection();
                conn.setConnectTimeout(4000); conn.setReadTimeout(5000);
                conn.setRequestProperty("User-Agent","Glom-Announcements");
                conn.setRequestProperty("Cache-Control","no-cache");
                if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode());
                InputStream is=conn.getInputStream();
                ByteArrayOutputStream bos=new ByteArrayOutputStream();
                byte[] buf=new byte[8192]; int n; long tot=0;
                while((n=is.read(buf))>0){ tot+=n;
                    if(tot>256*1024)throw new IOException("too large");
                    bos.write(buf,0,n); }
                is.close(); conn.disconnect();
                JSONObject o=new JSONObject(new String(bos.toByteArray(),StandardCharsets.UTF_8));
                String id=o.optString("id","").trim();
                SharedPreferences sp=prefs(c);
                if(!id.isEmpty()&&!id.equals(sp.getString("seenId",""))){
                    sp.edit().putString("pending",o.toString()).apply();
                    result=o;
                    if(fromBackground&&!id.equals(sp.getString("notifiedId",""))){
                        showNotification(c,o);
                        sp.edit().putString("notifiedId",id).apply();
                    }
                }else{
                    // seen (or empty) announcement: drop any stale pending copy
                    sp.edit().remove("pending").apply();
                }
            }catch(Exception ignored){
                result=pending(c); // offline: a stored pending one can still show
            }finally{ busy=false; }
            if(cb!=null)cb.onResult(result);
        }).start();
    }
    /** v22: fetch the latest announcement regardless of seen state
     *  (Settings -> Messages from Mohamed). Never marks anything seen
     *  and never notifies; the dialog dismiss path owns seen-marking. */
    static void fetchLatest(final Context ctx,final Callback cb){
        final Context c=ctx.getApplicationContext();
        new Thread(()->{
            JSONObject result=null;
            try{
                HttpURLConnection conn=(HttpURLConnection)
                    new URL(URL+"?t="+System.currentTimeMillis()).openConnection();
                conn.setConnectTimeout(8000); conn.setReadTimeout(10000);
                conn.setRequestProperty("User-Agent","Glom-Announcements");
                conn.setRequestProperty("Cache-Control","no-cache");
                if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode());
                InputStream is=conn.getInputStream();
                ByteArrayOutputStream bos=new ByteArrayOutputStream();
                byte[] buf=new byte[8192]; int n; long tot=0;
                while((n=is.read(buf))>0){ tot+=n;
                    if(tot>256*1024)throw new IOException("too large");
                    bos.write(buf,0,n); }
                is.close(); conn.disconnect();
                result=new JSONObject(new String(bos.toByteArray(),StandardCharsets.UTF_8));
            }catch(Exception ignored){
                result=pending(c);
            }
            if(cb!=null)cb.onResult(result);
        }).start();
    }
    static JSONObject pending(Context c){
        try{
            String p=prefs(c).getString("pending","");
            if(p==null||p.isEmpty())return null;
            JSONObject o=new JSONObject(p);
            if(o.optString("id","").equals(prefs(c).getString("seenId","")))return null;
            return o;
        }catch(Exception e){ return null; }
    }
    static void markSeen(Context c,String id){
        if(id==null||id.isEmpty())return;
        prefs(c).edit().putString("seenId",id).remove("pending").apply();
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm!=null)nm.cancel(NOTIF_ID);
    }
    @Override public void onReceive(Context c,Intent in){
        prefs(c).edit().putLong("nextPeriodic",System.currentTimeMillis()+INTERVAL).apply();
        // ~6h background tick: notify once per new id, nothing else.
        final PendingResult pr=goAsync();
        check(c,true,o->{ try{pr.finish();}catch(Exception ignored){} });
    }
}
