package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;

/** وقت الإقامة: لكل صلاة دقايقها، وظهر الجمعة من غير عدّ. */
public class IqamaTest {

    private static long at(int y, int m, int d, int h, int min) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, d, h, min);
        return c.getTimeInMillis();
    }

    @Test
    public void afterTheAdhanByItsMinutes() {
        long adhan = at(2026, 12, 24, 17, 1);
        assertEquals(adhan + 7 * 60000L, Iqama.at(PrayerTimes.MAGHRIB, adhan, 7));
        assertEquals("مقفولة", 0, Iqama.at(PrayerTimes.MAGHRIB, adhan, 0));
        assertEquals(0, Iqama.at(PrayerTimes.SUNRISE, adhan, 15));
    }

    @Test
    public void noIqamaForFridayDhuhr() {
        long friday = at(2026, 12, 25, 11, 55), thursday = at(2026, 12, 24, 11, 55);
        assertTrue(Iqama.friday(friday));
        assertFalse(Iqama.friday(thursday));
        assertEquals(0, Iqama.at(PrayerTimes.DHUHR, friday, 15));
        assertEquals(thursday + 15 * 60000L, Iqama.at(PrayerTimes.DHUHR, thursday, 15));
        long asr = at(2026, 12, 25, 14, 43);
        assertEquals("عصر الجمعة عادي", asr + 15 * 60000L, Iqama.at(PrayerTimes.ASR, asr, 15));
    }
}
