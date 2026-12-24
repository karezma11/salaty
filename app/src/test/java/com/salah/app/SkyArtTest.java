package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Locale;

/** «السما الحيّة»: مكان الشمس والقمر، وإن الكلام مقري عليها في أي وقت. */
public class SkyArtTest {

    private static final double CAIRO = 30.04;

    private static double[] cairo(int year, int month, int day, double tz) {
        return PrayerTimes.compute(year, month, day, CAIRO, 31.24, tz, 0, 1);
    }

    private static double declination(int year, int month, int day) {
        return PrayerTimes.sunPosition(Hijri.gregorianToJd(year, month, day))[0];
    }

    private static SkyArt.State winter(double now, int hijriDay) {
        return SkyArt.at(now, cairo(2026, 12, 24, 2), CAIRO, declination(2026, 12, 24), hijriDay);
    }

    // ---------- الشمس ----------

    @Test
    public void sunIsWhereItShouldBe() {
        assertEquals(23.4, declination(2026, 6, 21), 0.1);
        assertEquals(-23.4, declination(2026, 12, 21), 0.1);
        // ضهر القاهرة: ٣٦٫٥ درجة في الشتا و٨٣٫٤ في الصيف
        assertEquals(36.5, SkyArt.altitude(CAIRO, -23.44, 0), 0.1);
        assertEquals(83.4, SkyArt.altitude(CAIRO, 23.44, 0), 0.1);
        // الشروق والمغرب اللي التطبيق حاسبهم = الشمس على الأفق
        double[] t = cairo(2026, 12, 24, 2);
        for (int i : new int[]{PrayerTimes.SUNRISE, PrayerTimes.MAGHRIB}) {
            assertEquals(-0.83, SkyArt.altitude(CAIRO, declination(2026, 12, 24),
                    t[i] - t[PrayerTimes.DHUHR]), 0.2);
        }
    }

    @Test
    public void sunCrossesFromLeftToRight() {
        double[] t = cairo(2026, 12, 24, 2);
        assertEquals(0, winter(t[PrayerTimes.SUNRISE], 14).sunAcross, 0.01);
        assertEquals(0.5, winter(t[PrayerTimes.DHUHR], 14).sunAcross, 0.01);
        assertEquals(1, winter(t[PrayerTimes.MAGHRIB], 14).sunAcross, 0.01);
        float before = -1;
        for (double h = t[PrayerTimes.SUNRISE]; h < t[PrayerTimes.MAGHRIB]; h += 0.1) {
            SkyArt.State s = winter(h, 14);
            assertTrue(s.sun);
            assertTrue(s.sunAcross > before);
            before = s.sunAcross;
        }
        assertFalse(winter(22, 14).sun);
        assertFalse(winter(3, 14).sun);
        assertTrue("ضهر الصيف أعلى", SkyArt.at(12, cairo(2026, 6, 21, 2), CAIRO,
                declination(2026, 6, 21), 14).sunUp > winter(12, 14).sunUp + 0.3);
    }

    @Test
    public void starsComeWithIshaAndLeaveWithFajr() {
        double[] t = cairo(2026, 12, 24, 2);
        assertEquals(1, winter(t[PrayerTimes.FAJR] - 0.1, 14).night, 1e-6);
        assertEquals(1, winter(t[PrayerTimes.ISHA] + 0.1, 14).night, 1e-6);
        assertEquals(1, winter(0, 14).night, 1e-6);
        for (double h = t[PrayerTimes.SUNRISE]; h < t[PrayerTimes.MAGHRIB]; h += 0.25) {
            assertEquals(0, winter(h, 14).night, 1e-6);
        }
    }

    // ---------- القمر ----------

    @Test
    public void moonHidesAroundTheNewMonth() {
        for (int day : new int[]{29, 30, 1}) {
            assertFalse(SkyArt.moonShows(day));
            for (double h = 0; h < 24; h += 0.5) assertFalse(winter(h, day).moon);
        }
        assertTrue("يوم ٢ هلال رفيع", SkyArt.moonLit(SkyArt.moonAge(2, 18)) < 0.12);
        assertTrue("ليلة ١٤ بدر", SkyArt.moonLit(SkyArt.moonAge(14, 21)) > 0.98);
        assertTrue("يوم ٢٨ هلال رفيع", SkyArt.moonLit(SkyArt.moonAge(28, 4)) < 0.05);
    }

    @Test
    public void moonIsUpWhenItsAgeSaysSo() {
        // الهلال الصغير: بعد المغرب بس وناحية الغرب
        assertTrue(winter(17.6, 3).moon);
        assertTrue(winter(17.6, 3).moonAcross > 0.6);
        assertFalse(winter(22, 3).moon);
        assertFalse(winter(4, 3).moon);
        // البدر: طول الليل
        for (double h : new double[]{18.5, 21, 23.9, 0, 2, 4.5}) assertTrue(winter(h, 14).moon);
        assertEquals(0.5, winter(23, 14).moonAcross, 0.08);
        // هلال آخر الشهر: قبل الفجر بس وناحية الشرق
        assertFalse(winter(20, 26).moon);
        assertFalse(winter(0, 26).moon);
        assertTrue(winter(4.75, 26).moon);
        assertTrue(winter(4.75, 26).moonAcross < 0.4);
        // ومفيش قمر بالنهار
        assertFalse(winter(12, 26).moon);
    }

    // ---------- الكلام مقري ----------

    /** نسبة التباين زي WCAG. */
    private static double contrast(int a, int b) {
        double x = light(a) + 0.05, y = light(b) + 0.05;
        return Math.max(x, y) / Math.min(x, y);
    }

    private static double light(int c) {
        return 0.2126 * channel(c >> 16) + 0.7152 * channel(c >> 8) + 0.0722 * channel(c);
    }

    private static final double[] CHANNEL = new double[256];

    static {
        for (int i = 0; i < 256; i++) {
            double v = i / 255.0;
            CHANNEL[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
    }

    private static double channel(int c) {
        return CHANNEL[c & 255];
    }

    /** where: {الدقيقة، يوم القمر، x، y}. الرسالة بتتكتب لو وقع بس، عشان النقط بالملايين. */
    private static void readable(String what, int text, int behind, float... where) {
        double c = contrast(text, behind);
        if (c >= 4.5) return;
        throw new AssertionError(String.format(Locale.US, "%s %s: %.2f على %06X", what,
                Arrays.toString(where), c, behind & 0xFFFFFF));
    }

    private static final int WHITE = 0xFFFFFFFF, DATE = 0xFFCFEBDD, LABEL = 0xFFBFE3D2,
            TIME = 0xFFF3E8C8;

    /** كل ٥ دقايق من اليوم، على كل مكان ممكن يبقى فيه كلام. */
    private static void wholeDay(String name, double[] t, double lat, double declination,
                                 float w, float h, float header, float left) {
        SkyArt.Place g = new SkyArt.Place(w, h, header, left);
        float label = header + 45 * h / 250, pill = h - 62 * h / 250;
        for (int day : new int[]{2, 14, 27}) {
            for (int m = 0; m < 1440; m += 5) {
                SkyArt.State s = SkyArt.at(m / 60.0, t, lat, declination, day);
                for (float y = 20; y <= h - 26; y += 6) {
                    for (float x = y <= header ? 20 : left; x <= w - 20; x += 10) {
                        int c = SkyArt.colorAt(s, g, x, y);
                        if (y <= header) {
                            readable(name + " التاريخ", DATE, c, m, day, x, y);
                        } else if (y < pill) {
                            readable(name + " وقت الصلاة", TIME, c, m, day, x, y);
                            // «الصلاة القادمة» قصيرة وعلى اليمين
                            if (y < label && x > w * 0.6f) {
                                readable(name + " العنوان", LABEL, c, m, day, x, y);
                            }
                        } else {
                            // العدّاد على مستطيل أبيض خفيف (pill_next)
                            readable(name + " العدّاد", WHITE,
                                    SkyArt.mix(c, WHITE, 0x1F / 255f), m, day, x, y);
                        }
                    }
                }
            }
        }
    }

    @Test
    public void whiteTextIsReadableAllDay() {
        double[] winter = cairo(2026, 12, 24, 2), summer = cairo(2026, 6, 21, 3);
        double low = declination(2026, 12, 24), high = declination(2026, 6, 21);
        wholeDay("القاهرة شتا", winter, CAIRO, low, 360, 250, 75, 162);
        wholeDay("القاهرة صيف", summer, CAIRO, high, 360, 250, 75, 162);
        // وقت الإقامة الكلام أعرض، والخط الكبير على شاشة صغيرة
        wholeDay("الإقامة", winter, CAIRO, low, 360, 250, 75, 98);
        wholeDay("خط كبير", winter, CAIRO, low, 320, 330, 99, 44);
        wholeDay("تابلت", summer, CAIRO, high, 800, 250, 75, 560);
        wholeDay("أوسلو صيف", PrayerTimes.compute(2026, 6, 21, 59.9, 10.75, 2, 1, 1), 59.9, high,
                360, 250, 75, 162);
        // توقيت الموبايل غير توقيت المدينة المختارة
        wholeDay("نيويورك", PrayerTimes.compute(2026, 12, 24, 40.7, -74, 2, 3, 1), 40.7, low,
                360, 250, 75, 162);
    }

    @Test
    public void sunAndMoonNeverGoBehindText() {
        for (float left : new float[]{44, 98, 162, 300}) {
            SkyArt.Place g = new SkyArt.Place(360, 250, 75, left);
            for (float a = 0; a <= 1; a += 0.05f) {
                assertTrue(g.x(a) + g.radius < g.textLeft);
                assertTrue(g.x(a) - g.radius > 0);
                assertTrue(g.y(a) - g.radius >= g.headerBottom);
            }
        }
    }

    // ---------- أوقات غريبة ----------

    @Test
    public void colourMovesSmoothlyAllDayEverywhere() {
        double[][] places = {cairo(2026, 12, 24, 2), cairo(2026, 6, 21, 3),
                PrayerTimes.compute(2026, 6, 21, 59.9, 10.75, 2, 1, 1),
                PrayerTimes.compute(2026, 12, 21, 59.9, 10.75, 1, 1, 1),
                PrayerTimes.compute(2026, 12, 24, 40.7, -74, 2, 3, 1)};
        for (double[] t : places) {
            SkyArt.State before = SkyArt.at(23 + 59 / 60.0, t, 45, 0, 14);
            for (int m = 0; m < 1440; m++) {
                SkyArt.State s = SkyArt.at(m / 60.0, t, 45, 0, 14);
                for (int shift = 0; shift <= 16; shift += 8) {
                    int jump = Math.abs((s.low >> shift & 255) - (before.low >> shift & 255));
                    assertTrue("نطّة " + jump + " الساعة " + m / 60 + ":" + m % 60, jump <= 8);
                }
                assertTrue(Math.abs(s.night - before.night) < 0.12);
                before = s;
            }
        }
    }

    @Test
    public void oddTimesDoNotBreak() {
        double[][] odd = {{0, 0, 0, 0, 0, 0}, {5, 5, 5, 5, 5, 5}, {12, 11, 10, 9, 8, 7},
                {3, 2, 13, 22, 23, 0.5}};
        for (double[] t : odd) {
            for (double h = 0; h < 24; h += 0.1) {
                SkyArt.State s = SkyArt.at(h, t, 70, 23.4, 14);
                assertTrue(s.glowPower >= 0 && s.glowPower <= 1);
                assertTrue(s.night >= 0 && s.night <= 1);
                assertTrue(s.sunAcross >= 0 && s.sunAcross <= 1);
                assertFalse(Float.isNaN(s.sunUp) || Float.isNaN(s.moonUp));
            }
        }
    }
}
