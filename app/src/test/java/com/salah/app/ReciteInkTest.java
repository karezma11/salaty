package com.salah.app;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

/** تقسيم السطر على مناطق الكلام: لو غلط، كلمة هتاخد لون غيرها أو تختفي. */
public class ReciteInkTest {

    private static final float FAR = ReciteInk.FAR;

    private final int[] zone = new int[8];
    private final float[] left = new float[8];

    /** سطر من ٢٠ لـ ٣٠٠. */
    private int split(int line, int[] cutLine, float... cutX) {
        return ReciteInk.split(line, 20, 300, cutLine, cutX, zone, left);
    }

    private void assertZones(int n, int... expected) {
        assertArrayEquals(expected, Arrays.copyOf(zone, n));
    }

    @Test
    public void lineOutsideTheAyahIsOnePiece() {
        int[] lines = {5, 5, 6, 6};
        float[] x = {200, 150, 180, 90};
        assertZones(split(3, lines, x), 0);
        assertEquals(-FAR, left[0], 0);
        assertZones(split(9, lines, x), 4);
        assertEquals(-FAR, left[0], 0);
    }

    @Test
    public void lineIsCutFromRightToLeft() {
        int[] lines = {5, 5, 6, 6};
        float[] x = {200, 150, 180, 90};
        int n = split(5, lines, x);
        assertZones(n, 0, 1, 2);
        assertArrayEquals(new float[]{200, 150, -FAR}, Arrays.copyOf(left, n), 0);
        n = split(6, lines, x);
        assertZones(n, 2, 3, 4);
        assertArrayEquals(new float[]{180, 90, -FAR}, Arrays.copyOf(left, n), 0);
    }

    @Test
    public void emptyZonesAreDropped() {
        // قبل أول كلمة: المتقال والكلمة الشغالة فاضيين
        assertZones(split(5, new int[]{5, 5, 5, 7}, 200, 200, 200, 90), 0, 3);
    }

    @Test
    public void cutAtTheLineEdgeLeavesNoSliver() {
        // الآية بادئة من أول السطر وخالصة في آخره: السطر كله حتة واحدة
        assertZones(split(5, new int[]{5, 5}, 303, 17), 1);
        assertZones(split(5, new int[]{5, 5}, 300, 20), 1);
    }

    @Test
    public void piecesAlwaysCoverTheWholeLine() {
        int[] lines = {2, 2, 3, 4, 4, 4, 6};
        float[] x = {250, 100, 280, 290, 160, 120, 60};
        for (int line = 0; line < 9; line++) {
            int n = split(line, lines, x);
            assertTrue(n > 0);
            assertEquals(-FAR, left[n - 1], 0);
            for (int i = 1; i < n; i++) {
                assertTrue(left[i] < left[i - 1]);
                assertTrue(zone[i] > zone[i - 1]);
            }
        }
    }
}
