package com.salah.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** «قربت الإقامة»، ونهاية العدّ للإقامة (الإشعار الدائم والويدجت بيرجعوا للصلاة الجاية). */
public class IqamaReceiver extends BroadcastReceiver {

    static final String EXTRA_SOON = "soon";
    static final int NOTIF_ID = 31;

    @Override
    public void onReceive(Context context, Intent intent) {
        int prayer = intent.getIntExtra("prayer", PrayerTimes.FAJR);
        if (intent.getBooleanExtra(EXTRA_SOON, false)) {
            boolean prayed = PrayerLog.stateOn(context, Progress.dayKey(0), prayer)
                    != PrayerLog.NOT_PRAYED;
            if (!prayed && Prefs.iqamaNotify(context)
                    && Prefs.adhanMode(context, prayer) != Prefs.MODE_OFF) {
                Notifications.show(context, Notifications.CH_REMINDER, NOTIF_ID,
                        "قربت إقامة صلاة " + PrayerTimes.NAMES[prayer],
                        "حسب الوقت اللي محدده لمسجدك · تقدر تغيّره من الإعدادات");
            }
            return;
        }
        android.app.NotificationManager nm =
                context.getSystemService(android.app.NotificationManager.class);
        if (nm != null) nm.cancel(NOTIF_ID);
        Scheduler.scheduleIqama(context);
        Notifications.updateTimes(context);
    }
}
