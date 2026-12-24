package com.salah.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** تذكير بالصيام المستحب بكرة. */
public class FastingReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Scheduler.scheduleFasting(context);
        if (!Prefs.fastingReminder(context)) return;

        // نفس حساب الرئيسية: كان هنا بيقترح صيام ١٣ ذو الحجة (تشريق) ويوم العيد لو اتنين أو خميس
        Hijri.Date tomorrow = Hijri.plusDays(context, 1);
        String reason = Hijri.fastingReason(context, 1);
        if (reason == null) return;
        Notifications.show(context, Notifications.CH_REMINDER, 40,
                "صيام مستحب بكرة", "بكرة " + reason + " — " + tomorrow.text());
    }
}
