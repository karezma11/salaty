package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

/** «ليلة الرؤية»: تثبيت أول شهر، والسؤال بيظهر إمتى، وأيام ممنوع صيامها. */
public class RuyaTest {

    private static final int RAMADAN = Hijri.monthKey(1448, 9);
    private static final int SHAWWAL = Hijri.monthKey(1448, 10);

    private static Hijri.Cal cal(int offset, Object... starts) {
        Map<Integer, Long> m = new HashMap<>();
        for (int i = 0; i < starts.length; i += 2) m.put((Integer) starts[i], (Long) starts[i + 1]);
        return new Hijri.Cal(offset, m);
    }

    private static void date(Hijri.Date d, int m, int day) {
        assertEquals(m + "/" + day, d.month + "/" + d.day);
    }

    @Test
    public void withoutStartsMatchesTheTable() {
        long jd = Hijri.gregorianToJd(2026, 1, 1);
        for (int i = 0; i < 1200; i++) {
            Hijri.Date a = cal(0).at(jd + i), b = cal(0, RAMADAN, cal(0).start(RAMADAN)).at(jd + i);
            assertEquals(a.text(), b.text());
        }
    }

    @Test
    public void announcedADayLater() {
        long first = cal(0).start(RAMADAN);
        Hijri.Cal c = cal(0, RAMADAN, first + 1);
        date(c.at(first - 1), 8, 29);
        date(c.at(first), 8, 30);
        date(c.at(first + 1), 9, 1);
        // الشهور البعيدة ماتأثرتش: التثبيت لشهره بس
        assertEquals(cal(0).at(first + 120).text(), c.at(first + 120).text());
        assertEquals(cal(0).at(first - 60).text(), c.at(first - 60).text());
    }

    @Test
    public void announcedADayEarlierThanTheTable() {
        long first = cal(0).start(SHAWWAL);
        Hijri.Cal c = cal(0, SHAWWAL, first - 1);
        date(c.at(first - 2), 9, 29);
        date(c.at(first - 1), 10, 1);
    }

    @Test
    public void everyMonthStays29Or30AndDaysNeverJump() {
        long first = cal(0).start(RAMADAN);
        for (int offset = -2; offset <= 2; offset++) {
            for (long shift = -2; shift <= 2; shift++) {
                Hijri.Cal c = cal(offset, RAMADAN, first - offset + shift);
                Hijri.Date prev = c.at(first - 100);
                for (long jd = first - 99; jd < first + 100; jd++) {
                    Hijri.Date d = c.at(jd);
                    boolean next = d.day == prev.day + 1 && d.month == prev.month;
                    boolean turn = d.day == 1 && prev.day >= 29
                            && Hijri.monthKey(d.year, d.month)
                            == Hijri.monthKey(prev.year, prev.month) + 1;
                    // تعديل يومين كاملين محتاج شهر ٢٨ أو ٣١ في مكان واحد، واليومين دول برّه الاستخدام
                    if (Math.abs(shift) < 2) {
                        assertTrue(prev.text() + " ← " + d.text(), next || turn);
                    }
                    prev = d;
                }
            }
        }
    }

    @Test
    public void questionWindow() {
        long first = cal(0).start(RAMADAN);
        Hijri.Cal c = cal(0);
        assertEquals(Ruya.NONE, Ruya.state(c, first - 1, false).kind);
        Ruya.State night = Ruya.state(c, first - 1, true);
        assertEquals(Ruya.TONIGHT, night.kind);
        assertEquals(RAMADAN, night.monthKey);
        assertEquals(first, night.first);
        Ruya.State morning = Ruya.state(c, first, false);
        assertEquals(Ruya.MORNING, morning.kind);
        assertEquals(first, morning.first);
        assertEquals(Ruya.NONE, Ruya.state(c, first, true).kind);
        assertEquals(Ruya.NONE, Ruya.state(c, first - 10, true).kind);
    }

    @Test
    public void questionStaysAfterAnyAnswer() {
        long first = cal(0).start(RAMADAN);
        for (long answer = first; answer <= first + 1; answer++) {
            Hijri.Cal c = cal(0, RAMADAN, answer);
            assertEquals(answer, Ruya.state(c, first - 1, true).answer);
            assertEquals(answer, Ruya.state(c, first, false).answer);
            // ليلة ٣٠ مفيش سؤال تاني
            assertEquals(Ruya.NONE, Ruya.state(c, first, true).kind);
        }
    }

    @Test
    public void onlyTheThreeMonths() {
        long jd = cal(0).start(Hijri.monthKey(1448, 1));
        StringBuilder months = new StringBuilder();
        for (int i = 0; i < 354; i++) {
            Ruya.State s = Ruya.state(cal(0), jd + i, true);
            if (s.kind == Ruya.TONIGHT) months.append(s.month()).append(' ');
        }
        assertEquals("9 10 12 ", months.toString());
    }

    @Test
    public void startsSurviveSaving() {
        Map<Integer, Long> m = Hijri.parseStarts("17384=2461446,زبالة,17385=x,=5,17386=2461476");
        assertEquals("17384=2461446,17386=2461476", Hijri.joinStarts(m));
        assertEquals("", Hijri.joinStarts(Hijri.parseStarts(null)));
    }

    @Test
    public void noFastingOnForbiddenDays() {
        for (int dow = Calendar.SUNDAY; dow <= Calendar.SATURDAY; dow++) {
            assertNull(Hijri.fastingReason(new Hijri.Date(1448, 10, 1), dow));
            for (int d = 10; d <= 13; d++) {
                assertNull(Hijri.fastingReason(new Hijri.Date(1448, 12, d), dow));
            }
        }
        assertEquals("يوم عرفة", Hijri.fastingReason(new Hijri.Date(1448, 12, 9), Calendar.MONDAY));
        assertTrue(Hijri.fastingReason(new Hijri.Date(1448, 12, 14), Calendar.FRIDAY).contains("البيض"));
        assertTrue(Hijri.fastingReason(new Hijri.Date(1448, 11, 13), Calendar.FRIDAY).contains("البيض"));
    }
}
