package com.kafka505.app;
import android.content.*;
public class BootReceiver extends BroadcastReceiver{
    @Override public void onReceive(Context c,Intent in){
        String json=c.getSharedPreferences("reminders",Context.MODE_PRIVATE).getString("list","[]");
        ReminderReceiver.scheduleAll(c,json);
        AdhkarReceiver.scheduleAll(c);
        ReminderReceiver.rearmTimer(c);
        AnnouncementReceiver.schedulePeriodic(c);
    }
}
