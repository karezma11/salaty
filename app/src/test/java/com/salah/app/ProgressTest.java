package com.salah.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** الختمة مابتنطّش لقدام لما المستخدم يفتح سورة من آخر المصحف. */
public class ProgressTest {

    @Test
    public void openingALateSuraDoesNotMoveTheKhatma() {
        // واقف في البقرة (١٠٠) وفتح الكهف (٢١٤١) وقراها
        assertEquals(100, Progress.advance(100, 2141, 2250));
        assertEquals(130, Progress.advance(100, 101, 130));
        assertEquals("بيعيد كام آية ويكمّل", 130, Progress.advance(100, 90, 130));
        assertEquals("نطّ آيات قليلة", 130, Progress.advance(100, 108, 130));
        assertEquals("مابيرجعش لورا", 100, Progress.advance(100, 20, 60));
        assertEquals(7, Progress.advance(0, 1, 7));
    }

    @Test
    public void flingingIsNotReading() {
        assertEquals(0, Progress.counted(0, 286, 1000));
        assertEquals(20, Progress.counted(0, 286, 30000));
        assertEquals(5, Progress.counted(10, 15, 600000));
        assertEquals(0, Progress.counted(15, 10, 600000));
    }
}
