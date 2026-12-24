package com.salah.app;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/** «الكلمة بتنوّر»: ملفات التوقيت الحقيقية قصاد نص المصحف اللي في التطبيق. */
public class WordTimingsTest {

    private static File asset(String path) {
        File f = new File("src/main/assets/" + path);
        return f.exists() ? f : new File("app/src/main/assets/" + path);
    }

    private static WordTimings timings(String reciter, int sura) throws IOException {
        try (InputStream in = Files.newInputStream(asset("words/" + reciter + ".bin").toPath())) {
            return WordTimings.read(in, sura);
        }
    }

    /** نص الآيات، ومعاه علامة رقم الآية زي ما الشاشة بتكتبها. */
    private static String[] sura(int sura) throws IOException {
        List<String> lines = Files.readAllLines(asset("quran/" + sura + ".txt").toPath(),
                StandardCharsets.UTF_8);
        lines.removeIf(l -> l.indexOf('|') <= 0);
        String[] out = new String[lines.size() + 1];
        for (int a = 1; a < out.length; a++) {
            String line = lines.get(a - 1);
            out[a] = line.substring(line.indexOf('|') + 1) + Quran.ayaMark(a);
        }
        return out;
    }

    private static int count(int sura, int ayah) throws IOException {
        return WordTimings.words(sura(sura)[ayah], sura, ayah).length / 2;
    }

    /** لو حد غيّر تسجيل قارئ في Reciters، التوقيت مش هيبقى بتاعه. */
    @Test
    public void timingsAreForTheRecordingTheAppDownloads() {
        assertEquals("Abdul_Basit_Murattal_64kbps", Reciters.byId("basit").folder);
        assertEquals("Husary_64kbps", Reciters.byId("husary").folder);
        assertEquals("Minshawy_Murattal_128kbps", Reciters.byId("minshawi").folder);
        assertFalse(WordTimings.has("alafasy"));
        assertFalse(WordTimings.has("sudais"));
    }

    @Test
    public void everyAyahIsEmptyOrInOrderAndMatchesTheText() throws IOException {
        for (String reciter : WordTimings.READY) {
            int with = 0;
            for (int s = 1; s <= 114; s++) {
                WordTimings t = timings(reciter, s);
                String[] text = sura(s);
                assertNull(t.of(0));
                assertNull(t.of(text.length));
                for (int a = 1; a < text.length; a++) {
                    WordTimings.Aya aya = t.of(a);
                    if (aya == null) continue;
                    with++;
                    String at = reciter + " " + s + ":" + a;
                    assertEquals(at, WordTimings.words(text[a], s, a).length / 2, aya.on.length);
                    assertTrue(at, aya.on[0] >= 0);
                    for (int i = 0; i < aya.on.length; i++) {
                        if (i > 0) assertTrue(at, aya.on[i] >= aya.on[i - 1]);
                        assertTrue(at, aya.off[i] > aya.on[i]);
                    }
                    assertTrue(at, aya.end >= aya.on[aya.on.length - 1]);
                }
            }
            assertTrue(reciter + " " + with, with > 6200);
        }
    }

    @Test
    public void knownSurasHaveTimingsForEveryWord() throws IOException {
        int[][] whole = {{9, 129}, {18, 110}, {95, 8}, {97, 5}, {112, 4}, {113, 5}, {114, 6}};
        for (String reciter : WordTimings.READY) {
            assertEquals(128, timings(reciter, 2).of(282).on.length);
            for (int[] s : whole) {
                WordTimings t = timings(reciter, s[0]);
                int missing = 0;
                for (int a = 1; a <= s[1]; a++) {
                    if (t.of(a) == null) missing++;
                    else assertEquals(count(s[0], a), t.of(a).on.length);
                }
                // التوبة فيها آية أو اتنين الشيخ عاد فيهم كلام فالتوقيت مش مفهوم
                assertTrue(reciter + " " + s[0], missing <= (s[0] == 9 ? 2 : 0));
            }
            WordTimings fatiha = timings(reciter, 1);
            int[] words = {4, 4, 2, 3, 4, 3, 9};
            for (int a = 1; a <= 7; a++) {
                assertEquals(words[a - 1], count(1, a));
                // «مالك يوم الدين» لعبد الباسط: المصدر مافصلش الكلمات، فبتتظلل كلها
                if (reciter.equals("basit") && a == 4) assertNull(fatiha.of(a));
                else assertEquals(words[a - 1], fatiha.of(a).on.length);
            }
        }
    }

    @Test
    public void basmalaAndPauseMarksAreNotWords() throws IOException {
        String tin = sura(95)[1];
        int[] w = WordTimings.words(tin, 95, 1);
        assertEquals(4, w.length);
        assertTrue(tin.substring(w[0], w[1]).startsWith("وَ"));
        assertEquals(2, count(112, 2));
        assertEquals(1, count(2, 1));
        // أول التوبة مفيهاش بسملة، والفاتحة البسملة هي الآية
        assertEquals(0, WordTimings.words(sura(9)[1], 9, 1)[0]);
        assertEquals(0, WordTimings.words(sura(1)[1], 1, 1)[0]);
        assertArrayEquals(new int[]{0, 2, 5, 7}, WordTimings.words("قل ۖ هو\u00A0۝٢ ", 5, 2));
    }

    /** المسافة اللي مابتتكسرش قبل علامة الوقف مابتغيّرش عدد الكلمات ولا أماكنها في أي آية. */
    @Test
    public void pauseMarksStayWithTheirWord() throws IOException {
        for (int s = 1; s <= 114; s++) {
            String[] ayas = sura(s);
            for (int a = 1; a < ayas.length; a++) {
                String kept = Quran.keepMarks(ayas[a]);
                assertEquals(ayas[a].length(), kept.length());
                assertFalse(s + ":" + a, kept.matches("(?s).* [\u06D6-\u06DB\u06E9].*"));
                assertArrayEquals(s + ":" + a, WordTimings.words(ayas[a], s, a),
                        WordTimings.words(kept, s, a));
            }
        }
    }

    @Test
    public void picksTheWordAtTheRightTime() {
        int never = Integer.MAX_VALUE;
        WordTimings.Aya a = new WordTimings.Aya(
                new int[]{500, 900, 900, 5000}, new int[]{never, never, 2000, never}, 6000);
        assertEquals(0, a.first(0));       // قبل ما يبدأ: أول كلمة مستنياه
        assertEquals(0, a.first(899));
        assertEquals(1, a.first(900));     // الاتنين مع بعض
        assertEquals(2, a.last(1));
        assertEquals(-1, a.first(2000));   // سكتة طويلة أو إعادة
        assertEquals(3, a.first(5000));
        assertEquals(3, a.last(3));
        assertEquals(3, a.first(90000));   // آخر كلمة لحد ما الآية تخلص
        assertEquals(0, a.first(100));     // تكرار الآية: بيرجع من الأول
    }

    @Test
    public void anotherRecordingDoesNotLightWords() throws IOException {
        WordTimings t = timings("basit", 112);
        WordTimings.Aya a = t.of(1);
        assertNotNull(a);
        assertTrue(t.fits(a, a.end + 700));
        assertFalse(t.fits(a, a.end + 1600));
        assertFalse(t.fits(a, a.end - 1000));
        assertFalse(t.fits(a, -1));
        // الحصري ملفاته فيها سكوت لحد حوالي ٥ ثواني في الآخر
        WordTimings husary = timings("husary", 18);
        assertTrue(husary.fits(husary.of(10), 25260));
    }
}
