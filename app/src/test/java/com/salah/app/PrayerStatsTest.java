package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class PrayerStatsTest {

    /** كل الأيام كاملة منفردًا. */
    private static int[][] full(int days) {
        int[][] s = new int[days][5];
        for (int[] d : s) Arrays.fill(d, PrayerLog.ALONE);
        return s;
    }

    @Test
    public void countsPrayedAndJamaa() {
        int[][] s = full(10);
        s[0] = new int[]{PrayerLog.JAMAA, PrayerLog.ALONE, 0, 0, 0};
        assertEquals(32, PrayerStats.count(s, 7, false));
        assertEquals(1, PrayerStats.count(s, 7, true));
    }

    @Test
    public void unfinishedTodayKeepsTheStreak() {
        int[][] s = full(5);
        s[0][4] = 0;
        s[4][0] = 0;
        assertEquals(3, PrayerStats.streak(s));
        s[0][4] = PrayerLog.ALONE;
        assertEquals(4, PrayerStats.streak(s));
        s[1][2] = 0;
        assertEquals(1, PrayerStats.streak(s));
    }

    @Test
    public void emptyLogAsksToStart() {
        assertEquals(-1, PrayerStats.firstRecorded(new int[30][5]));
        assertTrue(PrayerStats.tip(new int[30][5])[0].startsWith("سجّل"));
    }

    @Test
    public void tipNamesTheMostMissedAndIgnoresDaysBeforeTheFirstRecord() {
        int[][] s = new int[30][5];
        Arrays.fill(s[0], PrayerLog.ALONE);
        Arrays.fill(s[1], PrayerLog.ALONE);
        Arrays.fill(s[2], PrayerLog.ALONE);
        s[1][0] = 0;
        s[2][0] = 0;
        s[2][4] = 0;
        String[] tip = PrayerStats.tip(s);
        assertTrue(tip[0].endsWith("الفجر"));
        assertEquals("ما اتسجّلتش يومين في آخر يومين", tip[1]);
    }

    @Test
    public void tipComparesWithTheWeekBefore() {
        int[][] s = full(30);
        s[3][0] = 0;
        s[9][0] = 0;
        s[10][0] = 0;
        assertTrue(PrayerStats.tip(s)[1].endsWith("أحسن من الأسبوع اللي قبله"));
        assertTrue(PrayerStats.tip(full(30))[0].startsWith("ما شاء الله"));
    }

    @Test
    public void arabicDayCounts() {
        assertEquals("يوم واحد", PrayerStats.days(1));
        assertEquals("يومين", PrayerStats.days(2));
        assertEquals("٣ أيام", PrayerStats.days(3));
        assertEquals("١١ يوم", PrayerStats.days(11));
    }
}
