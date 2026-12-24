package com.salah.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

/**
 * «فوانيس الصيام»: علامة لكل يوم في رمضان، وأيام القضا، وركعات التراويح. اليوم اللي مالوش علامة
 * معناه «ماتعلّمش» بس، التطبيق عمره ما بيفترض إنه فات. ومفيش سبب بيتسأل عنه ولا بيتحفظ.
 *
 * العلامات متخزّنة برقم اليوم الهجري، فلو أول الشهر اتحرّك («ليلة الرؤية») بتفضل مع يومها.
 */
final class FastingLog {

    static final char NONE = '0', FASTED = '1', OWED = '2', REPAID = '3';
    static final int DAYS = 30;
    static final int MAX_RAKAHS = 36;

    /** «fast_1448» = ٣٠ رقم، و«taraweeh_1448» = ٣٠ حرف (نص عدد الركعات). */
    private static final String MARKS = "fast_", NIGHTS = "taraweeh_", BEFORE = "owed_before";

    private static final int RAMADAN = 9;

    private FastingLog() {
    }

    // ---------- العلامات (من غير أندرويد، عشان الاختبارات) ----------

    /** النص المحفوظ على ٣٠ يوم بالظبط، وأي حاجة غريبة فيه بتتساب. */
    static String clean(String saved, char max) {
        StringBuilder sb = new StringBuilder(DAYS);
        for (int i = 0; i < DAYS; i++) {
            char c = saved != null && i < saved.length() ? saved.charAt(i) : NONE;
            sb.append(Character.digit(c, 36) >= 0 && c < 128 && c <= max ? c : NONE);
        }
        return sb.toString();
    }

    static String with(String days, int day, char value) {
        if (day < 1 || day > DAYS) return days;
        return days.substring(0, day - 1) + value + days.substring(day);
    }

    static int count(String marks, char state) {
        int n = 0;
        for (int i = 0; i < marks.length(); i++) if (marks.charAt(i) == state) n++;
        return n;
    }

    /** الأيام اللي فاتت (قبل today) ولسه من غير علامة. */
    static List<Integer> unmarked(String marks, int today, int length) {
        List<Integer> out = new ArrayList<>();
        for (int day = 1; day < today && day <= length; day++) {
            if (marks.charAt(day - 1) == NONE) out.add(day);
        }
        return out;
    }

    static int rakahs(String nights, int night) {
        return night < 1 || night > DAYS ? 0 : 2 * Character.digit(nights.charAt(night - 1), 36);
    }

    static String withRakahs(String nights, int night, int rakahs) {
        int half = Math.max(0, Math.min(MAX_RAKAHS, rakahs)) / 2;
        // forDigit بيدّي حروف إنجليزي دايمًا، حتى والموبايل عربي
        return with(nights, night, Character.forDigit(half, 36));
    }

    static int totalRakahs(String nights) {
        int n = 0;
        for (int night = 1; night <= DAYS; night++) n += rakahs(nights, night);
        return n;
    }

    /** «ركعتين»، «٨ ركعات»، «٨٨ ركعة». */
    static String rakahText(int n) {
        return n == 2 ? "ركعتين" : Ui.arabicDigits(n) + (n >= 3 && n <= 10 ? " ركعات" : " ركعة");
    }

    /** أيام القضا في كل السنين المتسجّلة: {السنة، اليوم}، القديم الأول. */
    static List<int[]> owedDays(Map<String, ?> all) {
        List<int[]> out = new ArrayList<>();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (!e.getKey().startsWith(MARKS) || !(e.getValue() instanceof String)) continue;
            int year;
            try {
                year = Integer.parseInt(e.getKey().substring(MARKS.length()));
            } catch (NumberFormatException notYear) {
                continue;
            }
            String marks = clean((String) e.getValue(), REPAID);
            for (int day = 1; day <= DAYS; day++) {
                if (marks.charAt(day - 1) == OWED) out.add(new int[]{year, day});
            }
        }
        Collections.sort(out, (a, b) -> a[0] != b[0] ? a[0] - b[0] : a[1] - b[1]);
        return out;
    }

    /** «يوم»، «يومين»، «٣ أيام»، «١٢ يوم». */
    static String days(int n) {
        return n == 1 ? "يوم" : n == 2 ? "يومين"
                : Ui.arabicDigits(n) + (n >= 3 && n <= 10 ? " أيام" : " يوم");
    }

    /** السؤال الهادي عن الأيام اللي من غير علامة. */
    static String ask(int n) {
        return days(n) + " لسه " + (n == 1 ? "ماعلّمتوش" : n == 2 ? "ماعلّمتهمش" : "ماعلّمتهاش");
    }

    // ---------- الشهر ----------

    /** رمضان اللي الشاشة بتعرضه. */
    static final class Month {
        final int year;
        /** ٣٠، إلا لو اتعرف إنه ٢٩. */
        final int length;
        /** رقم النهارده: صفر = لسه ماجاش، وأكبر من length = خلص. */
        final int today;
        /** كام يوم باقي عليه لو لسه ماجاش. */
        final int left;

        Month(int year, int length, int today, int left) {
            this.year = year;
            this.length = length;
            this.today = today;
            this.left = left;
        }

        boolean now() {
            return today >= 1 && today <= length;
        }

        boolean over() {
            return today > length;
        }

        /**
         * ليلة التراويح دلوقتي: الليلة بتيجي قبل يومها، فبعد المغرب بنبقى في ليلة بكرة.
         * صفر = مفيش تراويح الليلة (قبل رمضان، أو ليلة العيد).
         */
        int night(boolean afterMaghrib) {
            if (today == 0) return left == 1 && afterMaghrib ? 1 : 0;
            int night = today + (afterMaghrib ? 1 : 0);
            return night <= length ? night : 0;
        }
    }

    /**
     * في رمضان: الشهر نفسه. بعده: اللي فات لو المستخدم علّم فيه حاجة. ولما يفضل شهرين على
     * الجاي (أو مفيش علامات قديمة): الجاي وفوانيسه مطفية.
     */
    static Month month(Hijri.Cal cal, long today, IntPredicate marked) {
        Hijri.Date h = cal.at(today);
        int last = h.month >= RAMADAN ? h.year : h.year - 1;
        int year = last;
        if (h.month != RAMADAN) {
            long next = cal.start(Hijri.monthKey(last + 1, RAMADAN)) - today;
            if (next <= 60 || !marked.test(last)) {
                return new Month(last + 1, DAYS, 0, (int) Math.max(1, next));
            }
        }
        int key = Hijri.monthKey(year, RAMADAN);
        long start = cal.start(key), end = cal.start(key + 1);
        // آخر الشهر مابيتعرفش غير بعد الإعلان أو لما يخلص فعلًا؛ قبلها بنسيب فانوس ٣٠
        boolean known = cal.starts.containsKey(key + 1) || today >= end;
        int length = known ? (int) Math.max(29, Math.min(30, end - start)) : DAYS;
        return new Month(year, length, h.month == RAMADAN ? h.day : DAYS + 1, 0);
    }

    // ---------- التخزين ----------

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("salah", Context.MODE_PRIVATE);
    }

    static Month month(Context c) {
        return month(Hijri.cal(c), Hijri.jd(Calendar.getInstance()),
                year -> count(marks(c, year), NONE) < DAYS);
    }

    static String marks(Context c, int year) {
        return clean(sp(c).getString(MARKS + year, null), REPAID);
    }

    static void mark(Context c, int year, int day, char state) {
        sp(c).edit().putString(MARKS + year, with(marks(c, year), day, state)).apply();
    }

    static String nights(Context c, int year) {
        return clean(sp(c).getString(NIGHTS + year, null), Character.forDigit(MAX_RAKAHS / 2, 36));
    }

    static void setRakahs(Context c, int year, int night, int rakahs) {
        sp(c).edit().putString(NIGHTS + year, withRakahs(nights(c, year), night, rakahs)).apply();
    }

    static List<int[]> owedDays(Context c) {
        return owedDays(sp(c).getAll());
    }

    /** أيام قضا من قبل ما المستخدم يستعمل الفوانيس، بيزوّدها ويشيلها بإيده. */
    static int owedBefore(Context c) {
        return Math.max(0, sp(c).getInt(BEFORE, 0));
    }

    static void setOwedBefore(Context c, int days) {
        sp(c).edit().putInt(BEFORE, Math.max(0, Math.min(999, days))).apply();
    }

    /** كل اللي على المستخدم من قضا. */
    static int owed(Context c) {
        return owedDays(c).size() + owedBefore(c);
    }

    /** سطر قصير جنب اسم الشاشة: «صمت ١٢، وعليك ٢». */
    static String summary(Context c) {
        Month m = month(c);
        return summary(m, count(marks(c, m.year), FASTED), owed(c));
    }

    static String summary(Month m, int fasted, int owed) {
        String text = m.today == 0 ? "باقي " + days(m.left)
                : fasted > 0 ? "صمت " + Ui.arabicDigits(fasted)
                : m.now() && owed == 0 ? "نوّر فانوس النهارده" : "";
        if (owed == 0) return text;
        // فاصلة مش نقطة: «١٠ ·» بتتقري ١٠٠
        return (text.isEmpty() ? "" : text + "، و") + "عليك " + Ui.arabicDigits(owed);
    }
}
