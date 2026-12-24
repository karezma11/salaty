package com.salah.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import java.util.Calendar;

/**
 * «منبّه الفجر»: بيرن مع الأذان أو قبله بكام دقيقة، والوقت بيتحسب من فجر كل يوم فبيمشي مع المواسم.
 * هنا الإعدادات والحساب والجدولة والإشعارات؛ الصوت في WakeService والشاشة في WakeActivity.
 */
final class WakeAlarm {

    static final int ID = 96, ID_ASK = 97;
    private static final String CHANNEL = "wake_v1";
    /** إشعار «رن ووقف»: تاج مختلف عشان مسح إشعار الخدمة مايشيلوش معاه. */
    private static final String TAG_ENDED = "ended";

    private static final int REQ_ALARM = 17, REQ_CHECK = 18;
    private static final int REQ_SCREEN = 65, REQ_SUHOOR = 66, REQ_SETTINGS = 67, REQ_TRIAL = 68,
            REQ_BUTTON = 69;

    /** «مع الأذان»: ثواني بعده، عشان نعرف الأذان اشتغل ولا النظام منعه. */
    static final long AFTER_ADHAN = 10000L;
    static final long TOO_LATE = 30 * 60000L;
    private static final long MINUTE = 60000L;
    static final long SNOOZE = 5 * MINUTE;
    private static final long ASK_AFTER = 5 * MINUTE, AGAIN_AFTER = 3 * MINUTE;

    static final int[] CHOICES = {0, 5, 10, 15, 20, 30, 45, 60};
    static final int ALL_DAYS = 127;

    /** اللي بيرن دلوقتي: لا شيء، منبّه عادي، المرة التانية بعد «صحيت؟»، تجربة. */
    static final int NONE = 0, NORMAL = 1, LAST = 2, TRIAL = 3;

    private WakeAlarm() {
    }

    // ---------- الإعدادات ----------

    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE);
    }

    static boolean on(Context c) {
        return sp(c).getBoolean("wake_on", false);
    }

    static int minutes(Context c) {
        return sp(c).getInt("wake_minutes", 20);
    }

    /** بت لكل يوم: الحد ١، الاتنين ٢، التلات ٤... (Calendar.DAY_OF_WEEK ناقص واحد). */
    static int days(Context c) {
        return sp(c).getInt("wake_days", ALL_DAYS);
    }

    static boolean asks(Context c) {
        return sp(c).getBoolean("wake_check", true);
    }

    static boolean vibrates(Context c) {
        return sp(c).getBoolean("wake_vibrate", true);
    }

    static boolean ramps(Context c) {
        return sp(c).getBoolean("wake_ramp", true);
    }

    /** NONE أو NORMAL أو LAST أو TRIAL. محفوظة لأن العملية ممكن تتقفل والإشعار لسه بيرن. */
    static int ringing(Context c) {
        return sp(c).getInt("wake_now", NONE);
    }

    // commit مش apply: العملية ممكن تتقفل بعد المنبّه على طول
    static void setRinging(Context c, int kind) {
        sp(c).edit().putInt("wake_now", kind).commit();
    }

    // ---------- الحساب ----------

    /**
     * أول منبّه جاي بعد now، أو 0 لو مفيش أيام متختارة.
     *
     * @param fajr    وقت الفجر بالمللي للنهارده والأيام اللي بعده (٨ أيام: نفس اليوم الأسبوع الجاي)
     * @param minutes قبل الفجر بكام دقيقة، و0 = مع الأذان
     * @param days    الأيام المتختارة؛ اليوم هو يوم الفجر حتى لو المنبّه قبل نص الليل
     */
    static long next(long now, long[] fajr, int minutes, int days) {
        Calendar cal = Calendar.getInstance();
        for (long f : fajr) {
            cal.setTimeInMillis(f);
            if ((days & 1 << cal.get(Calendar.DAY_OF_WEEK) - 1) == 0) continue;
            long at = minutes > 0 ? f - minutes * MINUTE : f + AFTER_ADHAN;
            if (at > now) return at;
        }
        return 0;
    }

    /**
     * التنبيه وصل، يرن؟ مش لو متأخر أكتر من نص ساعة، ولا لو الشروق عدّى (ساعتها fajr بيبقى فجر بكرة).
     */
    static boolean shouldRing(long now, long due, long fajr) {
        return now - due <= TOO_LATE && fajr - now <= 65 * MINUTE;
    }

    /** {الفجر، الشروق} بتوع الليلة دي، أو بتوع بكرة لو الشروق عدّى. */
    static long[] window(Context c) {
        long now = System.currentTimeMillis();
        for (int day = 0; ; day++) {
            double[] t = Scheduler.timesFor(c, day);
            long sunrise = Scheduler.toMillis(day, t[PrayerTimes.SUNRISE]);
            if (sunrise > now || day == 1) {
                return new long[]{Scheduler.toMillis(day, t[PrayerTimes.FAJR]), sunrise};
            }
        }
    }

    static long nextAt(Context c) {
        // ثانية زيادة زي Scheduler.nextPrayer: التنبيه ممكن يوصل بدري بأجزاء من الثانية
        long now = System.currentTimeMillis() + 1000L;
        long[] fajr = new long[8];
        for (int i = 0; i < fajr.length; i++) {
            fajr[i] = Scheduler.toMillis(i, Scheduler.timesFor(c, i)[PrayerTimes.FAJR]);
        }
        long at = next(now, fajr, minutes(c), days(c));
        long snooze = sp(c).getLong("wake_snooze", 0);
        return snooze > now && (at == 0 || snooze < at) ? snooze : at;
    }

    // ---------- الكلام ----------

    /** «دقيقة»، «دقيقتين»، «٥ دقايق»، «٢٠ دقيقة»، «ساعة و٥ دقايق». */
    static String span(long minutes) {
        long h = minutes / 60, m = minutes % 60;
        String mm = m == 1 ? "دقيقة" : m == 2 ? "دقيقتين"
                : Ui.arabicDigits(m) + (m >= 3 && m <= 10 ? " دقايق" : " دقيقة");
        if (h == 0) return mm;
        String hh = h == 1 ? "ساعة" : h == 2 ? "ساعتين"
                : Ui.arabicDigits(h) + (h <= 10 ? " ساعات" : " ساعة");
        return m == 0 ? hh : hh + " و" + mm;
    }

    /** الدقايق الباقية، والدقيقة اللي احنا فيها محسوبة. */
    static long left(long now, long at) {
        return (at - now + MINUTE - 1) / MINUTE;
    }

    /** سطر شاشة المنبّه، من الساعة الحقيقية. فاضي لو الفجر لسه بعيد (تجربة بالنهار). */
    static String fajrLine(long now, long fajr) {
        if (now >= fajr) return "دخل وقت الفجر";
        long left = left(now, fajr);
        return left > 120 ? "" : "لسه الفجر ماأذّنش، فاضل " + span(left);
    }

    static String suhoorLine(long now, long imsak, long fajr) {
        if (now >= fajr) return "دخل وقت الفجر";
        return now < imsak ? "فاضل " + span(left(now, imsak)) + " على الإمساك"
                : "دخل وقت الإمساك، والفجر بعد " + span(left(now, fajr));
    }

    static String offsetText(int minutes) {
        if (minutes <= 0) return "مع الأذان";
        return "قبل الفجر " + (minutes == 30 ? "بنص ساعة" : minutes == 60 ? "بساعة"
                : "بـ" + span(minutes));
    }

    /** «بكرة ٤:٣٥ ص». */
    static String when(long at) {
        Calendar tomorrow = Calendar.getInstance(), cal = Calendar.getInstance();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        cal.setTimeInMillis(at);
        String day = PrayerLog.isToday(at) ? "النهارده"
                : tomorrow.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR) ? "بكرة"
                : DAY_NAMES[cal.get(Calendar.DAY_OF_WEEK) - 1];
        return day + " " + AdhanGuard.clock(at);
    }

    static final String[] DAY_NAMES = {"الحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة",
            "السبت"};

    /** سطر الإعدادات: «قبل الفجر بـ٢٠ دقيقة · بكرة ٤:٣٥ ص» أو «متوقف». */
    static String label(Context c) {
        if (!on(c)) return "متوقف";
        long at = nextAt(c);
        return offsetText(minutes(c)) + " · " + (at > 0 ? when(at) : "مفيش أيام متختارة");
    }

    // ---------- الجدولة ----------

    /** بيتنادى بعد كل أذان وإقلاع وتغيير ساعة أو إعداد، وينفع يتكرر براحته. */
    static void schedule(Context c) {
        try {
            AlarmManager am = c.getSystemService(AlarmManager.class);
            if (am == null) return;
            PendingIntent pi = broadcast(c, REQ_ALARM, WakeReceiver.RING, new Intent());
            am.cancel(pi);
            if (!on(c)) {
                awake(c);
                sp(c).edit().remove("wake_snooze").apply();
                return;
            }
            long at = nextAt(c);
            if (at <= 0) return;
            wake(c, am, at, broadcast(c, REQ_ALARM, WakeReceiver.RING,
                    new Intent().putExtra(WakeReceiver.EXTRA_DUE, at)));
        } catch (Exception e) {
            // المنبّه مايوقفش باقي الجدولة (الأذان أهم)
            AdhanCheck.record(c, "منبّه الفجر ماتجدولش (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** بأيقونة المنبّه وفي وقته بالظبط لو مسموح، وإلا أقرب وقت النظام يسمح بيه. */
    private static void wake(Context c, AlarmManager am, long at, PendingIntent pi) {
        if (Scheduler.canExact(c)) {
            PendingIntent show = PendingIntent.getActivity(c, REQ_SETTINGS,
                    new Intent(c, WakeSettingsActivity.class), flags());
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    /** «جرّب دلوقتي»: نفس الطريق الحقيقي بعد ٥ ثواني. */
    static void trial(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        wake(c, am, System.currentTimeMillis() + 5000L, broadcast(c, REQ_TRIAL, WakeReceiver.RING,
                new Intent().putExtra(WakeReceiver.EXTRA_KIND, TRIAL)));
    }

    /** «صحيت؟» (بعد ٥ دقايق من الإيقاف) أو الرنة التانية (بعد السؤال بـ٣). */
    private static void check(Context c, boolean again, long after) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        sp(c).edit().putBoolean("wake_asked", again).commit();
        PendingIntent pi = broadcast(c, REQ_CHECK, WakeReceiver.CHECK,
                new Intent().putExtra(WakeReceiver.EXTRA_KIND, again ? LAST : NONE));
        long at = System.currentTimeMillis() + after;
        if (again) {
            wake(c, am, at, pi);
        } else if (Scheduler.canExact(c)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    // ---------- الأحداث ----------

    /** صلاة الفجر اتسجّلت خلاص؟ يبقى صاحي. */
    static boolean prayed(Context c, long fajr) {
        return System.currentTimeMillis() >= fajr && PrayerLog.stateOn(c, Progress.dayKey(0),
                PrayerTimes.FAJR) != PrayerLog.NOT_PRAYED;
    }

    static boolean canSnooze(Context c) {
        return ringing(c) != TRIAL && System.currentTimeMillis() + SNOOZE < window(c)[1];
    }

    /** يوقف المنبّه من أي مكان. بيرجّع true لو هنسأل «صحيت؟». */
    static boolean stop(Context c) {
        int kind = ringing(c);
        silence(c);
        if (kind != NORMAL) return false;
        return askLater(c);
    }

    private static void silence(Context c) {
        setRinging(c, NONE);
        WakeService.end();
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(ID);
    }

    static boolean askLater(Context c) {
        long[] w = window(c);
        // من غير إشعارات مفيش مكان يرد منه، فالرنة التانية هتبقى إزعاج
        if (!asks(c) || !on(c) || !AdhanGuard.notificationsOn(c) || prayed(c, w[0])
                || System.currentTimeMillis() + ASK_AFTER >= w[1]) {
            return false;
        }
        check(c, false, ASK_AFTER);
        return true;
    }

    /** بيرجّع وقت الرنة الجاية، أو 0 لو الشروق قرّب والمنبّه وقف بس. */
    static long snooze(Context c) {
        if (!canSnooze(c)) {
            stop(c);
            return 0;
        }
        long at = System.currentTimeMillis() + SNOOZE;
        silence(c);
        sp(c).edit().putLong("wake_snooze", at).commit();
        schedule(c);
        return at;
    }

    /** رد على «صحيت؟» (أو المنبّه اتقفل): مفيش رنة تانية. */
    static void awake(Context c) {
        sp(c).edit().remove("wake_asked").apply();
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(broadcast(c, REQ_CHECK, WakeReceiver.CHECK, new Intent()));
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(ID_ASK);
    }

    /** السؤال لسه مستني رد؟ */
    static boolean unanswered(Context c) {
        return sp(c).getBoolean("wake_asked", false);
    }

    static void ask(Context c) {
        NotificationManager nm = manager(c);
        if (nm == null) return;
        nm.cancel(TAG_ENDED, ID);
        PendingIntent awake = broadcast(c, REQ_BUTTON, WakeReceiver.AWAKE, new Intent());
        // أي لمسة للإشعار (ضغط أو سحب) معناها إنه صاحي
        nm.notify(ID_ASK, builder(c, CHANNEL)
                .setContentTitle("صحيت؟")
                .setContentText("لو مارديتش هيرن مرة كمان بعد " + span(AGAIN_AFTER / MINUTE))
                .setContentIntent(awake)
                .setDeleteIntent(awake)
                .setAutoCancel(true)
                .addAction(new Notification.Action.Builder(null, "صحيت", awake).build())
                .build());
        check(c, true, AGAIN_AFTER);
    }

    // ---------- الإشعارات ----------

    private static int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    }

    private static PendingIntent broadcast(Context c, int req, String action, Intent extras) {
        return PendingIntent.getBroadcast(c, req,
                extras.setClass(c, WakeReceiver.class).setAction(action), flags());
    }

    private static PendingIntent screen(Context c, int req, String action) {
        return PendingIntent.getActivity(c, req, new Intent(c, WakeActivity.class)
                .setAction(action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_NO_USER_ACTION), flags());
    }

    /** شاشة السحور لإشعار السحور (رقم 90): بتبان فوق القفل، وإيقافها بيشيل الإشعار. */
    static PendingIntent suhoorScreen(Context c) {
        return screen(c, REQ_SUHOOR, WakeActivity.SUHOOR);
    }

    /** اللي فتح التطبيق والمنبّه بيرن يلاقي شاشة الإيقاف قدامه، حتى لو الإشعارات مقفولة. */
    static void openIfRinging(Context c) {
        if (WakeService.isOn()) {
            c.startActivity(new Intent(c, WakeActivity.class).setAction(WakeActivity.ALARM));
        }
    }

    private static NotificationManager manager(Context c) {
        Notifications.ensureChannels(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return null;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "منبّه الفجر",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null); // الصوت والاهتزاز من WakeService
        ch.enableVibration(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
        return nm;
    }

    private static Notification.Builder builder(Context c, String channel) {
        return new Notification.Builder(c, channel)
                .setSmallIcon(Notifications.smallIcon(c))
                .setColor(Notifications.accent(c))
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShowWhen(false);
    }

    /** إشعار المنبّه وهو بيرن؛ «إيقاف» فيه شغّال حتى لو الشاشة مافتحتش. */
    private static Notification.Builder ring(Context c, String channel) {
        manager(c);
        long[] w = window(c);
        boolean trial = ringing(c) == TRIAL;
        PendingIntent open = screen(c, REQ_SCREEN, WakeActivity.ALARM);
        Notification.Builder b = builder(c, channel)
                .setContentTitle(trial ? "تجربة منبّه الفجر" : "منبّه الفجر")
                .setContentText("الفجر " + AdhanGuard.clock(w[0]))
                .setContentIntent(open)
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "إيقاف",
                        broadcast(c, REQ_BUTTON, WakeReceiver.STOP, new Intent())).build());
        if (canSnooze(c)) {
            b.addAction(new Notification.Action.Builder(null, "خمس دقايق كمان",
                    broadcast(c, REQ_BUTTON, WakeReceiver.SNOOZE, new Intent())).build());
        }
        if (AdhanGuard.fullScreenAllowed(c)) b.setFullScreenIntent(open, true);
        return b;
    }

    static Notification notification(Context c) {
        Notification.Builder b = ring(c, CHANNEL)
                .setColor(androidx.core.content.ContextCompat.getColor(c, R.color.notif_adhan_bg))
                .setColorized(true);
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.build();
    }

    /** النظام منع الخدمة: إشعار بيرن لوحده بصوت المنبّه لحد «إيقاف»، عشان يصحى برضه. */
    static void fallback(Context c, RuntimeException why) {
        AdhanCheck.record(c, "النظام منع خدمة منبّه الفجر (" + why.getClass().getSimpleName()
                + ")، رن من الإشعار");
        try {
            Notification n = ring(c, Notifications.CH_SUHOOR)
                    .setTimeoutAfter(WakeService.MAX_MS).build();
            n.flags |= Notification.FLAG_INSISTENT;
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm != null) nm.notify(ID, n);
        } catch (RuntimeException ignored) {
        }
    }

    /** رن ١٠ دقايق ومحدش وقفه: إشعار ساكت مكانه، والسؤال لسه جاي. */
    static void timedOut(Context c) {
        boolean trial = ringing(c) == TRIAL;
        stop(c);
        NotificationManager nm = manager(c);
        if (nm == null || trial) return;
        nm.notify(TAG_ENDED, ID, builder(c, CHANNEL)
                .setContentTitle("منبّه الفجر رن " + span(WakeService.MAX_MS / MINUTE) + " ووقف")
                .setContentText("الفجر " + AdhanGuard.clock(window(c)[0]))
                .setContentIntent(Notifications.openApp(c))
                .setAutoCancel(true)
                .build());
    }

    /** الإشعار ده لسه موجود؟ (المنبّه اللي بيرن من الإشعار نفسه مالوش خدمة نسألها). */
    static boolean showing(Context c, int id) {
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm == null) return false;
            for (StatusBarNotification s : nm.getActiveNotifications()) {
                if (s.getId() == id && s.getTag() == null) return true;
            }
        } catch (RuntimeException ignored) {
        }
        return false;
    }
}
