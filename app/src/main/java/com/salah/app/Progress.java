package com.salah.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** متابعة الورد اليومي وختم القرآن. */
public final class Progress {

    public static final int TOTAL_AYAHS = 6236;

    private Progress() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("salah", Context.MODE_PRIVATE);
    }

    static String dayKey(int daysAgo) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, -daysAgo);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    /** الرقم المتسلسل للآية في المصحف كله (1..6236). */
    public static int absolute(Context c, int sura, int ayah) {
        List<Quran.Sura> all = Quran.suras(c);
        int n = 0;
        for (Quran.Sura s : all) {
            if (s.index == sura) return n + Math.min(ayah, s.ayas);
            n += s.ayas;
        }
        return n;
    }

    /** لحد كام آية بين مكان الختمة وأول القراية لسه نعتبره كمّل من مكانه. */
    static final int GAP = 10;

    /**
     * مكان الختمة الجديد بعد قراية من from لـ to (أرقام متسلسلة). بيتحرّك بس لو القراية كملت
     * من عنده: فتح الكهف يوم الجمعة أو سورة من آخر المصحف كان بينطّ بالختمة كلها لقدام.
     */
    static int advance(int position, int from, int to) {
        return to > position && from <= position + 1 + GAP ? to : position;
    }

    /** الآيات اللي اتقرت في المدة دي: اللف السريع لآخر السورة مش قراية (آية كل ثانية ونص). */
    static int counted(int from, int to, long ms) {
        return (int) Math.max(0, Math.min(to - from, ms / 1500));
    }

    /** يسجّل إن المستخدم قرا (أو سمع وهو فاتح) من آية لآية في السورة دي في المدة دي. */
    public static void record(Context c, int sura, int fromAyah, int toAyah, long ms) {
        // toAyah مش محسوبة: أول آية لسه ماتقرتش (آخر السورة = عدد الآيات + ١)
        int before = absolute(c, sura, 1) - 1;
        int from = before + fromAyah - 1;
        int read = counted(from, before + toAyah - 1, ms);
        if (before < 0 || fromAyah < 1 || read <= 0) return;
        SharedPreferences p = sp(c);
        String today = "read_" + dayKey(0);
        int position = p.getInt("abs_furthest", 0);
        p.edit().putInt("abs_furthest", advance(position, from + 1, from + read))
                .putInt(today, p.getInt(today, 0) + read)
                .apply();
    }

    /** المستخدم بيحدد مكانه في الختمة بنفسه (رقم متسلسل). */
    public static void setPosition(Context c, int abs) {
        sp(c).edit().putInt("abs_furthest", Math.max(0, Math.min(TOTAL_AYAHS, abs))).apply();
    }

    /** {السورة، الآية} لرقم متسلسل، أو null لو صفر. */
    public static int[] place(Context c, int abs) {
        if (abs <= 0) return null;
        for (Quran.Sura s : Quran.suras(c)) {
            if (abs <= s.ayas) return new int[]{s.index, abs};
            abs -= s.ayas;
        }
        return null;
    }

    public static int readOn(Context c, int daysAgo) {
        return sp(c).getInt("read_" + dayKey(daysAgo), 0);
    }

    public static int readToday(Context c) {
        return readOn(c, 0);
    }

    public static int furthest(Context c) {
        return sp(c).getInt("abs_furthest", 0);
    }

    public static int dailyTarget(Context c) {
        return sp(c).getInt("daily_target", 0);
    }

    public static void setDailyTarget(Context c, int ayahs) {
        sp(c).edit().putInt("daily_target", ayahs).apply();
    }

    /** عدد الأيام المتواصلة اللي اتحقق فيها الهدف، لحد امبارح أو النهاردة. */
    public static int streak(Context c) {
        int target = dailyTarget(c);
        if (target <= 0) return 0;
        int n = 0;
        for (int i = 0; i < 400; i++) {
            if (readOn(c, i) >= target) {
                n++;
            } else if (i > 0) {
                break;
            }
        }
        return n;
    }

    /** نسبة الختمة من 0 إلى 100. */
    public static int khatmaPercent(Context c) {
        return Math.min(100, furthest(c) * 100 / TOTAL_AYAHS);
    }

    /** كام يوم باقي على الختمة بالمعدل الحالي، أو -1 لو مش معروف. */
    public static int daysLeft(Context c) {
        int target = dailyTarget(c);
        if (target <= 0) return -1;
        int left = TOTAL_AYAHS - furthest(c);
        if (left <= 0) return 0;
        return (left + target - 1) / target;
    }

    public static void reset(Context c) {
        SharedPreferences.Editor e = sp(c).edit();
        e.remove("abs_furthest");
        for (int i = 0; i < 400; i++) e.remove("read_" + dayKey(i));
        e.apply();
    }

    /** تاريخ اليوم بصيغة مقروءة. */
    public static String todayText() {
        return new SimpleDateFormat("EEEE d MMMM", new Locale("ar")).format(new Date());
    }
}
