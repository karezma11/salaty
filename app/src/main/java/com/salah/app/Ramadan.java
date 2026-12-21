package com.salah.app;

import android.content.Context;

import java.util.Calendar;

/** حسابات رمضان وقيام الليل: الإمساك، ونسبة الصيام، وبداية الثلث الأخير من الليل. */
public final class Ramadan {

    /** الإمساك قبل الفجر بعشر دقايق، زي إمساكيات مصر. */
    static final int IMSAK_MINUTES = 10;

    static final String IFTAR_DUA = "ذهب الظمأ وابتلّت العروق وثبت الأجر إن شاء الله";

    private Ramadan() {
    }

    /** النهارده (أو بعد كام يوم) في رمضان حسب التقويم الهجري وتعديله؟ */
    public static boolean on(Context c, int dayOffset) {
        return Hijri.plusDays(c, dayOffset).month == 9;
    }

    /** رقم اليوم في رمضان، أو 0. */
    public static int day(Context c) {
        Hijri.Date h = Hijri.today(c);
        return h.month == 9 ? h.day : 0;
    }

    private static Hijri.Date hijriAt(Calendar today, int dayOffset, int hijriOffset) {
        Calendar c = (Calendar) today.clone();
        c.set(Calendar.HOUR_OF_DAY, 12);
        c.add(Calendar.DAY_OF_MONTH, dayOffset);
        return Hijri.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH), hijriOffset);
    }

    /**
     * كام يوم من النهارده لأول رمضان بتاع الإمساكية: لو احنا في رمضان بيرجع أوله
     * (صفر أو سالب)، وإلا أول رمضان الجاي.
     */
    static int monthStart(Calendar today, int hijriOffset) {
        Hijri.Date h = hijriAt(today, 0, hijriOffset);
        if (h.month == 9) return 1 - h.day;
        for (int i = 1; i <= 400; i++) {
            if (hijriAt(today, i, hijriOffset).month == 9) return i;
        }
        return 0;
    }

    /** أيام رمضان (بفرق الأيام عن النهارده) من أوله لآخره. */
    static int[] monthDays(Calendar today, int hijriOffset) {
        int start = monthStart(today, hijriOffset);
        int n = 0;
        while (n < 30 && hijriAt(today, start + n, hijriOffset).month == 9) n++;
        int[] days = new int[n];
        for (int i = 0; i < n; i++) days[i] = start + i;
        return days;
    }

    /** شريط الموسم في الرئيسية، أو null في باقي السنة. */
    static String banner(int month, int day, int daysToRamadan) {
        if (month == 10 && day <= 3) return "عيدكم مبارك — شغّل تكبيرات العيد";
        if (month == 12 && day >= 9 && day <= 13) return "أيام العيد — شغّل التكبيرات";
        if (month == 9) {
            return day >= 27 ? "العيد قرّب — التكبيرات والأدعية جاهزة"
                    : "رمضان كريم — الإمساكية والأدعية والأغاني";
        }
        if (daysToRamadan >= 1 && daysToRamadan <= 30) {
            return "باقي " + Ui.arabicDigits(daysToRamadan) + " يوم على رمضان — الإمساكية جاهزة";
        }
        return null;
    }

    /** أيام بيبقى الشريط فيها بيفتح التكبيرات على طول. */
    static boolean isEid(int month, int day) {
        return (month == 10 && day <= 3) || (month == 12 && day >= 9 && day <= 13);
    }

    /** الإمساك بالساعات من وقت الفجر. */
    static double imsak(double fajr) {
        return ((fajr - IMSAK_MINUTES / 60.0) % 24.0 + 24.0) % 24.0;
    }

    /** نسبة اللي عدّى من يوم الصيام (من الفجر للمغرب) من ٠ لـ ١. */
    static double fastProgress(double fajr, double maghrib, double now) {
        if (maghrib <= fajr) return 0;
        return Math.max(0, Math.min(1, (now - fajr) / (maghrib - fajr)));
    }

    /**
     * بداية الثلث الأخير من الليل: الليل من المغرب للفجر اللي بعده، والثلث الأخير
     * بيبدأ قبل الفجر بتلت طول الليل. بيرجّع ساعة من ٠ لـ ٢٤.
     */
    static double qiyamStart(double maghrib, double fajrNext) {
        double night = (24.0 - maghrib) + fajrNext;
        return ((fajrNext - night / 3.0) % 24.0 + 24.0) % 24.0;
    }
}
