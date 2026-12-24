package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** «فوانيس الصيام»: العلامات والقضا والتراويح، والشهر اللي بيتعرض. */
public class FastingLogTest {

    private static final String EMPTY = "000000000000000000000000000000";
    private static final int KEY = Hijri.monthKey(1448, 9);

    private static Hijri.Cal cal(long... sure) {
        Map<Integer, Long> starts = new TreeMap<>();
        for (int i = 0; i < sure.length; i++) if (sure[i] > 0) starts.put(KEY + i, sure[i]);
        return new Hijri.Cal(0, starts);
    }

    // ---------- العلامات ----------

    @Test
    public void savedTextIsAlwaysThirtyDays() {
        assertEquals(EMPTY, FastingLog.clean(null, FastingLog.REPAID));
        assertEquals(EMPTY, FastingLog.clean("", FastingLog.REPAID));
        assertEquals("123" + EMPTY.substring(3), FastingLog.clean("123", FastingLog.REPAID));
        // أرقام عربي أو حاجة مش بتاعتنا = من غير علامة
        assertEquals("1000" + EMPTY.substring(4), FastingLog.clean("1٢9x", FastingLog.REPAID));
        assertEquals(30, FastingLog.clean(EMPTY + "111", FastingLog.REPAID).length());
    }

    @Test
    public void marksCountAndClear() {
        String m = FastingLog.with(EMPTY, 1, FastingLog.FASTED);
        m = FastingLog.with(m, 30, FastingLog.FASTED);
        m = FastingLog.with(m, 4, FastingLog.OWED);
        assertEquals(30, m.length());
        assertEquals(2, FastingLog.count(m, FastingLog.FASTED));
        assertEquals(1, FastingLog.count(m, FastingLog.OWED));
        assertEquals(27, FastingLog.count(m, FastingLog.NONE));
        assertEquals(EMPTY, FastingLog.with(FastingLog.with(FastingLog.with(m, 1, '0'), 30, '0'),
                4, '0'));
        assertEquals("يوم برّه الشهر مابيغيّرش حاجة", m, FastingLog.with(m, 31, '1'));
        assertEquals(m, FastingLog.with(m, 0, '1'));
    }

    @Test
    public void unmarkedIsPastOnlyAndNeverCalledMissed() {
        String m = FastingLog.with(FastingLog.with(EMPTY, 1, '1'), 3, '2');
        assertEquals(Arrays.asList(2, 4), FastingLog.unmarked(m, 5, 30));
        assertEquals("النهارده مش محسوب", Collections.emptyList(),
                FastingLog.unmarked(EMPTY, 1, 30));
        assertEquals("لسه ماجاش", Collections.emptyList(), FastingLog.unmarked(EMPTY, 0, 30));
        assertEquals("خلص وهو ٢٩", 29, FastingLog.unmarked(EMPTY, 31, 29).size());
    }

    @Test
    public void askWording() {
        assertEquals("يوم لسه ماعلّمتوش", FastingLog.ask(1));
        assertEquals("يومين لسه ماعلّمتهمش", FastingLog.ask(2));
        assertEquals("٣ أيام لسه ماعلّمتهاش", FastingLog.ask(3));
        assertEquals("١٢ يوم لسه ماعلّمتهاش", FastingLog.ask(12));
    }

    // ---------- التراويح ----------

    @Test
    public void rakahsStayAsciiAndInRange() {
        Locale old = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("ar", "EG"));
            String n = EMPTY;
            n = FastingLog.withRakahs(n, 1, 8);
            n = FastingLog.withRakahs(n, 2, 20);
            n = FastingLog.withRakahs(n, 30, 36);
            assertEquals("4a", n.substring(0, 2));
            assertEquals('i', n.charAt(29));
            assertEquals(8, FastingLog.rakahs(n, 1));
            assertEquals(20, FastingLog.rakahs(n, 2));
            assertEquals(0, FastingLog.rakahs(n, 3));
            assertEquals(64, FastingLog.totalRakahs(n));
            assertEquals(36, FastingLog.rakahs(FastingLog.withRakahs(n, 1, 38), 1));
            assertEquals(0, FastingLog.rakahs(FastingLog.withRakahs(n, 1, -2), 1));
            assertEquals("بيرجع زي ما اتحفظ", n, FastingLog.clean(n, 'i'));
        } finally {
            Locale.setDefault(old);
        }
    }

    @Test
    public void rakahWording() {
        assertEquals("ركعتين", FastingLog.rakahText(2));
        assertEquals("٨ ركعات", FastingLog.rakahText(8));
        assertEquals("٢٠ ركعة", FastingLog.rakahText(20));
    }

    // ---------- القضا ----------

    @Test
    public void owedComesFromEveryYear() {
        Map<String, Object> all = new HashMap<>();
        all.put("fast_1448", FastingLog.with(FastingLog.with(EMPTY, 4, '2'), 9, '3'));
        all.put("fast_1447", FastingLog.with(FastingLog.with(EMPTY, 8, '2'), 2, '2'));
        all.put("fast_other", "2222");
        all.put("fast_1446", 5);
        all.put("read_2026-12-24", 40);
        List<int[]> owed = FastingLog.owedDays(all);
        assertEquals(3, owed.size());
        assertEquals("1447/2 1447/8 1448/4", owed.get(0)[0] + "/" + owed.get(0)[1] + " "
                + owed.get(1)[0] + "/" + owed.get(1)[1] + " "
                + owed.get(2)[0] + "/" + owed.get(2)[1]);
    }

    // ---------- الشهر ----------

    @Test
    public void beforeRamadanShowsTheComingOne() {
        long first = cal().start(KEY);
        FastingLog.Month m = FastingLog.month(cal(), first - 46, y -> true);
        assertEquals(1448, m.year);
        assertEquals(0, m.today);
        assertEquals(46, m.left);
        assertFalse(m.now());
        assertFalse(m.over());
        assertEquals("باقي ٤٦ يوم", FastingLog.summary(m, 0, 0));
        assertEquals("باقي ٤٦ يوم، وعليك ٢", FastingLog.summary(m, 0, 2));
    }

    @Test
    public void insideRamadan() {
        long first = cal().start(KEY);
        FastingLog.Month m = FastingLog.month(cal(), first + 11, y -> false);
        assertEquals(1448, m.year);
        assertEquals(12, m.today);
        assertEquals("مانعرفش آخره لسه", 30, m.length);
        assertTrue(m.now());
        assertEquals("صمت ١١، وعليك ٢", FastingLog.summary(m, 11, 2));
        assertEquals("نوّر فانوس النهارده", FastingLog.summary(m, 0, 0));
    }

    @Test
    public void afterRamadanKeepsTheLastOneWhileItHasMarks() {
        long eid = cal().start(KEY + 1);
        FastingLog.Month m = FastingLog.month(cal(), eid, y -> y == 1448);
        assertEquals(1448, m.year);
        assertTrue(m.over());
        assertEquals("صمت ٢٨، وعليك ٢", FastingLog.summary(m, 28, 2));
        // في السنة الهجرية الجديدة كمان، لحد ما يفضل شهرين
        long next = cal().start(Hijri.monthKey(1449, 9));
        assertEquals(1448, FastingLog.month(cal(), next - 61, y -> true).year);
        assertEquals(1449, FastingLog.month(cal(), next - 60, y -> true).year);
        // مستعملهاش السنة دي: الجاي على طول، من غير ٣٠ يوم «ماعلّمتهاش»
        FastingLog.Month fresh = FastingLog.month(cal(), eid + 5, y -> false);
        assertEquals(1449, fresh.year);
        assertEquals(0, fresh.today);
        assertTrue(fresh.left > 300);
    }

    @Test
    public void lengthFollowsTheAnnouncement() {
        long first = cal().start(KEY);
        // اتعلن إن العيد بعد ٢٩ يوم
        FastingLog.Month m = FastingLog.month(cal(first, first + 29), first + 28, y -> true);
        assertEquals(29, m.length);
        assertEquals(29, m.today);
        // وخلص فعلًا
        m = FastingLog.month(cal(first, first + 29), first + 29, y -> true);
        assertEquals(29, m.length);
        assertTrue(m.over());
        // أول الشهر اتأخر يوم: رقم اليوم بيتغيّر، والعلامات مع رقمها
        assertEquals(11, FastingLog.month(cal(first + 1), first + 11, y -> true).today);
    }

    @Test
    public void tarawihNightStartsAtMaghrib() {
        long first = cal().start(KEY);
        FastingLog.Month eve = FastingLog.month(cal(), first - 1, y -> true);
        assertEquals("ليلة أول رمضان", 1, eve.night(true));
        assertEquals(0, eve.night(false));
        assertEquals(0, FastingLog.month(cal(), first - 2, y -> true).night(true));
        FastingLog.Month m = FastingLog.month(cal(), first + 11, y -> true);
        assertEquals("لحد المغرب الليلة اللي فاتت", 12, m.night(false));
        assertEquals(13, m.night(true));
        FastingLog.Month last = FastingLog.month(cal(first, first + 29), first + 28, y -> true);
        assertEquals(29, last.night(false));
        assertEquals("ليلة العيد", 0, last.night(true));
    }
}
