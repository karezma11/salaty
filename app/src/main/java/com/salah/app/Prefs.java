package com.salah.app;

import android.content.Context;
import android.content.SharedPreferences;

/** إعدادات التطبيق المحفوظة على الجهاز. */
public final class Prefs {

    static final String FILE = "salah_prefs";

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static double lat(Context c) {
        return Double.longBitsToDouble(sp(c).getLong("lat", Double.doubleToLongBits(30.0444)));
    }

    public static double lng(Context c) {
        return Double.longBitsToDouble(sp(c).getLong("lng", Double.doubleToLongBits(31.2357)));
    }

    public static String city(Context c) {
        return sp(c).getString("city", "القاهرة");
    }

    public static void setLocation(Context c, String city, double lat, double lng) {
        sp(c).edit()
                .putString("city", city)
                .putLong("lat", Double.doubleToLongBits(lat))
                .putLong("lng", Double.doubleToLongBits(lng))
                .apply();
    }

    public static boolean hasLocation(Context c) {
        return sp(c).contains("lat");
    }

    public static int method(Context c) {
        return sp(c).getInt("method", 0);
    }

    public static void setMethod(Context c, int method) {
        sp(c).edit().putInt("method", method).apply();
    }

    /** 1 = شافعي ومالكي وحنبلي، 2 = حنفي */
    public static int asrFactor(Context c) {
        return sp(c).getInt("asr", 1);
    }

    public static void setAsrFactor(Context c, int factor) {
        sp(c).edit().putInt("asr", factor).apply();
    }

    /** تنبيه كل صلاة لوحدها: أذان، أو إشعار من غير صوت، أو مقفول. */
    public static final int MODE_ADHAN = 0;
    public static final int MODE_NOTIFY = 1;
    public static final int MODE_OFF = 2;

    public static int adhanMode(Context c, int prayer) {
        // "adhan" = الزرار القديم (قبل 3.20) اللي كان بيقفل الكل
        int old = sp(c).getBoolean("adhan", true) ? MODE_ADHAN : MODE_OFF;
        return sp(c).getInt("adhan_mode_" + prayer, old);
    }

    public static void setAdhanMode(Context c, int prayer, int mode) {
        sp(c).edit().putInt("adhan_mode_" + prayer, mode).apply();
    }

    /** فيه صلاة واحدة على الأقل ليها أذان. */
    public static boolean adhanEnabled(Context c) {
        for (int prayer : PrayerLog.FARD) {
            if (adhanMode(c, prayer) == MODE_ADHAN) return true;
        }
        return false;
    }

    /** آخر سورة فتحها المستخدم، و0 يعني لا شيء. */
    public static int lastSura(Context c) {
        return sp(c).getInt("last_sura", 0);
    }

    public static void setLastSura(Context c, int sura) {
        sp(c).edit().putInt("last_sura", sura).apply();
    }

    /** حجم خط المصحف. */
    public static int quranFontSize(Context c) {
        return sp(c).getInt("quran_font", 24);
    }

    public static void setQuranFontSize(Context c, int size) {
        sp(c).edit().putInt("quran_font", size).apply();
    }

    /** الفاصل بالدقائق بين تذكيرات الصلاة على النبي، و0 يعني مقفول. */
    public static int salawatMinutes(Context c) {
        return sp(c).getInt("salawat", 0);
    }

    public static void setSalawatMinutes(Context c, int minutes) {
        sp(c).edit().putInt("salawat", minutes).apply();
    }

    /** صوت الأذان المختار من Adhans.NAMES. */
    public static int adhanVoice(Context c) {
        return sp(c).getInt("adhan_voice", 0);
    }

    public static void setAdhanVoice(Context c, int index) {
        sp(c).edit().putInt("adhan_voice", index).apply();
    }

    /** آخر مكان اتسمع في التلاوة («كمّل من آخر مرة»). */
    public static int listenSura(Context c) {
        return sp(c).getInt("listen_sura", 0);
    }

    public static int listenAyah(Context c) {
        return sp(c).getInt("listen_ayah", 1);
    }

    public static void setListenPos(Context c, int sura, int ayah) {
        sp(c).edit().putInt("listen_sura", sura).putInt("listen_ayah", ayah).apply();
    }

    /** منبّه السحور: كام دقيقة قبل الإمساك (0 = مقفول). */
    public static int suhoorMinutes(Context c) {
        return sp(c).getInt("suhoor_minutes", 60);
    }

    public static void setSuhoorMinutes(Context c, int m) {
        sp(c).edit().putInt("suhoor_minutes", m).apply();
    }

    /** إشعار الإفطار بالدعاء عند المغرب في رمضان. */
    public static boolean iftarNotify(Context c) {
        return sp(c).getBoolean("iftar_notify", true);
    }

    public static void setIftarNotify(Context c, boolean on) {
        sp(c).edit().putBoolean("iftar_notify", on).apply();
    }

    /** تذكير سورة الكهف يوم الجمعة: الساعة (0 = مقفول). */
    public static int kahfHour(Context c) {
        return sp(c).getInt("kahf_hour", 9);
    }

    public static void setKahfHour(Context c, int h) {
        sp(c).edit().putInt("kahf_hour", h).apply();
    }

    /** تنبيه بداية الثلث الأخير من الليل (مقفول من الأول). */
    public static boolean qiyamAlarm(Context c) {
        return sp(c).getBoolean("qiyam_alarm", false);
    }

    public static void setQiyamAlarm(Context c, boolean on) {
        sp(c).edit().putBoolean("qiyam_alarm", on).apply();
    }

    /** الأذان بيبدأ واطي ويعلى بالتدريج. */
    public static boolean adhanFade(Context c) {
        return sp(c).getBoolean("adhan_fade", true);
    }

    public static void setAdhanFade(Context c, boolean on) {
        sp(c).edit().putBoolean("adhan_fade", on).apply();
    }

    /** قلب الموبايل على وشه يوقف الأذان. */
    public static boolean adhanFlip(Context c) {
        return sp(c).getBoolean("adhan_flip", true);
    }

    public static void setAdhanFlip(Context c, boolean on) {
        sp(c).edit().putBoolean("adhan_flip", on).apply();
    }

    /** استخدام أذان الفجر الخاص (الصلاة خير من النوم). */
    public static boolean fajrAdhan(Context c) {
        return sp(c).getBoolean("adhan_fajr", true);
    }

    public static void setFajrAdhan(Context c, boolean on) {
        sp(c).edit().putBoolean("adhan_fajr", on).apply();
    }

    /** تعديل يدوي بالدقائق لكل صلاة (من -٣٠ إلى +٣٠). */
    public static int offset(Context c, int prayer) {
        return sp(c).getInt("offset_" + prayer, 0);
    }

    public static void setOffset(Context c, int prayer, int minutes) {
        sp(c).edit().putInt("offset_" + prayer, minutes).apply();
    }

    /** الإقامة بعد الأذان بكام دقيقة، تقريبي وبيتغيّر لكل صلاة حسب مسجد المستخدم. */
    private static final int[] IQAMA_DEFAULT = {20, 0, 15, 15, 7, 15};

    /** دقائق الإقامة لصلاة معيّنة، و0 يعني من غير عدّ. */
    public static int iqamaMinutes(Context c, int prayer) {
        if (prayer < 0 || prayer >= IQAMA_DEFAULT.length || prayer == PrayerTimes.SUNRISE) return 0;
        // "iqama" = القيمة الواحدة القديمة (قبل 3.25)، بتفضل لحد ما يغيّر الصلاة دي
        int old = sp(c).getInt("iqama", 0);
        return sp(c).getInt("iqama_" + prayer, old > 0 ? old : IQAMA_DEFAULT[prayer]);
    }

    public static void setIqamaMinutes(Context c, int prayer, int minutes) {
        sp(c).edit().putInt("iqama_" + prayer, minutes).apply();
    }

    /** العدّ للإقامة في الرئيسية والإشعار والويدجت. */
    static boolean iqamaCount(Context c) {
        return sp(c).getBoolean("iqama_count", true);
    }

    static void setIqamaCount(Context c, boolean on) {
        sp(c).edit().putBoolean("iqama_count", on).apply();
    }

    /** إشعار «قربت الإقامة»: اللي كان مفعّله زمان بيفضل، والباقي مقفول من الأول. */
    static boolean iqamaNotify(Context c) {
        return sp(c).getBoolean("iqama_notify", sp(c).getInt("iqama", 0) > 0);
    }

    static void setIqamaNotify(Context c, boolean on) {
        sp(c).edit().putBoolean("iqama_notify", on).apply();
    }

    /** شاشة الأذان على القفل (الشكل «ب» المحراب). */
    static boolean adhanScreen(Context c) {
        return sp(c).getBoolean("adhan_screen", true);
    }

    static void setAdhanScreen(Context c, boolean on) {
        sp(c).edit().putBoolean("adhan_screen", on).apply();
    }

    /** إشعار دائم بمواقيت اليوم. */
    public static boolean persistentTimes(Context c) {
        return sp(c).getBoolean("persistent", true);
    }

    public static void setPersistentTimes(Context c, boolean on) {
        sp(c).edit().putBoolean("persistent", on).apply();
    }

    /** 0 حسب النظام، 1 فاتح، 2 غامق. */
    public static int theme(Context c) {
        return sp(c).getInt("theme", 0);
    }

    public static void setTheme(Context c, int mode) {
        sp(c).edit().putInt("theme", mode).apply();
    }

    /** آخر آية وقف عندها المستخدم في سورة معينة. */
    public static int lastAyah(Context c, int sura) {
        return sp(c).getInt("last_ayah_" + sura, 1);
    }

    public static void setLastAyah(Context c, int sura, int ayah) {
        if (ayah < 1) return;
        sp(c).edit().putInt("last_ayah_" + sura, ayah).apply();
    }

    /** تعديل التقويم الهجري بالأيام (من -2 إلى +2) حسب الرؤية المحلية. */
    public static int hijriOffset(Context c) {
        return sp(c).getInt("hijri_offset", 0);
    }

    /** التعديل اليدوي بيمسح أوائل الشهور اللي اتثبّتت من «ليلة الرؤية». */
    public static void setHijriOffset(Context c, int days) {
        sp(c).edit().putInt("hijri_offset", days).remove("hijri_starts").apply();
    }

    /** أوائل الشهور المتأكدة من الإعلان الرسمي (Hijri.parseStarts). */
    static String hijriStarts(Context c) {
        return sp(c).getString("hijri_starts", "");
    }

    static void setHijriStarts(Context c, String starts) {
        sp(c).edit().putString("hijri_starts", starts).apply();
    }

    /** يسأل ليلة ٢٩ شعبان ورمضان وذو القعدة الإعلان قال إيه. */
    static boolean ruyaAsk(Context c) {
        return sp(c).getBoolean("ruya_ask", true);
    }

    static void setRuyaAsk(Context c, boolean on) {
        sp(c).edit().putBoolean("ruya_ask", on).apply();
    }

    public static boolean fastingReminder(Context c) {
        return sp(c).getBoolean("fasting_reminder", true);
    }

    public static void setFastingReminder(Context c, boolean on) {
        sp(c).edit().putBoolean("fasting_reminder", on).apply();
    }

    /** القارئ المختار. */
    public static String reciter(Context c) {
        return sp(c).getString("reciter", "basit");
    }

    public static void setReciter(Context c, String id) {
        sp(c).edit().putString("reciter", id).apply();
    }

    /** تكبير خط التطبيق كله: 1.0 عادي، لحد 1.4. */
    public static float fontScale(Context c) {
        return sp(c).getFloat("font_scale", 1.0f);
    }

    /** المستخدم اختار حجم من جوه التطبيق؟ وإلا بنمشي على حجم خط الموبايل. */
    public static boolean fontScaleChosen(Context c) {
        return sp(c).contains("font_scale");
    }

    /** scale = 0 يعني زي حجم خط الموبايل. */
    public static void setFontScale(Context c, float scale) {
        if (scale <= 0) sp(c).edit().remove("font_scale").apply();
        else sp(c).edit().putFloat("font_scale", scale).apply();
    }

    /** السما الحيّة ورا رأس الرئيسية. */
    static boolean liveSky(Context c) {
        return sp(c).getBoolean("live_sky", true);
    }

    static void setLiveSky(Context c, boolean on) {
        sp(c).edit().putBoolean("live_sky", on).apply();
    }

    /** من غير حركة مستمرة (نجوم بتلمع، قنديل بيتمرجح). */
    static boolean lessMotion(Context c) {
        return sp(c).getBoolean("less_motion", false);
    }

    static void setLessMotion(Context c, boolean on) {
        sp(c).edit().putBoolean("less_motion", on).apply();
    }

    /** الكلمة بتنوّر مع القارئ (للقراء اللي ليهم توقيتات). */
    static boolean wordLight(Context c) {
        return sp(c).getBoolean("word_light", true);
    }

    static void setWordLight(Context c, boolean on) {
        sp(c).edit().putBoolean("word_light", on).apply();
    }

    /** شكل شاشة التلاوة من ReciteStyle، و0 = الشكل العادي. */
    static int reciteScreen(Context c) {
        int id = sp(c).getInt("recite_screen", ReciteStyle.CLASSIC);
        return id < 0 || id > ReciteStyle.COUNT ? ReciteStyle.CLASSIC : id;
    }

    /** نور الكلمة من ١ لـ ١٢ (لو ماتختارش: اللي الشكل بيجي بيه)، و0 = الآية كلها من غير كلمات. */
    static int reciteLight(Context c, ReciteStyle style) {
        if (!wordLight(c)) return 0;
        int light = sp(c).getInt("recite_light", 0);
        return light < 1 || light > ReciteStyle.LIGHTS.length ? style.light : light;
    }

    static void setRecite(Context c, int screen, int light) {
        SharedPreferences.Editor e = sp(c).edit().putInt("recite_screen", screen);
        if (screen != ReciteStyle.CLASSIC) {
            e.putBoolean("word_light", light > 0);
            if (light > 0) e.putInt("recite_light", light);
        }
        e.apply();
    }

    /** شاف دعوة الأشكال الجديدة في شاشة السورة، أو قفلها. */
    static boolean seenRecite(Context c) {
        return sp(c).getBoolean("seen_recite", false) || reciteScreen(c) != ReciteStyle.CLASSIC;
    }

    static void setSeenRecite(Context c) {
        sp(c).edit().putBoolean("seen_recite", true).apply();
    }

    public static boolean adhkarReminder(Context c) {
        return sp(c).getBoolean("adhkar_reminder", true);
    }

    public static void setAdhkarReminder(Context c, boolean on) {
        sp(c).edit().putBoolean("adhkar_reminder", on).apply();
    }

    public static boolean keepScreenOn(Context c) {
        return sp(c).getBoolean("keep_screen_on", true);
    }

    public static void setKeepScreenOn(Context c, boolean on) {
        sp(c).edit().putBoolean("keep_screen_on", on).apply();
    }

    public static boolean seenWelcome(Context c) {
        return sp(c).getBoolean("seen_welcome", false);
    }

    public static void setSeenWelcome(Context c, boolean v) {
        sp(c).edit().putBoolean("seen_welcome", v).apply();
    }

    /** كتاب التفسير المختار. */
    public static String tafsirBook(Context c) {
        return sp(c).getString("tafsir_book", "mokhtasar");
    }

    public static void setTafsirBook(Context c, String id) {
        sp(c).edit().putString("tafsir_book", id).apply();
    }

    /** كتم الموبايل أثناء الصلاة. */
    public static boolean silencePrayer(Context c) {
        return sp(c).getBoolean("silence_prayer", false);
    }

    public static void setSilencePrayer(Context c, boolean on) {
        sp(c).edit().putBoolean("silence_prayer", on).apply();
    }

    /** مدة الكتم بالدقائق. */
    public static int silenceMinutes(Context c) {
        return sp(c).getInt("silence_minutes", 15);
    }

    public static void setSilenceMinutes(Context c, int m) {
        sp(c).edit().putInt("silence_minutes", m).apply();
    }

    /** وضع الإزعاج الأصلي قبل الكتم، عشان نرجّعه. */
    public static int savedFilter(Context c) {
        return sp(c).getInt("saved_filter", 0);
    }

    public static void setSavedFilter(Context c, int f) {
        sp(c).edit().putInt("saved_filter", f).apply();
    }

    /** تنبيه قبل الأذان بكام دقيقة، و0 يعني مقفول. */
    public static int preAdhanMinutes(Context c) {
        return sp(c).getInt("pre_adhan", 0);
    }

    public static void setPreAdhanMinutes(Context c, int m) {
        sp(c).edit().putInt("pre_adhan", m).apply();
    }
}
