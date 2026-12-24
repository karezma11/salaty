package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

/** «منبّه الفجر»: المنبّه الجاي إمتى، ويرن ولا فات وقته، وكلام الشاشة. */
public class WakeAlarmTest {

    private static final long MIN = 60000L, HOUR = 60 * MIN, DAY = 24 * HOUR;
    private static final int ALL = WakeAlarm.ALL_DAYS;

    private TimeZone old;

    @Before
    public void cairo() {
        old = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("GMT+2"));
    }

    @After
    public void back() {
        TimeZone.setDefault(old);
    }

    private static long at(int month, int day, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2027, month - 1, day, hour, minute);
        return c.getTimeInMillis();
    }

    /** الخميس ٧ يناير ٢٠٢٧ واللي بعده؛ الفجر بيتأخر دقيقة كل يوم. */
    private static long[] week() {
        long[] f = new long[8];
        for (int i = 0; i < 8; i++) f[i] = at(1, 7 + i, 5, 20 + i);
        return f;
    }

    private static int bit(int dayOfWeek) {
        return 1 << dayOfWeek - 1;
    }

    @Test
    public void followsEachDaysFajr() {
        long[] f = week();
        assertEquals(at(1, 7, 5, 0), WakeAlarm.next(at(1, 7, 1, 0), f, 20, ALL));
        // بعد ما رن: بكرة، بفجر بكرة مش بفجر النهارده
        assertEquals(at(1, 8, 5, 1), WakeAlarm.next(at(1, 7, 5, 0), f, 20, ALL));
        assertEquals(at(1, 8, 5, 1), WakeAlarm.next(at(1, 7, 22, 0), f, 20, ALL));
    }

    @Test
    public void withTheAdhanRingsJustAfterIt() {
        long[] f = week();
        assertEquals(f[0] + WakeAlarm.AFTER_ADHAN, WakeAlarm.next(f[0], f, 0, ALL));
        assertEquals(f[1] + WakeAlarm.AFTER_ADHAN,
                WakeAlarm.next(f[0] + WakeAlarm.AFTER_ADHAN, f, 0, ALL));
    }

    @Test
    public void onlyChosenDays() {
        long[] f = week();
        long now = at(1, 7, 1, 0);
        assertEquals(at(1, 9, 4, 52), WakeAlarm.next(now, f, 30, bit(Calendar.SATURDAY)));
        assertEquals(at(1, 8, 4, 51), WakeAlarm.next(now, f, 30,
                bit(Calendar.SATURDAY) | bit(Calendar.FRIDAY)));
        assertEquals(0, WakeAlarm.next(now, f, 30, 0));
    }

    @Test
    public void sameDayNextWeek() {
        long[] f = week();
        // الخميس بس، ومنبّه النهارده عدّى: الخميس الجاي
        assertEquals(at(1, 14, 4, 57),
                WakeAlarm.next(at(1, 7, 12, 0), f, 30, bit(Calendar.THURSDAY)));
    }

    @Test
    public void beforeMidnightBelongsToFajrsDay() {
        // فجر بعد نص الليل بتلت ساعة (بلاد شمال): المنبّه الخميس بالليل بس يومه الجمعة
        long[] f = {at(1, 8, 0, 20)};
        long now = at(1, 7, 20, 0);
        assertEquals(at(1, 7, 23, 35), WakeAlarm.next(now, f, 45, bit(Calendar.FRIDAY)));
        assertEquals(0, WakeAlarm.next(now, f, 45, bit(Calendar.THURSDAY)));
    }

    @Test
    public void lateAlarmsStaySilent() {
        long fajr = at(1, 7, 5, 20), due = fajr - 20 * MIN;
        assertTrue(WakeAlarm.shouldRing(due, due, fajr));
        assertTrue(WakeAlarm.shouldRing(due + 30 * MIN, due, fajr));
        assertFalse(WakeAlarm.shouldRing(due + 31 * MIN, due, fajr));
        // الشروق عدّى: الفجر اللي بنقيس عليه بقى فجر بكرة
        assertFalse(WakeAlarm.shouldRing(due + 5 * MIN, due, fajr + DAY));
        // أبعد اختيار (ساعة) لسه بيرن
        assertTrue(WakeAlarm.shouldRing(fajr - HOUR, fajr - HOUR, fajr));
    }

    @Test
    public void spans() {
        assertEquals("دقيقة", WakeAlarm.span(1));
        assertEquals("دقيقتين", WakeAlarm.span(2));
        assertEquals("٥ دقايق", WakeAlarm.span(5));
        assertEquals("١٠ دقايق", WakeAlarm.span(10));
        assertEquals("١٨ دقيقة", WakeAlarm.span(18));
        assertEquals("ساعة", WakeAlarm.span(60));
        assertEquals("ساعة و٣ دقايق", WakeAlarm.span(63));
        assertEquals("ساعتين و١٥ دقيقة", WakeAlarm.span(135));
    }

    @Test
    public void screenLineFollowsTheClock() {
        long fajr = at(1, 7, 5, 20);
        assertEquals("لسه الفجر ماأذّنش، فاضل ٢٠ دقيقة",
                WakeAlarm.fajrLine(fajr - 20 * MIN + 300, fajr));
        assertEquals("لسه الفجر ماأذّنش، فاضل دقيقة", WakeAlarm.fajrLine(fajr - 1, fajr));
        assertEquals("دخل وقت الفجر", WakeAlarm.fajrLine(fajr, fajr));
        // تجربة بالنهار: مفيش «لسه الفجر ماأذّنش»
        assertEquals("", WakeAlarm.fajrLine(fajr - 14 * HOUR, fajr));
    }

    @Test
    public void suhoorLineFollowsTheClock() {
        long fajr = at(1, 7, 5, 20), imsak = fajr - 10 * MIN;
        assertEquals("فاضل ساعة على الإمساك", WakeAlarm.suhoorLine(imsak - HOUR, imsak, fajr));
        assertEquals("دخل وقت الإمساك، والفجر بعد ١٠ دقايق",
                WakeAlarm.suhoorLine(imsak, imsak, fajr));
        assertEquals("دخل وقت الفجر", WakeAlarm.suhoorLine(fajr, imsak, fajr));
    }

    @Test
    public void offsets() {
        assertEquals("مع الأذان", WakeAlarm.offsetText(0));
        assertEquals("قبل الفجر بـ٥ دقايق", WakeAlarm.offsetText(5));
        assertEquals("قبل الفجر بـ٢٠ دقيقة", WakeAlarm.offsetText(20));
        assertEquals("قبل الفجر بنص ساعة", WakeAlarm.offsetText(30));
        assertEquals("قبل الفجر بساعة", WakeAlarm.offsetText(60));
    }
}
