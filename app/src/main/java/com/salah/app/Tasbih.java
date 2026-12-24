package com.salah.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * عدّاد السبحة: العدد اللي على الشاشة، ومجموع كل ذكر في آخر ٧ أيام. العدّ في الذاكرة والحفظ
 * بينادي عليه من الشاشة كل شوية، عشان الضغط السريع مايستناش القرص.
 */
final class Tasbih {

    static final String[] PHRASES = {
            "سبحان الله", "الحمد لله", "الله أكبر", "لا إله إلا الله",
            "أستغفر الله", "اللهم صلِّ وسلم على نبينا محمد",
            "سبحان الله وبحمده، سبحان الله العظيم",
            "لا حول ولا قوة إلا بالله"
    };

    static final int DAYS = 7;
    static final int MAX_PHRASE = 120;

    // ---------- الحساب ----------

    /** الهزّة الأقوى: كل ٣٣ (الحبّة الدهبي) وعند الهدف. */
    static boolean strong(int count, int target) {
        return count > 0 && (count % 33 == 0 || count == target);
    }

    /** سطر الهدف تحت العدد، وفاضي من غير هدف. */
    static String goal(int count, int target) {
        if (target <= 0) return "";
        return count < target
                ? "الهدف " + Ui.arabicDigits(target) + " · باقي " + Ui.arabicDigits(target - count)
                : "كمّلت الهدف: " + Ui.arabicDigits(target);
    }

    /** المجموع في يوم من سجل زي «2026-12-24=66;2026-12-23=100». */
    static int on(String log, String day) {
        for (String e : log.split(";")) {
            if (e.startsWith(day + "=")) return total(e);
        }
        return 0;
    }

    /** مجموع الأيام من oldest لحد دلوقتي. */
    static int since(String log, String oldest) {
        int n = 0;
        for (String e : log.split(";")) {
            if (e.compareTo(oldest) >= 0) n += total(e);
        }
        return n;
    }

    /** السجل بعد ما مجموع اليوم يبقى total؛ والأيام اللي قبل oldest بتتشال. */
    static String put(String log, String day, int total, String oldest) {
        StringBuilder sb = new StringBuilder();
        if (total > 0) sb.append(day).append('=').append(total);
        for (String e : log.split(";")) {
            if (total(e) == 0 || e.startsWith(day + "=") || e.compareTo(oldest) < 0) continue;
            if (sb.length() > 0) sb.append(';');
            sb.append(e);
        }
        return sb.toString();
    }

    private static int total(String entry) {
        try {
            return Math.max(0, Integer.parseInt(entry.substring(entry.indexOf('=') + 1)));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** أذكار المستخدم: سطر لكل واحد «u1» وtab والنص. بيرجّع {المفتاح، النص}. */
    static List<String[]> mine(String raw) {
        List<String[]> out = new ArrayList<>();
        for (String line : raw.split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0 && tab < line.length() - 1) {
                out.add(new String[]{line.substring(0, tab), line.substring(tab + 1)});
            }
        }
        return out;
    }

    /** يضيف ذكر ويرجّع القايمة الجديدة، أو نفسها لو النص فاضي. */
    static String addMine(String raw, String text) {
        String t = text.replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return raw;
        if (t.length() > MAX_PHRASE) t = t.substring(0, MAX_PHRASE).trim();
        int last = 0;
        for (String[] m : mine(raw)) {
            try {
                last = Math.max(last, Integer.parseInt(m[0].substring(1)));
            } catch (NumberFormatException ignored) {
            }
        }
        return raw + (raw.isEmpty() ? "" : "\n") + "u" + (last + 1) + "\t" + t;
    }

    static String removeMine(String raw, String key) {
        StringBuilder sb = new StringBuilder();
        for (String[] m : mine(raw)) {
            if (m[0].equals(key)) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(m[0]).append('\t').append(m[1]);
        }
        return sb.toString();
    }

    // ---------- المحفوظ ----------

    private final SharedPreferences data;
    private final SharedPreferences settings;
    private String key;
    private String phrase;
    private int count;
    private String log;
    private int today;
    private int before;
    private String day;
    private String oldest;
    private long dayStart;
    private long dayEnd;

    Tasbih(Context c) {
        data = c.getSharedPreferences("salah", Context.MODE_PRIVATE);
        settings = c.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE);
        key = data.getString("tasbih_phrase", "0");
        if (text(key) == null) key = "0";
        count = data.getInt("tasbih_count", 0);
        load();
    }

    /** بيقرا سجل الذكر الحالي ليوم النهارده. */
    private void load() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        dayStart = cal.getTimeInMillis();
        cal.add(Calendar.DAY_OF_MONTH, 1);
        dayEnd = cal.getTimeInMillis();
        day = Progress.dayKey(0);
        oldest = Progress.dayKey(DAYS - 1);
        phrase = text(key);
        log = log(key);
        today = on(log, day);
        before = since(log, oldest) - today;
    }

    private String log(String k) {
        return data.getString("tasbih_log_" + k, "");
    }

    /** لو نص الليل عدّى والشاشة مفتوحة: اللي فات يتحفظ على يومه ويبدأ يوم جديد. */
    void checkDay() {
        long now = System.currentTimeMillis();
        if (now >= dayStart && now < dayEnd) return;
        save();
        load();
    }

    void save() {
        log = put(log, day, today, oldest);
        data.edit().putString("tasbih_phrase", key).putInt("tasbih_count", count)
                .putString("tasbih_log_" + key, log).apply();
    }

    int count() {
        return count;
    }

    int today() {
        return today;
    }

    int week() {
        return before + today;
    }

    /** عدّة واحدة؛ true = الهزّة الأقوى. */
    boolean tap() {
        checkDay();
        count++;
        today++;
        return strong(count, target());
    }

    boolean undo() {
        if (count == 0) return false;
        checkDay();
        count--;
        if (today > 0) today--;
        return true;
    }

    /** بيصفّر العدد اللي على الشاشة بس؛ مجموع النهارده بيفضل. */
    void reset() {
        count = 0;
        save();
    }

    // ---------- الأذكار ----------

    /** {المفتاح، النص} للجاهز وبعده بتوع المستخدم. */
    List<String[]> all() {
        List<String[]> out = new ArrayList<>();
        for (int i = 0; i < PHRASES.length; i++) out.add(new String[]{"" + i, PHRASES[i]});
        out.addAll(mine(raw()));
        return out;
    }

    List<String[]> mine() {
        return mine(raw());
    }

    private String raw() {
        return data.getString("tasbih_mine", "");
    }

    private String text(String k) {
        for (String[] p : all()) {
            if (p[0].equals(k)) return p[1];
        }
        return null;
    }

    String phrase() {
        return phrase;
    }

    /** ذكر تاني بيبدأ من صفر؛ ونفس الذكر بيكمّل عدّه. */
    void choose(String k) {
        if (k.equals(key)) return;
        save();
        key = k;
        count = 0;
        load();
        save();
    }

    void add(String text) {
        String now = addMine(raw(), text);
        if (now.equals(raw())) return;
        data.edit().putString("tasbih_mine", now).apply();
        List<String[]> mine = mine(now);
        choose(mine.get(mine.size() - 1)[0]);
    }

    void delete(String k) {
        if (k.equals(key)) choose("0");
        data.edit().putString("tasbih_mine", removeMine(raw(), k))
                .remove("tasbih_log_" + k).apply();
    }

    /** {النهارده، آخر ٧ أيام} لأي ذكر. */
    int[] totals(String k) {
        String l = k.equals(key) ? put(log, day, today, oldest) : log(k);
        return new int[]{on(l, day), since(l, oldest)};
    }

    // ---------- الإعدادات ----------

    int target() {
        return settings.getInt("tasbih_target", 33);
    }

    void setTarget(int n) {
        settings.edit().putInt("tasbih_target", n).apply();
    }

    boolean volumeKeys() {
        return settings.getBoolean("tasbih_volume", false);
    }

    void setVolumeKeys(boolean on) {
        settings.edit().putBoolean("tasbih_volume", on).apply();
    }
}
