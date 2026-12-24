package com.salah.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;
import java.util.TimeZone;

/** حساب مواقيت اليوم وجدولة تنبيه الأذان وتذكير الصلاة على النبي. */
public final class Scheduler {

    /** قبل 3.25: منبّه واحد للصلاة الجاية بس. بنلغيه بعد التحديث. */
    private static final int REQ_ADHAN_OLD = 1;
    /**
     * منبّه لكل صلاة لوحدها: ١٠٠ + (رقم اليوم ٪ ٣) × ١٠ + رقم الصلاة. رقم اليوم ثابت، فمنبّه
     * الصلاة بيفضل في مكانه مع كل جدولة ومابيتشالش بالغلط وهو في السكة.
     */
    private static final int REQ_ADHAN = 100;
    private static final int REQ_SALAWAT = 2;
    private static final int REQ_SHOW = 3;
    private static final int REQ_IQAMA = 4;
    private static final int REQ_FASTING = 5;
    private static final int REQ_ADHKAR_AM = 6;
    private static final int REQ_ADHKAR_PM = 7;
    private static final int REQ_SILENCE = 8;
    private static final int REQ_PRE = 9;
    private static final int REQ_SUHOOR = 11;
    private static final int REQ_IFTAR = 12;
    private static final int REQ_KAHF = 13;
    private static final int REQ_QIYAM = 14;
    private static final int REQ_RUYA = 15;
    private static final int REQ_IQAMA_SOON = 16;

    private Scheduler() {
    }

    /** مواقيت يوم معين (dayOffset: 0 اليوم، 1 بكرة) بالساعات المحلية. */
    public static double[] timesFor(Context c, int dayOffset) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, dayOffset);
        cal.set(Calendar.HOUR_OF_DAY, 12);
        cal.set(Calendar.MINUTE, 0);
        double tz = TimeZone.getDefault().getOffset(cal.getTimeInMillis()) / 3600000.0;
        double[] t = PrayerTimes.compute(
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH),
                Prefs.lat(c), Prefs.lng(c), tz, Prefs.method(c), Prefs.asrFactor(c));
        // التعديل اليدوي لكل صلاة
        for (int i = 0; i < t.length; i++) {
            t[i] = (t[i] + Prefs.offset(c, i) / 60.0 + 24.0) % 24.0;
        }
        return t;
    }

    static long toMillis(int dayOffset, double hours) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, dayOffset);
        int minutes = (int) Math.round(hours * 60.0);
        cal.set(Calendar.HOUR_OF_DAY, minutes / 60);
        cal.set(Calendar.MINUTE, minutes % 60);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /** الصلاة الجاية: {رقم الصلاة، وقتها بالمللي ثانية}. الشروق مش محسوب. */
    public static long[] nextPrayer(Context c) {
        // ثانية زيادة عشان لو تنبيه الأذان وصل بدري بأجزاء من الثانية مانعدّش لنفس الصلاة
        long now = System.currentTimeMillis() + 1000L;
        for (int day = 0; day <= 1; day++) {
            double[] t = timesFor(c, day);
            for (int i = 0; i < 6; i++) {
                if (i == PrayerTimes.SUNRISE) continue;
                long at = toMillis(day, t[i]);
                if (at > now) return new long[]{i, at};
            }
        }
        double[] t = timesFor(c, 1);
        return new long[]{PrayerTimes.FAJR, toMillis(1, t[PrayerTimes.FAJR])};
    }

    private static int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    }

    public static boolean canExact(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
    }

    /**
     * يجدول تنبيه كل صلاة جاية في يومين، كل واحدة بمنبّه لوحدها. قبل 3.25 كان بيجدول الجاية بس،
     * فلو أذان واحد ماوصلش كل اللي بعده كان بيضيع لحد ما التطبيق يتفتح.
     * بيتجدول حتى لو أذانها مقفول، عشان الإشعار الدائم والويدجت يتحدّثوا وقتها؛ «منبّه» النظام
     * (بأيقونته) للصلاة اللي ليها أذان بس.
     */
    public static void scheduleAdhan(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        am.cancel(PendingIntent.getBroadcast(c, REQ_ADHAN_OLD,
                new Intent(c, AdhanReceiver.class), flags()));
        boolean exact = canExact(c);
        PendingIntent show = PendingIntent.getActivity(c, REQ_SHOW,
                new Intent(c, MainActivity.class), flags());
        long now = System.currentTimeMillis();
        java.util.List<GuardLog.Entry> expected = new java.util.ArrayList<>();
        long today = Hijri.jd(Calendar.getInstance());
        for (int day = -1; day <= 1; day++) {
            double[] t = timesFor(c, day);
            int slot = REQ_ADHAN + (int) ((today + day) % 3) * 10;
            for (int prayer : PrayerLog.FARD) {
                // عشاء بعد نص الليل (صيف أوروبا) بتاعة اليوم اللي قبله
                boolean after = prayer == PrayerTimes.ISHA && t[prayer] < t[PrayerTimes.MAGHRIB];
                long at = toMillis(after ? day + 1 : day, t[prayer]);
                // وقته جه ولسه في الطريق (التطبيق اتفتح في نفس اللحظة أو النظام أخّره): سيبه يوصل
                if (at <= now && now - at < AdhanReceiver.TOO_LATE
                        && AdhanGuard.waiting(c, prayer, at)) continue;
                PendingIntent pi = PendingIntent.getBroadcast(c, slot + prayer,
                        new Intent(c, AdhanReceiver.class).putExtra("prayer", prayer)
                                .putExtra(AdhanReceiver.EXTRA_DUE, at), flags());
                am.cancel(pi);
                if (at <= now) continue;
                int mode = Prefs.adhanMode(c, prayer);
                if (mode != Prefs.MODE_OFF) {
                    expected.add(new GuardLog.Entry(at, prayer, mode, 0, GuardLog.WAITING));
                }
                if (!exact) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                } else if (mode == Prefs.MODE_ADHAN) {
                    am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                }
            }
        }
        AdhanGuard.expect(c, expected);
    }

    /** يجدول التذكير الجاي بالصلاة على النبي، أو يلغيه لو مقفول. */
    public static void scheduleSalawat(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, REQ_SALAWAT,
                new Intent(c, SalawatReceiver.class), flags());
        am.cancel(pi);
        int minutes = Prefs.salawatMinutes(c);
        if (minutes <= 0) return;
        long at = System.currentTimeMillis() + minutes * 60000L;
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    /** أقرب إقامة: «قربت الإقامة» (لو مفعّل)، وتحديث الإشعار والويدجت لما العدّ يخلص. */
    public static void scheduleIqama(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        Iqama q = Iqama.upcoming(c);
        int prayer = q == null ? PrayerTimes.FAJR : q.prayer;
        PendingIntent end = PendingIntent.getBroadcast(c, REQ_IQAMA,
                new Intent(c, IqamaReceiver.class).putExtra("prayer", prayer), flags());
        PendingIntent soon = PendingIntent.getBroadcast(c, REQ_IQAMA_SOON,
                new Intent(c, IqamaReceiver.class).putExtra("prayer", prayer)
                        .putExtra(IqamaReceiver.EXTRA_SOON, true), flags());
        am.cancel(end);
        am.cancel(soon);
        if (q == null) return;
        if (Prefs.iqamaCount(c) || Prefs.iqamaNotify(c)) wake(c, am, q.iqamaAt, end);
        if (Prefs.iqamaNotify(c) && q.soonAt() > System.currentTimeMillis()) {
            wake(c, am, q.soonAt(), soon);
        }
    }

    /** تنبيه في وقته بالظبط لو مسموح، وإلا أقرب وقت يسمح بيه النظام. */
    private static void wake(Context c, AlarmManager am, long at, PendingIntent pi) {
        if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    /** سؤال «ليلة الرؤية»: بعد المغرب بتلت ساعة، ولو لسه ماجاوبش بعد العشا بنص ساعة. */
    static void scheduleRuya(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        long now = System.currentTimeMillis(), at = 0;
        if (Prefs.ruyaAsk(c)) {
            Hijri.Cal cal = Hijri.cal(c);
            long today = Hijri.jd(Calendar.getInstance());
            // يومين كفاية: بيتعاد مع كل أذان
            for (int day = 0; day <= 2 && at == 0; day++) {
                Ruya.State s = Ruya.state(cal, today + day, true);
                if (s.kind == Ruya.NONE || s.answer != 0) continue;
                double[] t = timesFor(c, day);
                long first = toMillis(day, t[PrayerTimes.MAGHRIB]) + 20 * 60000L;
                long second = toMillis(day, t[PrayerTimes.ISHA]) + 30 * 60000L;
                at = first > now ? first : second > now ? second : 0;
            }
        }
        extra(c, am, REQ_RUYA, ExtraReceiver.RUYA, at, false);
    }

    /** تذكير الصيام المستحب، الساعة ٨ مساءً كل يوم. */
    public static void scheduleFasting(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        Intent i = new Intent(c, FastingReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, REQ_FASTING, i, flags());
        am.cancel(pi);
        if (!Prefs.fastingReminder(c)) return;
        Calendar at = Calendar.getInstance();
        at.set(Calendar.HOUR_OF_DAY, 20);
        at.set(Calendar.MINUTE, 0);
        at.set(Calendar.SECOND, 0);
        at.set(Calendar.MILLISECOND, 0);
        if (at.getTimeInMillis() <= System.currentTimeMillis()) {
            at.add(Calendar.DAY_OF_MONTH, 1);
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.getTimeInMillis(), pi);
    }

    /** أذكار الصباح بعد الشروق بنص ساعة، وأذكار المساء بعد العصر بنص ساعة. */
    public static void scheduleAdhkar(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        scheduleAdhkarOne(c, am, false, REQ_ADHKAR_AM, PrayerTimes.SUNRISE);
        scheduleAdhkarOne(c, am, true, REQ_ADHKAR_PM, PrayerTimes.ASR);
    }

    private static void scheduleAdhkarOne(Context c, AlarmManager am, boolean evening,
                                          int req, int prayer) {
        Intent i = new Intent(c, AdhkarReceiver.class)
                .putExtra(AdhkarReceiver.EXTRA_EVENING, evening);
        PendingIntent pi = PendingIntent.getBroadcast(c, req, i, flags());
        am.cancel(pi);
        if (!Prefs.adhkarReminder(c)) return;
        try {
            long at = 0;
            for (int day = 0; day <= 1; day++) {
                double[] t = timesFor(c, day);
                Calendar cal = Calendar.getInstance();
                cal.add(Calendar.DAY_OF_MONTH, day);
                long when = atHour(cal, t[prayer] + 0.5);
                if (when > System.currentTimeMillis()) {
                    at = when;
                    break;
                }
            }
            if (at > 0) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } catch (Exception ignored) {
            // مفيش موقع محفوظ لسه
        }
    }

    /** يحوّل ساعة عشرية ليوم معيّن إلى توقيت فعلي. */
    private static long atHour(Calendar day, double hours) {
        int total = (int) Math.round(((hours % 24.0) + 24.0) % 24.0 * 60.0);
        Calendar cal = (Calendar) day.clone();
        cal.set(Calendar.HOUR_OF_DAY, total / 60);
        cal.set(Calendar.MINUTE, total % 60);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /** يجدول إرجاع الصوت بعد انتهاء مدة الصلاة. */
    public static void scheduleSilenceEnd(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        Intent i = new Intent(c, SilenceEndReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, REQ_SILENCE, i, flags());
        am.cancel(pi);
        int minutes = Math.max(1, Prefs.silenceMinutes(c));
        long at = System.currentTimeMillis() + minutes * 60000L;
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    /** تنبيه قبل الصلاة القادمة. */
    public static void schedulePreAdhan(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        Intent i = new Intent(c, PreAdhanReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, REQ_PRE, i, flags());
        am.cancel(pi);
        int before = Prefs.preAdhanMinutes(c);
        if (before <= 0) return;
        try {
            long[] next = nextPrayer(c);
            if (Prefs.adhanMode(c, (int) next[0]) == Prefs.MODE_OFF) return;
            long at = next[1] - before * 60000L;
            if (at <= System.currentTimeMillis()) return;
            Intent withPrayer = new Intent(c, PreAdhanReceiver.class)
                    .putExtra("prayer", (int) next[0]);
            PendingIntent pi2 = PendingIntent.getBroadcast(c, REQ_PRE, withPrayer, flags());
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi2);
        } catch (Exception ignored) {
        }
    }

    /** يوم بعد كام يوم من النهارده، الساعة ١٢ الضهر (عشان atHour يحط الوقت عليه). */
    private static Calendar dayCal(int dayOffset) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, dayOffset);
        return cal;
    }

    /**
     * بداية الثلث الأخير من الليلة الجاية أو اللي احنا فيها، بالمللي:
     * لو احنا بعد نص الليل وقبل الفجر، الليلة اللي بدأت امبارح.
     */
    public static long qiyamMillis(Context c) {
        long now = System.currentTimeMillis();
        for (int day = -1; day <= 1; day++) {
            double start = Ramadan.qiyamStart(timesFor(c, day)[PrayerTimes.MAGHRIB],
                    timesFor(c, day + 1)[PrayerTimes.FAJR]);
            int date = start < 12 ? day + 1 : day;
            long at = atHour(dayCal(date), start);
            long fajr = atHour(dayCal(day + 1), timesFor(c, day + 1)[PrayerTimes.FAJR]);
            if (fajr > now) return at;
        }
        return 0;
    }

    /** السحور والإفطار (في رمضان بس)، والكهف كل جمعة، وقيام الليل لو مفعّل. */
    public static void scheduleExtras(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        long now = System.currentTimeMillis();
        long suhoor = 0, iftar = 0, kahf = 0, qiyam = 0;
        try {
            int before = Prefs.suhoorMinutes(c);
            for (int day = 0; day <= 1; day++) {
                if (!Ramadan.on(c, day)) continue;
                double[] t = timesFor(c, day);
                if (before > 0 && suhoor == 0) {
                    long at = atHour(dayCal(day),
                            Ramadan.imsak(t[PrayerTimes.FAJR]) - before / 60.0);
                    if (at > now) suhoor = at;
                }
                if (Prefs.iftarNotify(c) && iftar == 0) {
                    long at = atHour(dayCal(day), t[PrayerTimes.MAGHRIB]);
                    if (at > now) iftar = at;
                }
            }
            int hour = Prefs.kahfHour(c);
            for (int d = 0; hour > 0 && d <= 7 && kahf == 0; d++) {
                Calendar cal = dayCal(d);
                if (cal.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) continue;
                long at = atHour(cal, hour);
                if (at > now) kahf = at;
            }
            if (Prefs.qiyamAlarm(c)) {
                long at = qiyamMillis(c);
                if (at <= now) {
                    // الثلث الأخير بتاع الليلة دي بدأ خلاص: الليلة الجاية
                    double start = Ramadan.qiyamStart(timesFor(c, 0)[PrayerTimes.MAGHRIB],
                            timesFor(c, 1)[PrayerTimes.FAJR]);
                    at = atHour(dayCal(start < 12 ? 1 : 0), start);
                    if (at <= now) {
                        start = Ramadan.qiyamStart(timesFor(c, 1)[PrayerTimes.MAGHRIB],
                                timesFor(c, 2)[PrayerTimes.FAJR]);
                        at = atHour(dayCal(start < 12 ? 2 : 1), start);
                    }
                }
                qiyam = at;
            }
        } catch (Exception ignored) {
            // مفيش موقع محفوظ لسه
        }
        extra(c, am, REQ_SUHOOR, ExtraReceiver.SUHOOR, suhoor, true);
        extra(c, am, REQ_IFTAR, ExtraReceiver.IFTAR, iftar, true);
        extra(c, am, REQ_KAHF, ExtraReceiver.KAHF, kahf, false);
        extra(c, am, REQ_QIYAM, ExtraReceiver.QIYAM, qiyam, true);
    }

    private static void extra(Context c, AlarmManager am, int req, int kind, long at,
                              boolean exact) {
        PendingIntent pi = PendingIntent.getBroadcast(c, req,
                new Intent(c, ExtraReceiver.class).putExtra(ExtraReceiver.EXTRA_KIND, kind),
                flags());
        am.cancel(pi);
        if (at <= 0) return;
        if (exact && canExact(c)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    public static void scheduleAll(Context c) {
        scheduleExtras(c);
        scheduleAdhan(c);
        scheduleIqama(c);
        scheduleRuya(c);
        WakeAlarm.schedule(c);
        scheduleSalawat(c);
        scheduleFasting(c);
        scheduleAdhkar(c);
        schedulePreAdhan(c);
        Notifications.updateTimes(c);
        TimesWidget.refresh(c);
    }
}
