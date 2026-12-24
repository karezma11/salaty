package com.salah.app;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** هزّتين بس: خفيفة لكل عدّة، وأقوى لما حاجة تكمل. لو الموبايل رفض، مابيحصلش حاجة. */
final class Haptics {

    private Haptics() {
    }

    static void tick(Context c) {
        buzz(c, VibrationEffect.EFFECT_TICK, 14);
    }

    static void strong(Context c) {
        buzz(c, VibrationEffect.EFFECT_HEAVY_CLICK, 45);
    }

    private static void buzz(Context c, int effect, int ms) {
        try {
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            // موبايلات رخيصة كتير بتقول إنها مابتعرفش الهزّات الجاهزة، فبتاخد هزّة عادية قصيرة
            boolean ready = Build.VERSION.SDK_INT >= 29 && (Build.VERSION.SDK_INT < 30
                    || v.areAllEffectsSupported(effect) != Vibrator.VIBRATION_EFFECT_SUPPORT_NO);
            v.vibrate(ready ? VibrationEffect.createPredefined(effect)
                    : VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {
        }
    }
}
