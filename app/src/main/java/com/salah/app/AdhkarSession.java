package com.salah.app;

import java.util.ArrayList;
import java.util.List;

/**
 * جلسة الأذكار: ذكر ذكر بعدّاد بينزل. النصوص كلها من قاعدة البيانات زي ما هي؛ اللي هنا الأعداد بس،
 * متراجعة بالإيد من نص كل ذكر («ثلاث مرات»، «مائة مرة») لأن القاعدة مفيهاش خانة للعدد.
 */
final class AdhkarSession {

    static final int AFTER_PRAYER = 25;
    static final int MORNING = 27;
    static final int EVENING = 28;

    /** {رقم الذكر، العدد} لأذكار الصباح والمساء. */
    static final int[][] COUNTS = {
            // الصباح
            {75, 1}, {76, 3}, {77, 1}, {78, 1}, {79, 1}, {80, 4}, {81, 1}, {82, 3}, {83, 7},
            {84, 1}, {85, 1}, {86, 3}, {87, 3}, {88, 1}, {89, 1}, {90, 1}, {91, 100}, {92, 10},
            {93, 100}, {94, 3}, {95, 1}, {96, 100}, {97, 10},
            // المساء
            {98, 1}, {99, 3}, {100, 1}, {101, 1}, {102, 1}, {103, 4}, {104, 1}, {105, 3},
            {106, 7}, {107, 1}, {108, 1}, {109, 3}, {110, 3}, {111, 1}, {112, 1}, {113, 1},
            {114, 100}, {115, 10}, {116, 100}, {117, 3}, {118, 10},
    };

    /** خطوة واحدة على الشاشة: ذكر (أو جزء منه) وعدده. */
    static final class Step {
        final Dhikr.Item item;
        final String text;
        /** اللي بين القوسين في آخر النص («سبع مرات»)، أو فاضي. */
        final String note;
        final int count;

        Step(Dhikr.Item item, String text, String note, int count) {
            this.item = item;
            this.text = text;
            this.note = note;
            this.count = count;
        }
    }

    // ---------- الخطوات ----------

    /** خطوات الباب بالترتيب. prayer بيفرق في أذكار بعد الصلاة بس. */
    static List<Step> steps(List<Dhikr.Item> items, int prayer) {
        List<Step> out = new ArrayList<>();
        for (Dhikr.Item it : items) {
            if (it.chapterId == AFTER_PRAYER) afterPrayer(out, it, prayer);
            else add(out, it, it.text, count(it.id));
        }
        return out;
    }

    /** عدد الذكر من الجدول؛ اللي مش فيه مرة واحدة. */
    static int count(int id) {
        for (int[] c : COUNTS) {
            if (c[0] == id) return c[1];
        }
        return 1;
    }

    /** أذكار بعد الصلاة: فيها نصوص العدد بتاعها على جزء منها بس، وأذكار لصلوات معيّنة. */
    private static void afterPrayer(List<Step> out, Dhikr.Item it, int prayer) {
        String[] p;
        switch (it.id) {
            case 66: // الاستغفار ثلاثًا، وبعده الباقي مرة
                p = cut(it.text, "(ثَلاَثَاً)");
                break;
            case 67: // «[ثلاثاً]» على التهليل بس
                p = cut(it.text, "[ثلاثاً]");
                break;
            case 69: // كل تسبيحة ٣٣ لوحدها، وبعدهم التهليل مرة
                p = cut(it.text, "(ثلاثاً وثلاثين)");
                if (p.length < 2) break;
                for (String one : p[0].split("،")) {
                    add(out, it, one.trim().replaceFirst("^وَ", ""), 33);
                }
                add(out, it, p[1], 1);
                return;
            case 72: // عشر مرات بعد الفجر والمغرب بس
                if (prayer == PrayerTimes.FAJR || prayer == PrayerTimes.MAGHRIB) {
                    add(out, it, it.text, 10);
                }
                return;
            case 73:
                if (prayer == PrayerTimes.FAJR) add(out, it, it.text, 1);
                return;
            default:
                add(out, it, it.text, 1);
                return;
        }
        for (int i = 0; i < p.length; i++) add(out, it, p[i], p.length == 2 && i == 0 ? 3 : 1);
    }

    /** يقسم النص عند علامة العدد؛ ولو العلامة مش موجودة يرجّعه كله. */
    private static String[] cut(String text, String mark) {
        int i = text.indexOf(mark);
        if (i < 0) return new String[]{text};
        return new String[]{text.substring(0, i).trim(),
                text.substring(i + mark.length()).replaceFirst("^[،\\s]+", "")};
    }

    private static void add(List<Step> out, Dhikr.Item it, String text, int count) {
        String t = text.trim(), note = "";
        int open = t.lastIndexOf('(');
        if (open > 0 && t.endsWith(")")) {
            note = t.substring(open + 1, t.length() - 1).trim();
            t = t.substring(0, open).trim();
        }
        out.add(new Step(it, ayahs(t), note, count));
    }

    /** النجوم اللي بين الآيات في القاعدة بتبقى علامة آية برقمها، وكل سورة في سطر. */
    static String ayahs(String t) {
        if (t.indexOf('﴿') < 0) return t;
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch == '﴿') n = 0;
            if (ch == '*' || ch == '﴾') {
                sb.append(Quran.ayaMark(++n).replaceFirst("\\s+$", ""));
            }
            if (ch != '*') sb.append(ch);
        }
        return sb.toString().replaceAll("﴾\\.?\\s*(?=\\S)", "﴾\n").replaceAll("﴾\\.$", "﴾");
    }

    // ---------- العدّ ----------

    final List<Step> steps;
    /** الباقي في كل خطوة: اللي يعدّي ذكر ويرجع له يلاقيه مكان ما وقف. */
    private final int[] left;
    private int index;

    AdhkarSession(List<Step> steps) {
        this.steps = steps;
        left = new int[steps.size()];
        for (int i = 0; i < left.length; i++) left[i] = steps.get(i).count;
    }

    int index() {
        return index;
    }

    boolean finished() {
        return index >= left.length;
    }

    Step step() {
        return steps.get(index);
    }

    int left() {
        return left[index];
    }

    /** عدّة. بيرجّع الباقي، أو −١ لو الذكر خلص خلاص (الضغطات الزيادة وهو بينقل مابتتحسبش). */
    int tap() {
        if (finished() || left[index] == 0) return -1;
        return --left[index];
    }

    void next() {
        if (finished()) return;
        index++;
        if (!finished() && left[index] == 0) left[index] = steps.get(index).count;
    }

    /** اللي قبله؛ ولو كان خلص بيبدأ عدّه من الأول. */
    boolean previous() {
        if (index == 0) return false;
        index--;
        if (left[index] == 0) left[index] = steps.get(index).count;
        return true;
    }

    /** يرجّع عدّة واحدة، ولو لسه في أول الذكر يرجع لآخر عدّة في اللي قبله. */
    boolean undo() {
        if (!finished() && left[index] < steps.get(index).count) {
            left[index]++;
            return true;
        }
        if (index == 0) return false;
        index--;
        if (left[index] == 0) left[index] = 1;
        return true;
    }

    // ---------- الحفظ ----------

    /** «اليوم|المكان|الباقي،الباقي…» */
    String save(String day) {
        StringBuilder sb = new StringBuilder(day).append('|').append(index).append('|');
        for (int i = 0; i < left.length; i++) sb.append(i == 0 ? "" : ",").append(left[i]);
        return sb.toString();
    }

    /** الجلسة المحفوظة دي خلصت في اليوم ده؟ */
    static boolean done(String saved, String day) {
        String[] p = saved == null ? new String[0] : saved.split("\\|");
        if (p.length != 3 || !p[0].equals(day)) return false;
        int n = p[2].split(",").length;
        // اتقفلت في الوقفة القصيرة بعد آخر عدّة: خلصت برضه
        return p[1].equals(String.valueOf(n))
                || p[1].equals(String.valueOf(n - 1)) && p[2].endsWith(n == 1 ? "0" : ",0");
    }

    /** يكمّل من المحفوظ لو من نفس اليوم ونفس الخطوات، وإلا بيفضل من الأول. */
    void restore(String saved, String day) {
        String[] p = saved == null ? new String[0] : saved.split("\\|");
        if (p.length != 3 || !p[0].equals(day)) return;
        String[] l = p[2].split(",");
        if (l.length != left.length) return;
        try {
            int at = Integer.parseInt(p[1]);
            int[] was = new int[l.length];
            for (int i = 0; i < l.length; i++) {
                was[i] = Integer.parseInt(l[i]);
                if (was[i] < 0 || was[i] > steps.get(i).count) return;
            }
            if (at < 0 || at > l.length) return;
            System.arraycopy(was, 0, left, 0, l.length);
            index = at;
            // اتقفلت في الوقفة القصيرة بعد آخر عدّة
            if (!finished() && left[index] == 0) next();
        } catch (NumberFormatException ignored) {
        }
    }
}
