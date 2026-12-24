package com.salah.app;

import android.content.Context;
import android.content.SharedPreferences;

/** سجل الصلوات: الخمس فروض لكل يوم، ومعاها هل كانت في جماعة. */
public final class PrayerLog {

    /** الفروض الخمسة فقط (من غير الشروق). */
    public static final int[] FARD = {PrayerTimes.FAJR, PrayerTimes.DHUHR,
            PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA};

    public static final int NOT_PRAYED = 0;
    public static final int ALONE = 1;
    public static final int JAMAA = 2;

    private static final String LOGGED_AT = "logged_at", LOGGED = "logged_prayer";

    private PrayerLog() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("salah", Context.MODE_PRIVATE);
    }

    private static String key(int daysAgo, int prayer) {
        return "pl_" + Progress.dayKey(daysAgo) + "_" + prayer;
    }

    public static int state(Context c, int daysAgo, int prayer) {
        return sp(c).getInt(key(daysAgo, prayer), NOT_PRAYED);
    }

    /** حالة صلاة في يوم معيّن (yyyy-MM-dd زي Progress.dayKey). */
    public static int stateOn(Context c, String day, int prayer) {
        return sp(c).getInt("pl_" + day + "_" + prayer, NOT_PRAYED);
    }

    /** يسجّل صلاة في يوم معيّن؛ زرار «صلّيت» بيبعت اليوم اللي الإشعار اتعمل فيه. */
    public static void set(Context c, String day, int prayer, int state) {
        SharedPreferences.Editor e = sp(c).edit().putInt("pl_" + day + "_" + prayer, state);
        String onTime = "po_" + day + "_" + prayer;
        if (state == NOT_PRAYED) {
            e.remove(onTime);
        } else if (stateOn(c, day, prayer) == NOT_PRAYED) {
            // أول تسجيل: نشوف هل لسه في وقتها
            boolean now = onTimeNow(c, day, prayer);
            e.putBoolean(onTime, now);
            // لسه مصلّي: الرئيسية بتعرض أذكار بعد الصلاة شوية
            if (now) e.putLong(LOGGED_AT, System.currentTimeMillis()).putInt(LOGGED, prayer);
        }
        e.apply();
    }

    /** الصلاة اللي اتسجّلت في آخر نص ساعة، أو −١. */
    static int justLogged(Context c) {
        long ago = System.currentTimeMillis() - sp(c).getLong(LOGGED_AT, 0);
        return ago >= 0 && ago < 30 * 60000L ? sp(c).getInt(LOGGED, -1) : -1;
    }

    static void forgetLogged(Context c) {
        sp(c).edit().remove(LOGGED_AT).apply();
    }

    /** {مسجّلة في وقتها، متسجّل معاها الوقت} في آخر days يوم. */
    static int[] onTime(Context c, int days) {
        int yes = 0, known = 0;
        for (int d = 0; d < days; d++) {
            for (int p : FARD) {
                String k = "po_" + Progress.dayKey(d) + "_" + p;
                if (!sp(c).contains(k)) continue;
                known++;
                if (sp(c).getBoolean(k, false)) yes++;
            }
        }
        return new int[]{yes, known};
    }

    /**
     * من أذان الصلاة لحد اللي بعده (الفجر لحد الشروق، والعشاء لحد فجر اليوم اللي بعده).
     */
    private static boolean onTimeNow(Context c, String day, int prayer) {
        for (int d = 0; d <= 1; d++) {
            if (!Progress.dayKey(d).equals(day)) continue;
            double[] t = Scheduler.timesFor(c, -d);
            long from = Scheduler.toMillis(-d, t[prayer]);
            long to = prayer == PrayerTimes.ISHA
                    ? Scheduler.toMillis(1 - d, Scheduler.timesFor(c, 1 - d)[PrayerTimes.FAJR])
                    : Scheduler.toMillis(-d, t[prayer + 1]);
            long now = System.currentTimeMillis();
            return now >= from - 60000L && now < to;
        }
        return false;
    }

    /**
     * الصلاة اللي وقتها دخل ولسه ممكن تتسجّل، من الصلاة الجاية: قبل الظهر = الفجر
     * (الشروق مش فرض)، وقبل الفجر = العشاء، وبتاعة امبارح لو عدّى نص الليل.
     * بيرجّع {الصلاة، عدد الأيام اللي فاتت}.
     */
    static int[] current(int next, boolean nextIsToday) {
        switch (next) {
            case PrayerTimes.FAJR:
                return new int[]{PrayerTimes.ISHA, nextIsToday ? 1 : 0};
            case PrayerTimes.SUNRISE:
            case PrayerTimes.DHUHR:
                return new int[]{PrayerTimes.FAJR, 0};
            default:
                return new int[]{next - 1, 0};
        }
    }

    /** هل الوقت ده (بالمللي) النهارده؟ */
    static boolean isToday(long millis) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        java.util.Calendar at = java.util.Calendar.getInstance();
        at.setTimeInMillis(millis);
        return now.get(java.util.Calendar.YEAR) == at.get(java.util.Calendar.YEAR)
                && now.get(java.util.Calendar.DAY_OF_YEAR) == at.get(java.util.Calendar.DAY_OF_YEAR);
    }

    /** يلف بين: لم تُصلَّ ← منفردًا ← جماعة ← لم تُصلَّ. */
    public static int cycle(Context c, int daysAgo, int prayer) {
        int next = (state(c, daysAgo, prayer) + 1) % 3;
        set(c, Progress.dayKey(daysAgo), prayer, next);
        return next;
    }

    public static String label(int state) {
        switch (state) {
            case JAMAA:
                return "في جماعة";
            case ALONE:
                return "منفردًا";
            default:
                return "لم تُسجّل";
        }
    }
}
