package com.salah.app;

import android.content.Context;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * توقيت كلمات سورة لقارئ («الكلمة بتنوّر»)، من assets/words.
 * الملفات وصيغتها معمولة بـ tools/words/build_words.py.
 */
final class WordTimings {

    /** القراء اللي توقيتاتهم معمولة على نفس تسجيل everyayah اللي بينزّله التطبيق. */
    static final String[] READY = {"basit", "husary", "minshawi"};

    private static final int SURAS = 114;

    /** توقيت آية: كل كلمة بتنوّر من on لحد off، بالمللي ثانية من أول ملف الآية. */
    static final class Aya {
        final int[] on;
        final int[] off;
        /** نهاية آخر كلمة. */
        final int end;

        Aya(int[] on, int[] off, int end) {
            this.on = on;
            this.off = off;
            this.end = end;
        }

        /** أول كلمة منوّرة دلوقتي، أو −1 (سكتة طويلة أو الشيخ بيعيد كلام مالوش توقيت). */
        int first(int position) {
            int i = Arrays.binarySearch(on, position);
            if (i < 0) i = Math.max(0, -i - 2);
            if (position >= off[i]) return -1;
            while (i > 0 && on[i - 1] == on[i]) i--;
            return i;
        }

        /** آخر كلمة بتنوّر مع دي: كلمتين مالهمش فاصل في التوقيت بينوّروا مع بعض. */
        int last(int first) {
            int i = first;
            while (i + 1 < on.length && on[i + 1] == on[first]) i++;
            return i;
        }
    }

    private final Aya[] ayas;
    /** الملف الأصلي بيطوّل بعد آخر كلمة لحد كده. */
    private final int tail;

    private WordTimings(Aya[] ayas, int tail) {
        this.ayas = ayas;
        this.tail = tail;
    }

    static boolean has(String reciter) {
        return Arrays.asList(READY).contains(reciter);
    }

    /** بيتقري في خيط جانبي. null لو القارئ مالوش توقيت أو الملف فيه مشكلة. */
    static WordTimings load(Context c, String reciter, int sura) {
        if (!has(reciter)) return null;
        try (InputStream in = c.getAssets().open("words/" + reciter + ".bin")) {
            return read(in, sura);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    static WordTimings read(InputStream file, int sura) throws IOException {
        DataInputStream in = new DataInputStream(file);
        int tail = in.readUnsignedByte() * 100;
        int before = 0, size = 0;
        for (int s = 1; s <= SURAS; s++) {
            int n = in.readUnsignedShort();
            if (s < sura) before += n;
            if (s == sura) size = n;
        }
        in.readFully(new byte[before]);
        byte[] block = new byte[size];
        in.readFully(block);

        List<Aya> list = new ArrayList<>();
        InputStream b = new ByteArrayInputStream(block);
        while (b.available() > 0) list.add(aya(b));
        return new WordTimings(list.toArray(new Aya[0]), tail);
    }

    private static Aya aya(InputStream b) throws IOException {
        int n = varint(b);
        if (n == 0) return null;
        int[] on = new int[n];
        int[] off = new int[n];
        int at = 0;
        for (int i = 0; i < n; i++) {
            int v = varint(b);
            at += (v >> 1) * 10;
            on[i] = at;
            off[i] = (v & 1) == 0 ? Integer.MAX_VALUE : at + varint(b) * 10;
        }
        return new Aya(on, off, at + varint(b) * 10);
    }

    private static int varint(InputStream b) throws IOException {
        int value = 0;
        for (int shift = 0; ; shift += 7) {
            int x = b.read();
            if (x < 0) throw new EOFException();
            value |= (x & 127) << shift;
            if (x < 128) return value;
        }
    }

    /** توقيت الآية، أو null = الآية كلها تتظلل من غير كلمات. */
    Aya of(int ayah) {
        return ayah < 1 || ayah > ayas.length ? null : ayas[ayah - 1];
    }

    /**
     * طول الملف اللي شغّال على قد التوقيت؟ لو المستخدم حاطط تسجيل تاني مكان الملف
     * الكلمات هتنوّر في غير وقتها، فالأحسن ماتنوّرش.
     */
    boolean fits(Aya a, int durationMs) {
        return durationMs >= a.end - 300 && durationMs <= a.end + tail;
    }

    /**
     * أماكن الكلمات اللي بتتسمع في نص الآية: بداية ونهاية لكل كلمة.
     * علامات الوقف والسجدة لوحدها بين مسافتين فمش كلمات، والبسملة مكتوبة في أول الآية الأولى
     * بس مش في ملف الصوت (بالعدد مش بالنص، لأن «بِّسْمِ» مكتوبة غير كده في التين والقدر).
     */
    static int[] words(String text, int sura, int ayah) {
        int skip = ayah == 1 && basmala(sura) ? 4 : 0;
        int[] spots = new int[text.length() + 2];
        int n = 0;
        for (int start = 0; start < text.length(); ) {
            int end = start;
            while (end < text.length() && text.charAt(end) != ' ' && text.charAt(end) != '\u00A0') end++;
            if (hasLetter(text, start, end) && skip-- <= 0) {
                spots[n++] = start;
                spots[n++] = end;
            }
            start = end + 1;
        }
        return Arrays.copyOf(spots, n);
    }

    /** الآية الأولى والبسملة في سطر لوحدها: السطر الجديد مكان مسافة، فأماكن الحروف مابتتغيّرش. */
    static String basmalaLine(String first, int sura) {
        if (!basmala(sura)) return first;
        int at = -1;
        for (int i = 0; i < 4; i++) at = first.indexOf(' ', at + 1);
        return at < 0 ? first : first.substring(0, at) + "\n" + first.substring(at + 1);
    }

    /** البسملة في الفاتحة آية لوحدها، والتوبة من غير بسملة. */
    private static boolean basmala(int sura) {
        return sura != 1 && sura != 9;
    }

    private static boolean hasLetter(String text, int from, int to) {
        for (int i = from; i < to; i++) {
            if (Character.isLetter(text.charAt(i))) return true;
        }
        return false;
    }
}
