package com.salah.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** اختبارات «لفّ يمين / شمال» والحكم على البوصلة. */
public class QiblaTurnTest {

    @Test
    public void turnIsSignedAndWrapsAround() {
        assertEquals(32f, Qibla.turn(136, 104), 0.01f);
        assertEquals(-54f, Qibla.turn(136, 190), 0.01f);
        assertEquals(20f, Qibla.turn(10, 350), 0.01f);
        assertEquals(-20f, Qibla.turn(350, 10), 0.01f);
        assertEquals(0f, Qibla.turn(0, 360), 0.01f);
        assertEquals("١٨٠ مش −١٨٠", 180f, Qibla.turn(0, 180), 0.01f);
        assertEquals(180f, Qibla.turn(180, 0), 0.01f);
        assertEquals("اتجاه بالسالب من الحساس", 6f, Qibla.turn(1, -5), 0.01f);
        for (int b = 0; b < 360; b += 7) {
            for (int h = -360; h <= 720; h += 13) {
                float t = Qibla.turn(b, h);
                assertTrue(b + "," + h, t > -180f && t <= 180f);
                assertEquals(b, ((h + t) % 360 + 360) % 360, 0.01);
            }
        }
    }

    @Test
    public void smoothingTakesTheShortWay() {
        assertEquals(1.5f, Qibla.smooth(0, 10, 0.15f), 0.01f);
        assertEquals(1f, Qibla.smooth(359, 9, 0.2f), 0.01f);
        assertEquals(359f, Qibla.smooth(1, -9, 0.2f), 0.01f);
    }

    @Test
    public void alignmentDoesNotFlicker() {
        assertTrue(Qibla.aligned(false, 5));
        assertFalse(Qibla.aligned(false, -5.4f));
        assertTrue(Qibla.aligned(true, 7.9f));
        assertTrue(Qibla.aligned(true, -8f));
        assertFalse(Qibla.aligned(true, 8.1f));
    }

    @Test
    public void words() {
        assertEquals("لفّ يمين ٣٢ درجة", Qibla.say(32.4f));
        assertEquals("لفّ شمال ٥٤ درجة", Qibla.say(-54));
        assertEquals("لفّ يمين ٦ درجات", Qibla.say(6.2f));
        assertEquals("لفّ شمال ١٠ درجات", Qibla.say(-10));
        assertEquals("لفّ يمين ١١ درجة", Qibla.say(11));
        assertEquals("القبلة وراك", Qibla.say(180));
        assertEquals("القبلة وراك", Qibla.say(-176));
    }

    @Test
    public void sides() {
        assertEquals("الجنوب الشرقي", Qibla.side(136));
        assertEquals("الشمال", Qibla.side(0));
        assertEquals("الشمال", Qibla.side(350));
        assertEquals("الشمال الغربي", Qibla.side(293));
    }

    @Test
    public void compassIsTrustedOnlyWhenItShouldBe() {
        assertEquals(Qibla.GOOD, Qibla.compass(3, 44, Qibla.GOOD));
        assertEquals(Qibla.GOOD, Qibla.compass(2, 25, Qibla.GOOD));
        assertEquals(Qibla.WEAK, Qibla.compass(1, 44, Qibla.GOOD));
        assertEquals("الحساس نفسه بيقول مايتصدّقش", Qibla.BAD, Qibla.compass(0, 44, Qibla.GOOD));
        assertEquals("مغناطيس قريب", Qibla.BAD, Qibla.compass(3, 120, Qibla.GOOD));
        assertEquals("معدن حاجب المجال", Qibla.BAD, Qibla.compass(3, 15, Qibla.GOOD));
        assertEquals("مفيش قياس للقوة", Qibla.GOOD, Qibla.compass(3, 0, Qibla.GOOD));
        // على الحد مابيرعشش
        assertEquals(Qibla.BAD, Qibla.compass(3, 64, Qibla.BAD));
        assertEquals(Qibla.GOOD, Qibla.compass(3, 61, Qibla.BAD));
        assertEquals(Qibla.GOOD, Qibla.compass(3, 64, Qibla.GOOD));
    }
}
