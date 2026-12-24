package com.salah.app;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

/**
 * «حارس الأذان»: بيقارن الأذان اللي كان المفروض يطلع باللي طلع فعلًا، ولو واحد ضاع بيقول أنهي أذان
 * والسبب الغالب وزرار التصليح. الكلام عن التنبيه بس، عمره ما يقول إن الصلاة نفسها فاتت.
 */
final class AdhanGuard {

    private static final String LOG = "guard_log";
    private static final String SEEN = "guard_seen";
    private static final String NOTIFIED = "guard_notified";
    private static final String CLOCK = "guard_clock";
    static final int NOTIF_ID = 95;
    private static final long DAY = 24 * 3600000L;

    /** أنواع التصليح. */
    static final int FIX_EXACT = 1, FIX_BATTERY = 2, FIX_NOTIFICATIONS = 3, FIX_VOLUME = 4,
            FIX_AUTOSTART = 5, FIX_FULL_SCREEN = 6, FIX_NONE = 0;

    private AdhanGuard() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("salah", Context.MODE_PRIVATE);
    }

    private static List<GuardLog.Entry> load(Context c) {
        return GuardLog.parse(sp(c).getString(LOG, ""));
    }

    // commit مش apply: العملية ممكن تتقفل بعد الأذان على طول
    private static void save(Context c, List<GuardLog.Entry> all) {
        sp(c).edit().putString(LOG, GuardLog.join(all)).commit();
    }

    static long bootAt() {
        return System.currentTimeMillis() - SystemClock.elapsedRealtime();
    }

    /** مع كل جدولة: دي الأذانات اللي المفروض تطلع. */
    static synchronized void expect(Context c, List<GuardLog.Entry> upcoming) {
        save(c, GuardLog.expect(load(c), upcoming, System.currentTimeMillis()));
        sp(c).edit().putLong(CLOCK, bootAt()).apply();
    }

    /** وصل تنبيه أذان. بيرجّع false لو وصل قبل كده (تنبيه متكرر). */
    static synchronized boolean fired(Context c, int prayer, long due) {
        List<GuardLog.Entry> all = load(c);
        GuardLog.Entry e = GuardLog.find(all, due, prayer);
        // أذان مقفول: المنبّه بيحدّث الإشعار بس، ومايتكتبش إنه «طلع»
        if (e == null && Prefs.adhanMode(c, prayer) == Prefs.MODE_OFF) return true;
        if (e == null) {
            e = new GuardLog.Entry(due, prayer, Prefs.adhanMode(c, prayer), 0, 0);
            all.add(e);
        }
        if (e.fired > 0) return false;
        e.fired = System.currentTimeMillis();
        save(c, all);
        return true;
    }

    /** أذان متجدول وقته ده بالظبط ولسه ماوصلش؟ */
    static boolean waiting(Context c, int prayer, long due) {
        GuardLog.Entry e = GuardLog.find(load(c), due, prayer);
        return e != null && e.fired == 0 && e.result != GuardLog.OFF;
    }

    /** النتيجة: الأذان اشتغل، أو إشعار، أو النظام منع، أو الصوت فشل. */
    static synchronized void result(Context c, int prayer, long due, int result) {
        if (due <= 0) return;
        List<GuardLog.Entry> all = load(c);
        GuardLog.Entry e = GuardLog.find(all, due, prayer);
        if (e == null) return;
        if (e.fired == 0) e.fired = System.currentTimeMillis();
        e.result = result;
        save(c, all);
    }

    /** الموبايل كان مقفول، أو الساعة اتغيّرت: اللي ماطلعش قبل دلوقتي مش عطل. */
    static synchronized void forgive(Context c) {
        List<GuardLog.Entry> all = load(c);
        long now = System.currentTimeMillis();
        for (GuardLog.Entry e : all) {
            if (e.fired == 0 && e.due <= now) e.result = GuardLog.OFF;
        }
        save(c, all);
    }

    /** الساعة اتغيّرت بجد (أكتر من دقيقتين)، مش تظبيط الشبكة العادي؟ */
    static boolean clockJumped(Context c) {
        long old = sp(c).getLong(CLOCK, 0);
        return old != 0 && Math.abs(old - bootAt()) > 2 * 60000L;
    }

    /** آخر ١٠ أذانات فاتت، الأحدث الأول. */
    static List<GuardLog.Entry> history(Context c) {
        return GuardLog.history(load(c), System.currentTimeMillis(), 10);
    }

    static int status(Context c, GuardLog.Entry e) {
        return GuardLog.status(e, System.currentTimeMillis(), since(c));
    }

    /** اللي قبل آخر تشغيل للموبايل أو قبل تثبيت التطبيق عليه (بيانات منقولة) مانعرفش عنه. */
    private static long since(Context c) {
        long installed = 0;
        try {
            installed = c.getPackageManager().getPackageInfo(c.getPackageName(), 0)
                    .firstInstallTime;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            // نكتفي بوقت التشغيل
        }
        return Math.max(bootAt(), installed);
    }

    /** الأذان اللي ضاع في آخر ٢٤ ساعة والمستخدم لسه ماشافش كارته، أو null. */
    static GuardLog.Entry problem(Context c) {
        long now = System.currentTimeMillis();
        return GuardLog.lastProblem(load(c), now, since(c),
                Math.max(now - DAY, sp(c).getLong(SEEN, 0)));
    }

    /** «تمام» في الكارت: ماتظهرش تاني للأذان ده. */
    static void seen(Context c, GuardLog.Entry e) {
        sp(c).edit().putLong(SEEN, e.due).apply();
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(NOTIF_ID);
    }

    /** لسه وقت الصلاة دي داخل (ماجاش وقت اللي بعدها) والمستخدم ماسجّلهاش؟ */
    static boolean stillTime(Context c, GuardLog.Entry e) {
        long next = Scheduler.nextPrayer(c)[1];
        long now = System.currentTimeMillis();
        if (e.due > now || now - e.due > 12 * 3600000L || next <= now) return false;
        int[] cur = PrayerLog.current((int) Scheduler.nextPrayer(c)[0], PrayerLog.isToday(next));
        return cur[0] == e.prayer && !(e.prayer == PrayerTimes.FAJR && now > sunrise(c))
                && PrayerLog.stateOn(c, Progress.dayKey(cur[1]), e.prayer) == PrayerLog.NOT_PRAYED;
    }

    private static long sunrise(Context c) {
        return Scheduler.toMillis(0, Scheduler.timesFor(c, 0)[PrayerTimes.SUNRISE]);
    }

    /**
     * بيتنادى من أي تنبيه بيصحّي التطبيق: لو فيه أذان ضاع ولسه ماقلناش، إشعار واحد هادي.
     * الرئيسية مابتناديهاش، لأن الكارت بيبان فيها.
     */
    static void check(Context c) {
        try {
            GuardLog.Entry e = problem(c);
            if (e == null || sp(c).getLong(NOTIFIED, 0) >= e.due) return;
            sp(c).edit().putLong(NOTIFIED, e.due).apply();
            Intent open = new Intent(c, GuardActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            Notifications.showWith(c, Notifications.CH_REMINDER, NOTIF_ID, title(e), reason(c, e),
                    android.app.PendingIntent.getActivity(c, 94, open,
                            android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                    | android.app.PendingIntent.FLAG_IMMUTABLE));
        } catch (Exception ignored) {
        }
    }

    static String clock(long millis) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(millis);
        return TimesCard.digits(PrayerTimes.format(cal.get(java.util.Calendar.HOUR_OF_DAY)
                + cal.get(java.util.Calendar.MINUTE) / 60.0));
    }

    /** «أذان العصر ماطلعش الساعة ٢:٤٥ م». */
    static String title(GuardLog.Entry e) {
        String what = (e.mode == Prefs.MODE_NOTIFY ? "تنبيه " : "أذان ") + PrayerTimes.NAMES[e.prayer];
        return what + (e.fired > 0 ? " وصل من غير صوت الساعة " : " ماطلعش الساعة ") + clock(e.due);
    }

    // ---------- السبب والتصليح ----------

    static final class Check {
        final String label, value;
        final boolean ok;
        final int fix;

        Check(String label, String value, boolean ok, int fix) {
            this.label = label;
            this.value = value;
            this.ok = ok;
            this.fix = fix;
        }
    }

    static boolean notificationsOn(Context c) {
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            return nm == null || nm.areNotificationsEnabled();
        } catch (Exception e) {
            return true;
        }
    }

    /** شاشة الأذان على القفل مسموحة؟ (أندرويد ١٤+ بس اللي بيسأل). */
    static boolean fullScreenAllowed(Context c) {
        if (Build.VERSION.SDK_INT < 34) return true;
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            return nm == null || nm.canUseFullScreenIntent();
        } catch (Exception e) {
            return true;
        }
    }

    /** كل اللي الأذان محتاجه على الموبايل ده، الأهم الأول. */
    static List<Check> checks(Context c) {
        List<Check> out = new ArrayList<>();
        boolean exact = Scheduler.canExact(c);
        out.add(new Check("التنبيهات الدقيقة", exact ? "مسموحة" : "ممنوعة، والأذان ممكن يتأخر",
                exact, FIX_EXACT));
        boolean restricted = AdhanCheck.backgroundRestricted(c);
        boolean free = AdhanCheck.batteryFree(c) && !restricted;
        out.add(new Check("الشغل في الخلفية", free ? "مسموح"
                : restricted ? "مقفول من إعدادات البطارية" : "عليه توفير بطارية", free, FIX_BATTERY));
        boolean notif = notificationsOn(c);
        out.add(new Check("الإشعارات", notif ? "مسموحة" : "ممنوعة", notif, FIX_NOTIFICATIONS));
        int vol = AdhanCheck.alarmVolume(c);
        out.add(new Check("صوت المنبّه", vol == 0 ? "على صفر، والأذان بيطلع عليه" : "شغّال",
                vol != 0, FIX_VOLUME));
        if (Prefs.adhanScreen(c)) {
            boolean full = fullScreenAllowed(c);
            out.add(new Check("شاشة الأذان على القفل", full ? "مسموحة" : "محتاجة سماح",
                    full, FIX_FULL_SCREEN));
        }
        return out;
    }

    /** أول حاجة ناقصة، وإلا التشغيل التلقائي بتاع الشركة (مفيش طريقة نقراه من الكود). */
    static int likelyFix(Context c) {
        for (Check k : checks(c)) {
            if (!k.ok && k.fix != FIX_FULL_SCREEN) return k.fix;
        }
        return AdhanCheck.knownMaker() ? FIX_AUTOSTART : FIX_NONE;
    }

    static String reason(Context c, GuardLog.Entry e) {
        String s;
        switch (likelyFix(c)) {
            case FIX_EXACT:
                s = "السبب الغالب: التنبيهات الدقيقة ممنوعة لصلاتي";
                break;
            case FIX_BATTERY:
                s = "السبب الغالب: توفير البطارية قفل التطبيق في الخلفية";
                break;
            case FIX_NOTIFICATIONS:
                s = "السبب الغالب: إشعارات صلاتي مقفولة";
                break;
            case FIX_VOLUME:
                s = "صوت المنبّه على صفر، والأذان بيطلع عليه";
                break;
            case FIX_AUTOSTART:
                s = "السبب الغالب: " + AdhanCheck.makerName()
                        + " بيقفل التطبيقات في الخلفية. فعّل «التشغيل التلقائي» لصلاتي";
                break;
            default:
                s = "النظام ماصحّاش التطبيق في الوقت ده";
        }
        return stillTime(c, e) ? s + ". لسه وقت " + PrayerTimes.NAMES[e.prayer] + " داخل" : s;
    }

    static String fixLabel(int fix) {
        switch (fix) {
            case FIX_AUTOSTART:
                return "افتح التشغيل التلقائي";
            case FIX_VOLUME:
                return "علّي صوت المنبّه";
            case FIX_NONE:
                return "جرّب الأذان";
            default:
                return "اسمح دلوقتي";
        }
    }

    static void fix(Activity a, int fix) {
        try {
            switch (fix) {
                case FIX_EXACT:
                    if (Build.VERSION.SDK_INT >= 31) {
                        a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + a.getPackageName())));
                    }
                    return;
                case FIX_BATTERY:
                    if (AdhanCheck.backgroundRestricted(a)) AdhanCheck.openAppSettings(a);
                    else AdhanCheck.askBattery(a);
                    return;
                case FIX_NOTIFICATIONS:
                    a.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName()));
                    return;
                case FIX_VOLUME:
                    a.startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS));
                    return;
                case FIX_FULL_SCREEN:
                    if (Build.VERSION.SDK_INT >= 34) {
                        a.startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                Uri.parse("package:" + a.getPackageName())));
                        return;
                    }
                    break;
                case FIX_AUTOSTART:
                    AdhanCheck.openAutostart(a);
                    return;
                default:
                    AdhanCheck.testInOneMinute(a);
                    android.widget.Toast.makeText(a, "اقفل الشاشة واستنى دقيقة",
                            android.widget.Toast.LENGTH_LONG).show();
                    return;
            }
        } catch (Exception ignored) {
            // الشاشة دي مش موجودة على الموبايل ده
        }
        AdhanCheck.openAppSettings(a);
    }
}
