package com.kafka505.app;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import org.json.JSONArray;

public class GlomWidgetProvider extends AppWidgetProvider {
    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids){
        for(int id:ids) updateOne(ctx,mgr,id);
    }
    public static void refreshAll(Context ctx){
        try{
            AppWidgetManager mgr=AppWidgetManager.getInstance(ctx);
            int[] ids=mgr.getAppWidgetIds(new ComponentName(ctx,GlomWidgetProvider.class));
            for(int id:ids) updateOne(ctx,mgr,id);
        }catch(Exception ignored){}
    }
    private static void updateOne(Context ctx, AppWidgetManager mgr, int id){
        RemoteViews v=new RemoteViews(ctx.getPackageName(),R.layout.widget_glom);
        SharedPreferences sp=ctx.getSharedPreferences("widget",Context.MODE_PRIVATE);
        String[] lines={"مفيش واجبات النهاردة، ارتاح 🖤","افتح Glom وظبط جدولك","🔥 0"};
        try{
            JSONArray a=new JSONArray(sp.getString("lines","[]"));
            for(int i=0;i<Math.min(3,a.length());i++) lines[i]=a.optString(i,lines[i]);
        }catch(Exception ignored){}
        v.setTextViewText(R.id.widget_line1,lines[0]);
        v.setTextViewText(R.id.widget_line2,lines[1]);
        v.setTextViewText(R.id.widget_line3,lines[2]);
        Intent open=new Intent(ctx,MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi=PendingIntent.getActivity(ctx,0,open,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.widget_root,pi);
        mgr.updateAppWidget(id,v);
    }
}
