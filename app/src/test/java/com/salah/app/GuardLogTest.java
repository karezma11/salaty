package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** حارس الأذان: إمتى نقول إن الأذان ضاع، وإمتى لأ. */
public class GuardLogTest {

    private static final long H = 3600000L, NOW = 1000 * H;

    private static GuardLog.Entry e(long due, long fired, int result) {
        return new GuardLog.Entry(due, PrayerTimes.ASR, Prefs.MODE_ADHAN, fired, result);
    }

    @Test
    public void statuses() {
        long boot = NOW - 100 * H;
        assertEquals(GuardLog.ON_TIME, GuardLog.status(e(NOW - H, NOW - H + 900, GuardLog.PLAYED), NOW, boot));
        assertEquals(GuardLog.LATE, GuardLog.status(e(NOW - H, NOW - H + 5 * 60000, 0), NOW, boot));
        assertEquals(GuardLog.MISSED, GuardLog.status(e(NOW - H, 0, 0), NOW, boot));
        assertEquals(GuardLog.BROKEN, GuardLog.status(e(NOW - H, NOW - H, GuardLog.BLOCKED), NOW, boot));
        assertEquals(GuardLog.PENDING, GuardLog.status(e(NOW + H, 0, 0), NOW, boot));
        assertEquals("دقيقتين سماح", GuardLog.PENDING, GuardLog.status(e(NOW - 60000, 0, 0), NOW, boot));
        assertEquals("الموبايل كان مقفول", GuardLog.UNKNOWN,
                GuardLog.status(e(NOW - 3 * H, 0, 0), NOW, NOW - H));
        assertEquals(GuardLog.UNKNOWN, GuardLog.status(e(NOW - H, 0, GuardLog.OFF), NOW, boot));
    }

    @Test
    public void reschedulingReplacesOnlyTheFuture() {
        List<GuardLog.Entry> old = new ArrayList<>(Arrays.asList(
                e(NOW - H, 0, 0), e(NOW - 2 * H, NOW - 2 * H, GuardLog.PLAYED), e(NOW + H, 0, 0)));
        List<GuardLog.Entry> out = GuardLog.expect(old, Arrays.asList(e(NOW + 2 * H, 0, 0)), NOW);
        assertEquals(3, out.size());
        assertEquals(NOW - 2 * H, out.get(0).due);
        assertEquals(NOW + 2 * H, out.get(2).due);
        for (int i = 0; i < 80; i++) out.add(0, e(NOW - 5 * H - i, 1, 1));
        assertEquals(31, GuardLog.expect(out, Arrays.asList(e(NOW + 2 * H, 0, 0)), NOW).size());
    }

    @Test
    public void lastProblemAndHistory() {
        List<GuardLog.Entry> all = Arrays.asList(e(NOW - 9 * H, 0, 0), e(NOW - 5 * H, 0, 0),
                e(NOW - H, NOW - H, GuardLog.PLAYED), e(NOW + H, 0, 0));
        assertEquals(NOW - 5 * H, GuardLog.lastProblem(all, NOW, 0, 0).due);
        assertNull(GuardLog.lastProblem(all, NOW, 0, NOW - 5 * H));
        List<GuardLog.Entry> h = GuardLog.history(all, NOW, 2);
        assertEquals(2, h.size());
        assertEquals(NOW - H, h.get(0).due);
    }

    @Test
    public void textSurvivesAnArabicPhone() {
        Locale old = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("ar", "EG"));
            String s = GuardLog.join(Arrays.asList(e(NOW, 5, 1)));
            assertEquals("3600000000:3:0:5:1", s);
            assertEquals(s, GuardLog.join(GuardLog.parse(s + ";غلط;1:2")));
        } finally {
            Locale.setDefault(old);
        }
    }

    /** الساعة كانت مقدّمة والأذان اتسجّل «طلع»، وبعدين رجعت: لازم يطلع في وقته الحقيقي. */
    @Test
    public void clockMovedBackRingsAgain() {
        long now = 1_800_000_000_000L, due = now + 17 * 60000L;
        java.util.List<GuardLog.Entry> old = new java.util.ArrayList<>();
        old.add(new GuardLog.Entry(due, PrayerTimes.DHUHR, Prefs.MODE_ADHAN, due, GuardLog.PLAYED));
        java.util.List<GuardLog.Entry> next = new java.util.ArrayList<>();
        next.add(new GuardLog.Entry(due, PrayerTimes.DHUHR, Prefs.MODE_ADHAN, 0, GuardLog.WAITING));
        java.util.List<GuardLog.Entry> out = GuardLog.expect(old, next, now);
        org.junit.Assert.assertEquals(1, out.size());
        org.junit.Assert.assertEquals(0, out.get(0).fired);
    }
}
