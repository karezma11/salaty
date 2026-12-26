package com.salah.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.media.AudioAttributes;
import android.media.AudioManager;

import org.junit.Test;

/** إمتى الأذان والمنبّه يسكتوا عشان مكالمة، وإمتى لأ. */
public class SoundFocusTest {

    @Test
    public void phoneCallAndRinging() {
        assertTrue(SoundFocus.isCall(AudioManager.MODE_IN_CALL));
        assertTrue(SoundFocus.isCall(AudioManager.MODE_RINGTONE));
    }

    @Test
    public void internetCalls() {
        assertTrue("واتساب بيرن", SoundFocus.isCall(AudioManager.MODE_NORMAL,
                AudioAttributes.USAGE_NOTIFICATION_RINGTONE));
        assertTrue("واتساب بيتكلم", SoundFocus.isCall(AudioManager.MODE_IN_COMMUNICATION,
                AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_VOICE_COMMUNICATION));
        assertFalse("تطبيق ساب الوضع بعد المكالمة: الأذان لازم يطلع",
                SoundFocus.isCall(AudioManager.MODE_IN_COMMUNICATION));
    }

    @Test
    public void otherSoundsDoNotSilenceTheAdhan() {
        assertFalse(SoundFocus.isCall(AudioManager.MODE_NORMAL));
        assertFalse(SoundFocus.isCall(AudioManager.MODE_NORMAL, AudioAttributes.USAGE_MEDIA,
                AudioAttributes.USAGE_GAME, AudioAttributes.USAGE_NOTIFICATION,
                AudioAttributes.USAGE_ALARM, AudioAttributes.USAGE_VOICE_COMMUNICATION));
    }
}
