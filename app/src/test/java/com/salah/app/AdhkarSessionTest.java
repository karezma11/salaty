package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** أعداد جلسة الأذكار بتتراجع هنا على نص قاعدة البيانات نفسه. */
public class AdhkarSessionTest {

    private static final int[] PRAYERS = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR,
            PrayerTimes.MAGHRIB, PrayerTimes.ISHA};

    private final List<Dhikr.Item> all = new ArrayList<>();

    @Before
    public void readAsset() throws Exception {
        File dir = new File("").getAbsoluteFile(), file = null;
        for (; dir != null && file == null; dir = dir.getParentFile()) {
            for (String p : new String[]{"src/main/assets/", "app/src/main/assets/"}) {
                File f = new File(dir, p + "adhkar/items.txt");
                if (f.exists()) file = f;
            }
        }
        assumeTrue("شغّل الاختبار من جوه المشروع", file != null);
        for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            String[] p = line.split("\\|", 4);
            if (p.length < 3 || !p[0].matches("\\d+")) continue;
            all.add(new Dhikr.Item(Integer.parseInt(p[0]), Integer.parseInt(p[1]), p[2],
                    p.length > 3 ? p[3] : ""));
        }
        assertTrue(all.size() > 200);
    }

    private List<Dhikr.Item> chapter(int id) {
        List<Dhikr.Item> out = new ArrayList<>();
        for (Dhikr.Item it : all) if (it.chapterId == id) out.add(it);
        return out;
    }

    /** العدد المكتوب في آخر نص الذكر؛ ومن غير عدد يبقى مرة. */
    private static int written(String text) {
        String t = Quran.normalize(text);
        return t.contains("(ثلاث مرات") ? 3 : t.contains("(اربع مرات") ? 4
                : t.contains("(سبع مرات") ? 7 : t.contains("(عشر مرات") ? 10
                : t.contains("(مائه مره") ? 100 : 1;
    }

    @Test
    public void tableMatchesTheTextExactly() {
        Set<Integer> table = new HashSet<>();
        for (int[] c : AdhkarSession.COUNTS) assertTrue("مكرر " + c[0], table.add(c[0]));
        Set<Integer> asset = new HashSet<>();
        for (int ch : new int[]{AdhkarSession.MORNING, AdhkarSession.EVENING}) {
            for (Dhikr.Item it : chapter(ch)) {
                asset.add(it.id);
                assertTrue("مش في الجدول: " + it.id, table.contains(it.id));
                assertEquals("عدد " + it.id, written(it.text), AdhkarSession.count(it.id));
            }
        }
        assertEquals("الجدول فيه أرقام مش في الأبواب", asset, table);
        assertEquals(23, chapter(AdhkarSession.MORNING).size());
        assertEquals(21, chapter(AdhkarSession.EVENING).size());
    }

    @Test
    public void everyStepIsReady() {
        for (int ch : new int[]{AdhkarSession.AFTER_PRAYER, AdhkarSession.MORNING, AdhkarSession.EVENING}) {
            for (int prayer : PRAYERS) {
                List<AdhkarSession.Step> steps = AdhkarSession.steps(chapter(ch), prayer);
                assertFalse(steps.isEmpty());
                for (AdhkarSession.Step s : steps) {
                    assertTrue(s.count >= 1);
                    assertFalse(s.text.trim().isEmpty());
                    // العدد بيتشال من النص ويبقى سطر لوحده، والنجوم بتبقى أرقام آيات
                    assertFalse(s.text, s.text.matches("(?s).*[()\\[\\]*].*"));
                }
            }
        }
    }

    @Test
    public void afterPrayer() {
        List<AdhkarSession.Step> dhuhr = AdhkarSession.steps(
                chapter(AdhkarSession.AFTER_PRAYER), PrayerTimes.DHUHR);
        int[][] want = {{66, 3}, {66, 1}, {67, 3}, {67, 1}, {68, 1}, {69, 33}, {69, 33}, {69, 33},
                {69, 1}, {70, 1}, {71, 1}};
        assertEquals(want.length, dhuhr.size());
        for (int i = 0; i < want.length; i++) {
            assertEquals(want[i][0], dhuhr.get(i).item.id);
            assertEquals("خطوة " + i, want[i][1], dhuhr.get(i).count);
        }
        assertEquals("أَسْتَغْفِرُ اللَّهَ", dhuhr.get(0).text);
        assertTrue(dhuhr.get(1).text.startsWith("اللَّهُمَّ أَنْتَ السَّلاَمُ"));
        assertTrue(dhuhr.get(2).text.startsWith("لاَ إِلَهَ إِلاَّ اللَّهُ") && dhuhr.get(2).text.endsWith("قَدِيرٌ"));
        assertTrue(dhuhr.get(3).text.startsWith("اللَّهُمَّ لاَ مَانِعَ"));
        assertEquals("سُبْحَانَ اللَّهِ", dhuhr.get(5).text);
        assertEquals("الْحَمْدُ لِلَّهِ", dhuhr.get(6).text);
        assertEquals("اللَّهُ أَكْبَرُ", dhuhr.get(7).text);
        assertTrue(dhuhr.get(8).text.startsWith("لاَ إِلَهَ إِلاَّ اللَّهُ وَحْدَهُ"));

        List<AdhkarSession.Step> fajr = AdhkarSession.steps(
                chapter(AdhkarSession.AFTER_PRAYER), PrayerTimes.FAJR);
        assertEquals(13, fajr.size());
        assertEquals(72, fajr.get(11).item.id);
        assertEquals(10, fajr.get(11).count);
        assertEquals(73, fajr.get(12).item.id);
        List<AdhkarSession.Step> maghrib = AdhkarSession.steps(
                chapter(AdhkarSession.AFTER_PRAYER), PrayerTimes.MAGHRIB);
        assertEquals(12, maghrib.size());
        assertEquals(72, maghrib.get(11).item.id);
    }

    @Test
    public void quranTextGetsAyahNumbers() {
        AdhkarSession.Step quls = AdhkarSession.steps(chapter(AdhkarSession.MORNING), 0).get(1);
        assertEquals("ثلاث مرات", quls.note);
        assertEquals("كل سورة في سطر", 3, quls.text.split("\n").length);
        String[] sura = quls.text.split("\n");
        assertTrue(sura[0], sura[0].contains("أَحَدٌ\u00A0۝١ ") && sura[0].endsWith("أَحَدٌ\u00A0۝٤﴾"));
        assertTrue(sura[1], sura[1].endsWith("حَسَدَ\u00A0۝٥﴾"));
        assertTrue(sura[2], sura[2].endsWith("۝٦﴾"));
    }

    private AdhkarSession session() {
        return new AdhkarSession(AdhkarSession.steps(chapter(AdhkarSession.AFTER_PRAYER),
                PrayerTimes.DHUHR));
    }

    @Test
    public void countsDownAndMovesOn() {
        AdhkarSession s = session();
        assertEquals(2, s.tap());
        assertEquals(1, s.tap());
        assertEquals(0, s.tap());
        assertEquals("ضغطة زيادة وهو بينقل", -1, s.tap());
        s.next();
        assertEquals(1, s.index());
        assertEquals(1, s.left());
        // رجّع واحدة من أول الذكر = آخر عدّة في اللي قبله
        assertTrue(s.undo());
        assertEquals(0, s.index());
        assertEquals(1, s.left());
        assertTrue(s.undo());
        assertEquals(2, s.left());
        assertTrue(s.undo());
        assertFalse("مفيش حاجة ترجع", s.undo());
    }

    @Test
    public void skippingKeepsWhatWasCounted() {
        AdhkarSession s = session();
        s.tap();
        s.next();
        assertTrue(s.previous());
        assertEquals("اللي اتعدّى بيفضل مكان ما وقف", 2, s.left());
        s.tap();
        s.tap();
        // رجوع وهو واقف على علامة الصح، وبعدين تقدّم تاني: الذكر لازم يبقى بيتعدّ
        assertFalse(s.previous());
        s.next();
        assertTrue(s.previous());
        assertEquals(3, s.left());
    }

    @Test
    public void endAndBack() {
        AdhkarSession s = session();
        while (!s.finished()) {
            if (s.tap() == 0) s.next();
        }
        assertEquals(-1, s.tap());
        s.next();
        assertEquals(s.steps.size(), s.index());
        assertTrue(s.undo());
        assertEquals(1, s.left());
    }

    @Test
    public void resumesTheSameDayOnly() {
        AdhkarSession s = session();
        for (int i = 0; i < 5; i++) {
            s.next();
        }
        for (int i = 0; i < 12; i++) s.tap();
        String saved = s.save("2026-12-24");
        assertNotNull(saved);

        AdhkarSession same = session();
        same.restore(saved, "2026-12-24");
        assertEquals(5, same.index());
        assertEquals(21, same.left());

        AdhkarSession tomorrow = session();
        tomorrow.restore(saved, "2026-12-25");
        assertEquals(0, tomorrow.index());

        // اتقفلت على علامة الصح: بتفتح على اللي بعده
        while (s.tap() > 0) {
        }
        AdhkarSession after = session();
        after.restore(s.save("2026-12-24"), "2026-12-24");
        assertEquals(6, after.index());
        assertEquals(33, after.left());
    }

    @Test
    public void knowsWhenItsDone() {
        AdhkarSession s = new AdhkarSession(AdhkarSession.steps(chapter(28), 0));
        assertFalse(AdhkarSession.done(null, "2026-12-24"));
        assertFalse(AdhkarSession.done(s.save("2026-12-24"), "2026-12-24"));
        while (!s.finished()) s.next();
        assertTrue(AdhkarSession.done(s.save("2026-12-24"), "2026-12-24"));
        assertFalse(AdhkarSession.done(s.save("2026-12-24"), "2026-12-25"));
        // آخر عدّة اتعدّت والشاشة اتقفلت قبل ما تنقل
        assertTrue(AdhkarSession.done("2026-12-24|1|0,0", "2026-12-24"));
        assertFalse(AdhkarSession.done("2026-12-24|1|0,3", "2026-12-24"));
        assertFalse(AdhkarSession.done("2026-12-24|0|0,10", "2026-12-24"));
    }

    @Test
    public void badSavesStartOver() {
        for (String bad : new String[]{null, "", "2026-12-24", "2026-12-24|x|1,2",
                "2026-12-24|2|1,1", "2026-12-24|99|3,1,3,1,1,33,33,33,1,1,1",
                "2026-12-24|2|9,1,3,1,1,33,33,33,1,1,1"}) {
            AdhkarSession s = session();
            s.restore(bad, "2026-12-24");
            assertEquals(bad, 0, s.index());
            assertEquals(bad, 3, s.left());
        }
    }
}
