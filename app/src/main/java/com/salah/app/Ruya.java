package com.salah.app;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.util.Calendar;

/**
 * «ليلة الرؤية»: ليلة ٢٩ شعبان ورمضان وذو القعدة، التطبيق بيسأل المستخدم الإعلان الرسمي قال إيه،
 * ويثبّت أول الشهر الجديد (الشهر ده بس، مش تعديل دائم). التطبيق مابيقولش إن الهلال اتشاف:
 * اللي بيقول هو المستخدم بعد ما يسمع الإعلان.
 */
final class Ruya {

    /** مفيش سؤال دلوقتي. */
    static final int NONE = 0;
    /** ليلة ٢٩ بعد المغرب: «بكرة أول الشهر ولا بعد بكرة؟». */
    static final int TONIGHT = 1;
    /** اليوم اللي بعدها لحد المغرب، لو لسه ماجاوبش: «النهارده أول الشهر ولا بكرة؟». */
    static final int MORNING = 2;

    static final int NOTIF_ID = 94;

    private Ruya() {
    }

    /** السؤال المفتوح دلوقتي (من غير أندرويد، عشان الاختبارات). */
    static final class State {
        final int kind;
        /** الشهر الجديد. */
        final int monthKey;
        /** أول احتمال (رقم يوم): بكرة في TONIGHT، والنهارده في MORNING. التاني بعده بيوم. */
        final long first;
        /** اللي المستخدم اختاره قبل كده، أو 0. */
        final long answer;

        State(int kind, int monthKey, long first, long answer) {
            this.kind = kind;
            this.monthKey = monthKey;
            this.first = first;
            this.answer = answer;
        }

        int month() {
            return monthKey % 12 + 1;
        }
    }

    private static final State NOTHING = new State(NONE, 0, 0, 0);

    /** بنسأل عن أول رمضان وأول شوال وأول ذو الحجة بس. */
    private static boolean asked(int key) {
        int m = key % 12 + 1;
        return m == 9 || m == 10 || m == 12;
    }

    /**
     * الليلة = يوم ٢٩ بعد المغرب، والصبح = اليوم اللي بعده لحد المغرب. الإجابة مابتغيّرش إن
     * الليلة دي كانت ليلة ٢٩، فالسؤال بيفضل في مكانه وينفع يتغيّر.
     */
    static State state(Hijri.Cal cal, long today, boolean afterMaghrib) {
        long night = afterMaghrib ? today : today - 1;
        Hijri.Date h = cal.at(night);
        int key = Hijri.monthKey(h.year, h.month) + 1;
        if (h.day != 29 || !asked(key)) return NOTHING;
        Long answer = cal.starts.get(key);
        return new State(afterMaghrib ? TONIGHT : MORNING, key, night + 1,
                answer == null ? 0 : answer);
    }

    /** السؤال المفتوح دلوقتي على الموبايل. */
    static State now(Context c) {
        Calendar cal = Calendar.getInstance();
        double hours = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0;
        boolean night = hours >= Scheduler.timesFor(c, 0)[PrayerTimes.MAGHRIB];
        return state(Hijri.cal(c), Hijri.jd(cal), night);
    }

    /** «رمضان»، «العيد»، «ذو الحجة». */
    static String monthName(State s) {
        return s.month() == 10 ? "العيد" : Hijri.MONTHS[s.month() - 1];
    }

    static String question(State s) {
        return "دار الإفتاء أعلنت أول " + (s.month() == 10 ? "شوال" : monthName(s)) + "؟";
    }

    static String firstLabel(State s) {
        return (s.kind == MORNING ? "النهارده " : "بكرة ") + monthName(s);
    }

    static String secondLabel(State s) {
        return (s.kind == MORNING ? "بكرة " : "بعد بكرة ") + monthName(s);
    }

    /** يثبّت الإجابة ويحدّث كل حاجة مبنية على التاريخ. jd = 0 بيشيل الإجابة. */
    static void answer(Context c, int monthKey, long jd) {
        Hijri.setStart(c, monthKey, jd);
        android.app.NotificationManager nm =
                c.getSystemService(android.app.NotificationManager.class);
        if (nm != null) nm.cancel(NOTIF_ID);
        Scheduler.scheduleAll(c);
    }

    /** إشعار السؤال، بزرارين الإجابة. */
    static void notifyQuestion(Context c) {
        State s = now(c);
        if (s.kind == NONE || s.answer != 0) return;
        android.app.NotificationManager nm =
                c.getSystemService(android.app.NotificationManager.class);
        if (nm == null) return;
        Notifications.ensureChannels(c);
        android.app.Notification n = new android.app.Notification.Builder(c,
                Notifications.CH_REMINDER)
                .setSmallIcon(Notifications.smallIcon(c))
                .setColor(Notifications.accent(c))
                .setSubText("ليلة الرؤية")
                .setContentTitle(question(s))
                .setContentText("اختار اللي اتعلن، والتطبيق كله هيتظبط عليه")
                .setContentIntent(Notifications.openApp(c))
                .setAutoCancel(true)
                .addAction(new android.app.Notification.Action.Builder(null, firstLabel(s),
                        pending(c, 98, s.monthKey, s.first)).build())
                .addAction(new android.app.Notification.Action.Builder(null, secondLabel(s),
                        pending(c, 99, s.monthKey, s.first + 1)).build())
                .build();
        nm.notify(NOTIF_ID, n);
    }

    static final String EXTRA_MONTH = "ruya_month", EXTRA_START = "ruya_start";

    private static PendingIntent pending(Context c, int req, int monthKey, long jd) {
        return PendingIntent.getBroadcast(c, req, new Intent(c, ExtraReceiver.class)
                        .putExtra(ExtraReceiver.EXTRA_KIND, ExtraReceiver.RUYA_ANSWER)
                        .putExtra(EXTRA_MONTH, monthKey).putExtra(EXTRA_START, jd),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
