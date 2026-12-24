package com.salah.app;

import android.content.Context;

import java.util.Calendar;

/**
 * العدّ للإقامة: من الأذان لحد وقت الإقامة اللي المستخدم محدده لمسجده (تقريبي)، وبعدها الشاشات
 * بترجع للصلاة الجاية. ظهر الجمعة مالوش إقامة: خطبة وجمعة.
 */
final class Iqama {

    /** «قربت الإقامة» قبلها بكام دقيقة. */
    static final int LEAD_MINUTES = 3;

    final int prayer;
    final long adhanAt, iqamaAt;

    private Iqama(int prayer, long adhanAt, long iqamaAt) {
        this.prayer = prayer;
        this.adhanAt = adhanAt;
        this.iqamaAt = iqamaAt;
    }

    static boolean friday(long at) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(at);
        return cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY;
    }

    /** وقت الإقامة، أو 0 لو مفيش (مقفولة أو جمعة). */
    static long at(int prayer, long adhanAt, int minutes) {
        if (minutes <= 0 || prayer == PrayerTimes.SUNRISE) return 0;
        if (prayer == PrayerTimes.DHUHR && friday(adhanAt)) return 0;
        return adhanAt + minutes * 60000L;
    }

    /** الإقامة اللي بنعدّ لها دلوقتي، أو null. اللي سجّل إنه صلّى مش محتاج عدّ. */
    static Iqama now(Context c) {
        if (!Prefs.iqamaCount(c)) return null;
        Iqama q = current(c, System.currentTimeMillis());
        if (q == null || PrayerLog.stateOn(c, Progress.dayKey(0), q.prayer) != PrayerLog.NOT_PRAYED) {
            return null;
        }
        return q;
    }

    private static Iqama current(Context c, long now) {
        double[] t = Scheduler.timesFor(c, 0);
        for (int p : PrayerLog.FARD) {
            long adhan = Scheduler.toMillis(0, t[p]);
            long iqama = at(p, adhan, Prefs.iqamaMinutes(c, p));
            if (iqama > 0 && adhan <= now && now < iqama) return new Iqama(p, adhan, iqama);
        }
        return null;
    }

    /** أقرب إقامة لسه جاية (النهارده أو بكرة)، للجدولة. */
    static Iqama upcoming(Context c) {
        long now = System.currentTimeMillis();
        for (int day = 0; day <= 1; day++) {
            double[] t = Scheduler.timesFor(c, day);
            for (int p : PrayerLog.FARD) {
                long adhan = Scheduler.toMillis(day, t[p]);
                long iqama = at(p, adhan, Prefs.iqamaMinutes(c, p));
                if (iqama > now) return new Iqama(p, adhan, iqama);
            }
        }
        return null;
    }

    /** إمتى «قربت الإقامة»: قبلها بـ٣ دقايق، أو نص المدة لو قصيرة. */
    long soonAt() {
        return iqamaAt - Math.min(LEAD_MINUTES * 60000L, (iqamaAt - adhanAt) / 2);
    }
}
