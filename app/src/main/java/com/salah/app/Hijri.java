package com.salah.app;

import android.content.Context;

import java.util.Calendar;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** التقويم الهجري الحسابي، مع إمكانية تعديل يوم للرؤية، وتثبيت أول شهر معيّن باللي اتعلن. */
public final class Hijri {

    public static final String[] MONTHS = {
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    };

    public static final class Date {
        public final int year, month, day;

        Date(int y, int m, int d) {
            year = y;
            month = m;
            day = d;
        }

        public String text() {
            return Ui.arabicDigits(day) + " " + MONTHS[month - 1] + " " + Ui.arabicDigits(year) + " هـ";
        }
    }

    private Hijri() {
    }

    static long gregorianToJd(int y, int m, int d) {
        long a = (14 - m) / 12;
        long yy = y + 4800 - a;
        long mm = m + 12 * a - 3;
        return d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045;
    }

    static long jd(Calendar c) {
        return gregorianToJd(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH));
    }

    public static Date of(int y, int m, int d, int offsetDays) {
        return tabular(gregorianToJd(y, m, d) + offsetDays);
    }

    /** التقويم الحسابي من غير أي تعديل. */
    private static Date tabular(long jd) {
        long l = jd - 1948440 + 10632;
        long n = (l - 1) / 10631;
        l = l - 10631 * n + 354;
        long j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238);
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29;
        long month = (24 * l) / 709;
        long day = l - (709 * month) / 24;
        long year = 30 * n + j - 30;
        return new Date((int) year, (int) month, (int) day);
    }

    /** رقم الشهر المتسلسل (سنة × ١٢ + شهر)، عشان نمشي للشهر اللي قبله واللي بعده بسهولة. */
    static int monthKey(int year, int month) {
        return year * 12 + month - 1;
    }

    /**
     * التقويم اللي التطبيق ماشي عليه: الحسابي + تعديل المستخدم + أوائل الشهور اللي اتأكدت
     * من الإعلان الرسمي («ليلة الرؤية»). التثبيت بيخص شهره بس: اللي بعده بيرجع للحساب،
     * بشرط إن كل شهر يفضل ٢٩ أو ٣٠ يوم.
     */
    static final class Cal {
        final int offset;
        /** monthKey ← رقم يوم (JD) أول الشهر. */
        final Map<Integer, Long> starts;

        Cal(int offset, Map<Integer, Long> starts) {
            this.offset = offset;
            this.starts = starts == null ? Collections.<Integer, Long>emptyMap() : starts;
        }

        /** أول الشهر: المتأكد، وإلا الحسابي متظبّط على جيرانه المتأكدين. */
        long start(int key) {
            Long sure = starts.get(key);
            if (sure != null) return sure;
            long s = tabularStart(key) - offset;
            Long next = starts.get(key + 1);
            if (next != null) return Math.max(next - 30, Math.min(next - 29, s));
            Long prev = starts.get(key - 1);
            if (prev != null) return Math.max(prev + 29, Math.min(prev + 30, s));
            return s;
        }

        Date at(long jd) {
            Date base = tabular(jd + offset);
            if (starts.isEmpty()) return base;
            int key = monthKey(base.year, base.month);
            // التثبيت بيحرّك أول الشهر يوم أو اتنين، فممكن نكون في الشهر اللي قبله أو بعده
            for (int i = 0; i < 2 && jd < start(key); i++) key--;
            for (int i = 0; i < 2 && jd >= start(key + 1); i++) key++;
            return new Date(key / 12, key % 12 + 1, (int) (jd - start(key)) + 1);
        }
    }

    /** رقم يوم أول الشهر في التقويم الحسابي. */
    private static long tabularStart(int key) {
        int year = key / 12, month = key % 12 + 1;
        long jd = (11L * year + 3) / 30 + 354L * year + 30L * month - (month - 1) / 2
                + 1948440 - 385 + 1;
        // المعادلة دي ممكن تفرق يوم عن اللي فوق: نتأكد منها ونصلّح
        for (int i = 0; i < 4; i++) {
            Date d = tabular(jd);
            int k = monthKey(d.year, d.month);
            if (k == key) return jd - d.day + 1;
            jd += k < key ? 1 : -1;
        }
        return jd;
    }

    // ---------- أوائل الشهور المتأكدة ----------

    private static String cachedText;
    private static Map<Integer, Long> cachedStarts = Collections.emptyMap();

    /** "17385=2461446,..." ← خريطة. أي حاجة غلط بتتساب. */
    static Map<Integer, Long> parseStarts(String text) {
        Map<Integer, Long> out = new TreeMap<>();
        if (text == null) return out;
        for (String part : text.split(",")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            try {
                out.put(Integer.parseInt(part.substring(0, eq).trim()),
                        Long.parseLong(part.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    static String joinStarts(Map<Integer, Long> starts) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, Long> e : starts.entrySet()) {
            if (sb.length() > 0) sb.append(',');
            sb.append(e.getKey().intValue()).append('=').append(e.getValue().longValue());
        }
        return sb.toString();
    }

    static synchronized Cal cal(Context c) {
        String text = Prefs.hijriStarts(c);
        if (!text.equals(cachedText)) {
            cachedStarts = parseStarts(text);
            cachedText = text;
        }
        return new Cal(Prefs.hijriOffset(c), cachedStarts);
    }

    /** يثبّت أول شهر معيّن (jd = 0 بيشيل التثبيت). بيحتفظ بآخر ٦ شهور بس. */
    static void setStart(Context c, int key, long jd) {
        TreeMap<Integer, Long> all = new TreeMap<>(parseStarts(Prefs.hijriStarts(c)));
        if (jd <= 0) all.remove(key);
        else all.put(key, jd);
        while (all.size() > 6) all.pollFirstEntry();
        Prefs.setHijriStarts(c, joinStarts(all));
    }

    /** تاريخ اليوم الهجري حسب إعداد المستخدم. */
    public static Date today(Context c) {
        return cal(c).at(jd(Calendar.getInstance()));
    }

    public static Date plusDays(Context c, int days) {
        return cal(c).at(jd(Calendar.getInstance()) + days);
    }

    /** الأيام البيض: 13 و14 و15 من كل شهر. */
    public static boolean isWhiteDay(Date h) {
        return h.day == 13 || h.day == 14 || h.day == 15;
    }

    /** أيام صيامها محرّم: يوم الفطر، ويوم الأضحى وأيام التشريق التلاتة. */
    static boolean noFasting(Date h) {
        return (h.month == 10 && h.day == 1) || (h.month == 12 && h.day >= 10 && h.day <= 13);
    }

    /** سبب الصيام المستحب في يوم معيّن، أو null. dayOfWeek من Calendar. */
    static String fastingReason(Date h, int dayOfWeek) {
        if (h.month == 9) return null; // رمضان، فرض مش نافلة
        if (noFasting(h)) return null;
        if (h.month == 1 && h.day == 10) return "يوم عاشوراء";
        if (h.month == 12 && h.day == 9) return "يوم عرفة";
        if (isWhiteDay(h)) {
            return "من الأيام البيض (" + Ui.arabicDigits(h.day) + " " + MONTHS[h.month - 1] + ")";
        }
        if (dayOfWeek == Calendar.MONDAY) return "يوم الاثنين";
        if (dayOfWeek == Calendar.THURSDAY) return "يوم الخميس";
        return null;
    }

    /** سبب الصيام المستحب النهاردة (أو بعد كام يوم)، أو null. */
    public static String fastingReason(Context c, int dayOffset) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, dayOffset);
        return fastingReason(plusDays(c, dayOffset), cal.get(Calendar.DAY_OF_WEEK));
    }

    /** كام يوم فاضل على رمضان، أو -1 لو احنا فيه أو بعيد. */
    public static int daysToRamadan(Context c) {
        Cal cal = cal(c);
        long today = jd(Calendar.getInstance());
        for (int i = 0; i <= 60; i++) {
            Date h = cal.at(today + i);
            if (h.month == 9 && h.day == 1) return i;
        }
        return -1;
    }
}
