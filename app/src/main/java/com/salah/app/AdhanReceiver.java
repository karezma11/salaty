package com.salah.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** يشتغل وقت الصلاة: يبدأ تشغيل الأذان ويجدول الصلاة اللي بعدها. */
public class AdhanReceiver extends BroadcastReceiver {

    /** «جرّب الأذان والشاشة مقفولة» من الإعدادات: نفس الطريق من غير جدولة ولا كتم. */
    public static final String EXTRA_TEST = "test";
    /** وقت الأذان الأصلي بالمللي (لحارس الأذان، ولو النظام أخّر التنبيه). */
    static final String EXTRA_DUE = "due";

    /** بعد كده الأذان بيبقى فات وقته: إشعار مكتوب من غير صوت. */
    static final long TOO_LATE = 15 * 60000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        int prayer = intent.getIntExtra("prayer", PrayerTimes.FAJR);
        boolean test = intent.getBooleanExtra(EXTRA_TEST, false);
        long now = System.currentTimeMillis();
        long due = intent.getLongExtra(EXTRA_DUE, 0);
        if (!test && due > 0 && !AdhanGuard.fired(context, prayer, due)) return;
        long late = due > 0 ? now - due : 0;
        // سجل «فحص الأذان»: لو السطر ده مش موجود يبقى النظام ماصحّاش التطبيق خالص
        AdhanCheck.record(context, (test ? "تجربة: " : "")
                + "وصل تنبيه " + PrayerTimes.NAMES[prayer]
                + (late > 60000L ? " متأخر " + late / 60000L + " دقيقة" : ""));
        if (!test && prayer == PrayerTimes.FAJR) {
            // منبّه السحور لو لسه بيرنّ مايغطّيش على الأذان
            android.app.NotificationManager nm =
                    context.getSystemService(android.app.NotificationManager.class);
            if (nm != null) nm.cancel(ExtraReceiver.ID_SUHOOR);
        }
        int mode = Prefs.adhanMode(context, prayer);
        boolean tooLate = !test && late > TOO_LATE;
        if (tooLate && mode != Prefs.MODE_OFF) {
            // الموبايل كان نايم وصحّى التطبيق متأخر: أذان في غير وقته يلخبط
            GuardLog.Entry current = new GuardLog.Entry(due, prayer, mode, now, 0);
            if (AdhanGuard.stillTime(context, current)) {
                Notifications.show(context, Notifications.CH_REMINDER, 20,
                        "وقت " + PrayerTimes.NAMES[prayer] + " دخل من "
                                + Ui.arabicDigits(late / 60000L) + " دقيقة",
                        "الموبايل أخّر التنبيه. افتح «حارس الأذان» من الإعدادات تعرف السبب");
            }
            mode = Prefs.MODE_OFF;
        }
        if (!test && mode == Prefs.MODE_ADHAN && SoundFocus.inCall(context)) {
            // الأذان مايطلعش فوق المكالمة: إشعار مكتوب بس
            AdhanCheck.record(context, "فيه مكالمة: الأذان بقى إشعار من غير صوت");
            mode = Prefs.MODE_NOTIFY;
        }
        if (!test && mode == Prefs.MODE_NOTIFY) {
            // قناة الأذان من غير صوت: إشعار يبان فوق من غير ما يعمل صوت
            Notifications.show(context, Notifications.CH_ADHAN, 20,
                    "حان الآن موعد صلاة " + PrayerTimes.NAMES[prayer], Prefs.city(context));
            AdhanGuard.result(context, prayer, due, GuardLog.NOTIFIED);
        }
        if (test || mode == Prefs.MODE_ADHAN) {
            Intent service = new Intent(context, AdhanService.class)
                    .putExtra("prayer", prayer)
                    .putExtra(EXTRA_DUE, due)
                    .putExtra(EXTRA_TEST, test);
            try {
                context.startForegroundService(service);
            } catch (RuntimeException e) {
                // النظام منع التشغيل في الخلفية: نكتفي بإشعار مكتوب
                AdhanCheck.record(context, "النظام منع تشغيل الأذان في الخلفية ("
                        + e.getClass().getSimpleName() + ")");
                Notifications.show(context, Notifications.CH_REMINDER, 20,
                        "حان الآن موعد صلاة " + PrayerTimes.NAMES[prayer], Prefs.city(context));
                AdhanGuard.result(context, prayer, due, GuardLog.BLOCKED);
            }
        }
        if (test) return;
        if (!tooLate) Silence.start(context);
        Scheduler.scheduleAdhan(context);
        Scheduler.scheduleIqama(context);
        Scheduler.schedulePreAdhan(context);
        // السحور والإفطار والكهف كانوا بيتجدولوا لما التطبيق يتفتح بس
        Scheduler.scheduleExtras(context);
        Scheduler.scheduleRuya(context);
        WakeAlarm.schedule(context);
        Notifications.updateTimes(context);
        AdhanGuard.check(context);
    }
}
