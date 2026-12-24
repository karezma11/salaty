package com.salah.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** وقت منبّه الفجر، وسؤال «صحيت؟»، وزراير الإشعارات بتاعتهم. */
public class WakeReceiver extends BroadcastReceiver {

    static final String RING = "com.salah.app.WAKE_RING", CHECK = "com.salah.app.WAKE_CHECK",
            STOP = "com.salah.app.WAKE_STOP", SNOOZE = "com.salah.app.WAKE_SNOOZE",
            AWAKE = "com.salah.app.WAKE_AWAKE";
    static final String EXTRA_DUE = "due", EXTRA_KIND = "kind";

    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (action == null) return;
        try {
            switch (action) {
                case RING:
                    int kind = intent.getIntExtra(EXTRA_KIND, WakeAlarm.NORMAL);
                    if (kind == WakeAlarm.TRIAL) {
                        ring(c, kind);
                        return;
                    }
                    long due = intent.getLongExtra(EXTRA_DUE, 0);
                    // بكرة الأول: لو أي حاجة بعد كده فشلت المنبّه الجاي متجدول
                    WakeAlarm.schedule(c);
                    if (WakeAlarm.on(c)) onTime(c, due);
                    break;
                case CHECK:
                    check(c, intent.getIntExtra(EXTRA_KIND, WakeAlarm.NONE) == WakeAlarm.LAST);
                    break;
                case STOP:
                    WakeAlarm.stop(c);
                    break;
                case SNOOZE:
                    WakeAlarm.snooze(c);
                    break;
                case AWAKE:
                    WakeAlarm.awake(c);
                    break;
                default:
                    break;
            }
        } catch (RuntimeException e) {
            AdhanCheck.record(c, "خطأ في منبّه الفجر (" + e.getClass().getSimpleName() + ")");
        }
    }

    private static void onTime(Context c, long due) {
        long now = System.currentTimeMillis(), fajr = WakeAlarm.window(c)[0];
        if (!WakeAlarm.shouldRing(now, due, fajr) || WakeAlarm.prayed(c, fajr)) return;
        // الأذان شغّال: هو اللي بيصحّي، والمنبّه يسأل بعده بس
        if (AdhanService.isOn()) WakeAlarm.askLater(c);
        else ring(c, WakeAlarm.NORMAL);
    }

    private static void check(Context c, boolean again) {
        boolean open = !again || WakeAlarm.unanswered(c);
        WakeAlarm.awake(c);
        long now = System.currentTimeMillis(), fajr = WakeAlarm.window(c)[0];
        if (!open || !WakeAlarm.on(c) || WakeService.isOn() || WakeAlarm.prayed(c, fajr)
                || !WakeAlarm.shouldRing(now, now, fajr)) {
            return;
        }
        if (again) ring(c, WakeAlarm.LAST);
        else WakeAlarm.ask(c);
    }

    private static void ring(Context c, int kind) {
        // السحور لو لسه بيرنّ: الشاشة واحدة، و«إيقاف» لازم يسكّت الاتنين
        android.app.NotificationManager nm =
                c.getSystemService(android.app.NotificationManager.class);
        if (nm != null) nm.cancel(ExtraReceiver.ID_SUHOOR);
        // منبّه شغّال فعلًا مايتحوّلش لتجربة
        if (!WakeService.isOn()) WakeAlarm.setRinging(c, kind);
        try {
            c.startForegroundService(new Intent(c, WakeService.class));
        } catch (RuntimeException e) {
            WakeAlarm.fallback(c, e);
        }
    }
}
