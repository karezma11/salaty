package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.GregorianCalendar;

/** اختبارات الإمساك ونسبة الصيام وبداية الثلث الأخير من الليل. */
public class RamadanTest {

    private static final double MIN = 1 / 60.0;

    @Test
    public void imsakTenMinutesBeforeFajr() {
        assertEquals(4 + 50 * MIN, Ramadan.imsak(5.0), 1e-9);
        // فجر بعد نص الليل بشوية (بلاد في الشمال صيفًا)
        assertEquals(24 - 4 * MIN, Ramadan.imsak(6 * MIN), 1e-9);
    }

    @Test
    public void lastThirdOfTheNight() {
        // ليل ١٢ ساعة: من ٦ المغرب لـ ٦ الفجر، والثلث الأخير من ٢
        assertEquals(2.0, Ramadan.qiyamStart(18.0, 6.0), 1e-9);
        // ليل ٨ ساعات: ٧:٣٠ م لـ ٣:٣٠ ص، الثلث الأخير ١٢:٥٠ ص
        assertEquals(50 * MIN, Ramadan.qiyamStart(19.5, 3.5), 1e-9);
        // ليل شتا طويل: ٤ العصر لـ ٨:٣٠ الصبح، الثلث الأخير من ٣
        assertEquals(3.0, Ramadan.qiyamStart(16.0, 8.5), 1e-9);
        // ليل صيف قصير جدًا: الثلث الأخير بيبدأ قبل نص الليل
        assertEquals(24 - 10 * MIN, Ramadan.qiyamStart(21.5, 1.0), 1e-9);
    }

    @Test
    public void fastProgress() {
        assertEquals(0.0, Ramadan.fastProgress(5, 18, 4), 1e-9);
        assertEquals(0.5, Ramadan.fastProgress(5, 18, 11.5), 1e-9);
        assertEquals(1.0, Ramadan.fastProgress(5, 18, 20), 1e-9);
    }

    private static Hijri.Date hijri(Calendar from, int offset) {
        Calendar c = (Calendar) from.clone();
        c.add(Calendar.DAY_OF_MONTH, offset);
        return Hijri.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH), 0);
    }

    @Test
    public void imsakiyaCoversNextRamadanThenTheCurrentOne() {
        Calendar today = new GregorianCalendar(2026, Calendar.DECEMBER, 21, 23, 30);
        int[] days = Ramadan.monthDays(today, new Hijri.Cal(0, null));
        assertTrue(days.length == 29 || days.length == 30);
        Hijri.Date first = hijri(today, days[0]);
        assertEquals(1448, first.year);
        assertEquals(9, first.month);
        assertEquals(1, first.day);
        assertEquals(10, hijri(today, days[days.length - 1] + 1).month);
        // من جوه رمضان: نفس الشهر من أوله
        Calendar inside = (Calendar) today.clone();
        inside.add(Calendar.DAY_OF_MONTH, days[0] + 10);
        assertEquals(-10, Ramadan.monthStart(inside, new Hijri.Cal(0, null)));
    }

    @Test
    public void seasonBanner() {
        assertNull(Ramadan.banner(5, 10, -1));
        assertNull(Ramadan.banner(7, 1, 58));
        assertTrue(Ramadan.banner(8, 15, 14).contains("١٤"));
        assertTrue(Ramadan.banner(9, 3, -1).startsWith("رمضان"));
        assertTrue(Ramadan.banner(9, 28, -1).startsWith("العيد"));
        assertTrue(Ramadan.isEid(10, 1));
        assertTrue(Ramadan.isEid(12, 10));
        assertFalse(Ramadan.isEid(10, 4));
        assertNotNull(Ramadan.banner(12, 9, -1));
    }

    @Test
    public void songFileNamesAreSafe() {
        assertEquals("a b.mp3", Songs.safeName("a/b.mp3"));
        assertEquals("hidden.mp3", Songs.safeName("..hidden.mp3"));
        assertEquals("أغنية", Songs.safeName(null));
        assertEquals("وحوي يا وحوي", Songs.title("وحوي يا وحوي.mp3"));
        StringBuilder longName = new StringBuilder();
        for (int i = 0; i < 200; i++) longName.append('x');
        String cut = Songs.safeName(longName + ".mp3");
        assertEquals(80, cut.length());
        assertTrue(cut.endsWith(".mp3"));
    }
}
