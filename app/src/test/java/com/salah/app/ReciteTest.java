package com.salah.app;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/** أشكال التلاوة: الكلمة الشغالة، وساعة الصوت، ومقاسات الشاشات. */
public class ReciteTest {

    private static final float D = 0.001f;

    /** ٣ كلمات: الأولى والتانية بدأوا مع بعض، والتالتة بعد سكتة، وآخرها مفتوح لحد آخر الآية. */
    private static final WordTimings.Aya AYA = new WordTimings.Aya(
            new int[]{100, 100, 1000}, new int[]{700, 700, Integer.MAX_VALUE}, 2000);

    @Test
    public void beforeTheFirstWordNothingIsLit() {
        ReciteNow now = new ReciteNow();
        now.at(AYA, 50);
        assertTrue(now.words);
        assertEquals(-1, now.word);
        assertEquals(0, now.lit, D);
    }

    @Test
    public void wordsThatStartTogetherAreLitTogether() {
        ReciteNow now = new ReciteNow();
        now.at(AYA, 400);
        assertEquals(0, now.word);
        assertEquals(1, now.wordEnd);
        assertEquals(0.5f, now.said, D);
        assertEquals(300, now.since, D);
        assertEquals(1, now.lit, D);
        assertFalse(now.read);
    }

    @Test
    public void lightFadesAfterTheWordEnds() {
        ReciteNow now = new ReciteNow();
        now.at(AYA, 700 + ReciteNow.FADE_MS / 3);
        assertTrue(now.read);
        assertEquals(1, now.said, D);
        assertEquals(2 / 3f, now.lit, D);
        now.at(AYA, 990);
        assertEquals(0, now.word);
        assertTrue(now.lit < 0.4f);
    }

    @Test
    public void openWordRunsToTheEndOfTheAyah() {
        ReciteNow now = new ReciteNow();
        now.at(AYA, 1500);
        assertEquals(2, now.word);
        assertEquals(0.5f, now.said, D);
        now.at(AYA, 90_000);
        assertEquals(2, now.word);
        assertEquals(0, now.lit, D);
    }

    @Test
    public void progressCoversTheWholeSura() {
        ReciteNow now = new ReciteNow();
        now.place(1, 1, 0);
        assertEquals(0, now.p, D);
        now.place(6, 11, 0.5f);
        assertEquals(0.5f, now.p, D);
        now.place(286, 286, 5);
        assertEquals(1, now.p, D);
    }

    @Test
    public void clockRunsBetweenQuestionsAndNeverGoesBack() {
        ReciteClock clock = new ReciteClock();
        assertEquals(-1, clock.at(0), D);
        clock.heard(1000, 0, 1);
        assertEquals(1100, clock.at(100), D);
        assertFalse(clock.due(100));
        assertTrue(clock.due(ReciteClock.ASK_MS));
        // المشغّل بيقول أقل شوية: الكلمة ماترجعش لورا
        clock.heard(1150, 200, 1);
        assertEquals(1200, clock.at(200), D);
        // أكتر شوية: بنلحقه بالراحة
        assertEquals(1350, clock.at(400), D);
        clock.heard(1500, 400, 1);
        assertEquals(1395, clock.at(400), D);
    }

    /** الصوت بيتأخر شوية في أول الآية: الفرق لازم يقفل في ثانية أو اتنين، ومن غير رجوع. */
    @Test
    public void clockWaitsForASoundThatStartsLate() {
        ReciteClock clock = new ReciteClock();
        float before = -1;
        for (int t = 0; t <= 2000; t += 20) {
            if (clock.due(t)) clock.heard(Math.max(0, t - 150), t, 1);
            assertTrue(clock.at(t) >= before);
            before = clock.at(t);
        }
        assertEquals(1850, clock.at(2000), 15);
    }

    /** وقفت من شاشة القفل بعد ما التطبيق اتقفل: المكان الحقيقي بيغلب الساعة. */
    @Test
    public void clockTakesTheRealPlaceWhenPausedInTheBackground() {
        ReciteClock clock = new ReciteClock();
        clock.heard(24_000, 0, 1);
        clock.heard(27_000, 60_000, 0);
        assertEquals(27_000, clock.at(90_000), D);
    }

    @Test
    public void clockJumpsWhenTheAyahIsRepeated() {
        ReciteClock clock = new ReciteClock();
        clock.heard(9000, 0, 1);
        clock.heard(20, 200, 1);
        assertEquals(20, clock.at(200), D);
    }

    @Test
    public void clockWaitsWhilePausedAndFollowsTheSpeed() {
        ReciteClock clock = new ReciteClock();
        clock.heard(1000, 0, 1.5f);
        assertEquals(1150, clock.at(100), D);
        clock.hold(100);
        assertEquals(1150, clock.at(60_000), D);
    }

    @Test
    public void everyStyleLeavesRoomForTheText() {
        for (int id = 1; id <= ReciteStyle.COUNT; id++) {
            ReciteStyle s = ReciteStyle.of(id);
            assertEquals(id, s.id);
            assertTrue(s.light >= 1 && s.light <= ReciteStyle.LIGHTS.length);
            // من أقصر شاشة بيتفتح عليها الشكل لأطول موبايل، والمشغّل بأكبر خط
            for (float h = 522; h <= 860; h += 13) {
                float room = h - s.topFor(h) - s.gapFor(h) - 190;
                assertTrue(s.name + " " + h, room >= 60);
            }
        }
        assertEquals(ReciteStyle.LIGHTS.length, ReciteStyle.LIGHT_NOTES.length);
        assertTrue(ReciteStyle.fits(1080, 2300));
        assertFalse(ReciteStyle.fits(2300, 1080));
        assertFalse(ReciteStyle.fits(1800, 2100));
    }

    @Test
    public void basmalaOnItsOwnLineKeepsEveryWordInPlace() throws Exception {
        for (int sura = 1; sura <= 114; sura++) {
            String first = firstAyah(sura);
            String shown = WordTimings.basmalaLine(first, sura);
            assertEquals(first, shown.replace('\n', ' '));
            boolean cut = sura != 1 && sura != 9;
            assertEquals("سورة " + sura, cut, shown.indexOf('\n') > 0);
            if (cut) assertEquals(4, shown.substring(0, shown.indexOf('\n')).split(" ").length);
            assertArrayEquals(WordTimings.words(first, sura, 1),
                    WordTimings.words(shown.replace('\n', ' '), sura, 1));
        }
    }

    private static String firstAyah(int sura) throws Exception {
        Path root = Paths.get("src/main/assets/quran");
        if (!Files.exists(root)) root = Paths.get("app").resolve(root);
        List<String> lines = Files.readAllLines(root.resolve(sura + ".txt"),
                StandardCharsets.UTF_8);
        String line = lines.get(0);
        return line.substring(line.indexOf('|') + 1);
    }
}
