package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/** اختبارات السبحة: الهزّة والهدف وسجل الأيام وأذكار المستخدم. */
public class TasbihTest {

    @Test
    public void strongEvery33AndAtTheTarget() {
        assertFalse(Tasbih.strong(0, 0));
        assertFalse(Tasbih.strong(32, 33));
        assertTrue(Tasbih.strong(33, 100));
        assertTrue(Tasbih.strong(66, 0));
        assertTrue(Tasbih.strong(100, 100));
        assertFalse(Tasbih.strong(101, 100));
        assertFalse(Tasbih.strong(100, 0));
    }

    @Test
    public void goalLine() {
        assertEquals("", Tasbih.goal(5, 0));
        assertEquals("الهدف ٣٣ · باقي ٤", Tasbih.goal(29, 33));
        assertEquals("كمّلت الهدف: ٣٣", Tasbih.goal(33, 33));
    }

    @Test
    public void logKeepsAWeek() {
        String log = Tasbih.put("", "2026-12-18", 40, "2026-12-12");
        log = Tasbih.put(log, "2026-12-20", 100, "2026-12-14");
        log = Tasbih.put(log, "2026-12-24", 7, "2026-12-18");
        assertEquals("2026-12-24=7;2026-12-20=100;2026-12-18=40", log);
        assertEquals(100, Tasbih.on(log, "2026-12-20"));
        assertEquals(0, Tasbih.on(log, "2026-12-21"));
        assertEquals(147, Tasbih.since(log, "2026-12-18"));
        assertEquals(107, Tasbih.since(log, "2026-12-19"));
        // نفس اليوم بيتبدّل مش بيتجمّع، واليوم اللي خرج من الأسبوع بيتشال
        log = Tasbih.put(log, "2026-12-24", 8, "2026-12-19");
        assertEquals("2026-12-24=8;2026-12-20=100", log);
        assertEquals("", Tasbih.put("2026-12-24=8", "2026-12-24", 0, "2026-12-18"));
    }

    @Test
    public void brokenLogIsIgnored() {
        assertEquals(0, Tasbih.on("", "2026-12-24"));
        assertEquals(5, Tasbih.since("2026-12-24=;x;2026-12-23=5", "2026-12-18"));
    }

    @Test
    public void ownPhrases() {
        String raw = Tasbih.addMine("", "  رب اغفر لي \n وتب عليّ ");
        raw = Tasbih.addMine(raw, "يا رب");
        assertEquals(raw, Tasbih.addMine(raw, "   "));
        List<String[]> mine = Tasbih.mine(raw);
        assertEquals(2, mine.size());
        assertEquals("رب اغفر لي وتب عليّ", mine.get(0)[1]);
        assertEquals("u2", mine.get(1)[0]);
        // المفتاح مابيتكررش بعد المسح، عشان المجاميع ماتتلخبطش
        raw = Tasbih.addMine(Tasbih.removeMine(raw, "u1"), "حسبي الله");
        assertEquals("u2", Tasbih.mine(raw).get(0)[0]);
        assertEquals("u3", Tasbih.mine(raw).get(1)[0]);
        assertTrue(Tasbih.mine("").isEmpty());
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 300; i++) big.append('ا');
        assertEquals(Tasbih.MAX_PHRASE, Tasbih.mine(Tasbih.addMine("", big.toString())).get(0)[1].length());
    }
}
