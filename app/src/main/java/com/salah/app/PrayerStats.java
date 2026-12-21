package com.salah.app;

/**
 * حسابات إحصائيات الصلاة من غير أندرويد. states[d][i] = حالة الفرض رقم i (بترتيب
 * PrayerLog.FARD) من d يوم فات (٠ = النهارده).
 */
final class PrayerStats {

    private PrayerStats() {
    }

    /** عدد الصلوات المسجّلة (أو اللي في جماعة بس) في آخر days يوم. */
    static int count(int[][] states, int days, boolean jamaaOnly) {
        int n = 0;
        for (int d = 0; d < Math.min(days, states.length); d++) {
            for (int st : states[d]) {
                if (jamaaOnly ? st == PrayerLog.JAMAA : st != PrayerLog.NOT_PRAYED) n++;
            }
        }
        return n;
    }

    private static boolean complete(int[] day) {
        for (int st : day) {
            if (st == PrayerLog.NOT_PRAYED) return false;
        }
        return true;
    }

    /** أيام ورا بعض كاملة. النهارده لو لسه ماخلصش مابيقطعش السلسلة. */
    static int streak(int[][] states) {
        int d = states.length > 0 && complete(states[0]) ? 0 : 1;
        int n = 0;
        while (d < states.length && complete(states[d])) {
            n++;
            d++;
        }
        return n;
    }

    /** أقدم يوم فيه أي تسجيل (كام يوم فات)، أو -١. */
    static int firstRecorded(int[][] states) {
        for (int d = states.length - 1; d >= 0; d--) {
            for (int st : states[d]) {
                if (st != PrayerLog.NOT_PRAYED) return d;
            }
        }
        return -1;
    }

    private static int missed(int[][] states, int prayer, int from, int to) {
        int n = 0;
        for (int d = from; d <= to; d++) {
            if (states[d][prayer] == PrayerLog.NOT_PRAYED) n++;
        }
        return n;
    }

    /** «يوم واحد»، «يومين»، «٣ أيام»، «١١ يوم». */
    static String days(int n) {
        if (n == 1) return "يوم واحد";
        if (n == 2) return "يومين";
        return Ui.arabicDigits(n) + (n <= 10 ? " أيام" : " يوم");
    }

    /**
     * سطرين تحت الجدول: أكتر صلاة ناقصة في الأيام اللي خلصت (من غير النهارده، ومن أول
     * يوم اتسجّل فيه حاجة)، ومقارنتها بالأسبوع اللي قبله.
     */
    static String[] tip(int[][] states) {
        int window = Math.min(6, Math.min(firstRecorded(states), states.length - 1));
        if (window < 1) {
            return new String[]{"سجّل صلاتك بزرار «صلّيت»",
                    "من الإشعار أو من هنا، والإحصائيات هتتملى يوم بيوم"};
        }
        int worst = 0, most = 0;
        for (int p = 0; p < states[0].length; p++) {
            int m = missed(states, p, 1, window);
            if (m > most) {
                most = m;
                worst = p;
            }
        }
        String span = window == 1 ? "امبارح" : "آخر " + days(window);
        if (most == 0) {
            return new String[]{"ما شاء الله، مفيش صلاة ناقصة", "في " + span + " — ربنا يثبّتك"};
        }
        String sub = window == 1 ? "ما اتسجّلتش امبارح" : "ما اتسجّلتش " + days(most) + " في " + span;
        // المقارنة بس لو الأسبوع اللي قبله كله جوه فترة التسجيل
        if (window == 6 && firstRecorded(states) >= 13 && states.length > 13) {
            int before = missed(states, worst, 8, 13);
            if (before > most) sub += " · أحسن من الأسبوع اللي قبله";
            else if (before < most) sub += " · الأسبوع اللي قبله كان أحسن";
        }
        return new String[]{"أكتر صلاة ناقصة: " + PrayerTimes.NAMES[PrayerLog.FARD[worst]], sub};
    }
}
