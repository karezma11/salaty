package com.salah.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** شريط التقدّم في السورة، أو موجة الصوت في «خط النور». النص عربي فالاتنين بيتملوا من اليمين. */
final class ReciteBar extends View {

    private static final int WAVES = 42;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ReciteStyle style;
    private final boolean wave;
    ReciteNow now;

    ReciteBar(Context c, ReciteStyle style) {
        super(c);
        this.style = style;
        wave = style.player == ReciteStyle.WAVE_NAME_BUTTONS;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (now == null) return;
        float w = getWidth(), h = getHeight();
        if (!wave) {
            p.setColor(style.track);
            c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(style.button);
            float x = w - Math.max(h, w * now.p);
            if (now.p > 0) c.drawRoundRect(x, 0, w, h, h / 2, h / 2, p);
            return;
        }
        float slot = w / WAVES, thick = slot * 0.6f;
        float loud = now.on ? now.lit : 0;
        double t = now.t % 1_000_000;
        for (int i = 0; i < WAVES; i++) {
            double v = Math.abs(Math.sin(t / 170 + i * 0.9) * Math.sin(t / 390 + i * 0.37));
            float tall = loud * (float) (0.35 + 0.65 * v) * (1 - 0.55f * Math.abs(i - 20.5f) / 21);
            float half = h / 2 * Math.max(0.08f, tall);
            float x = w - (i + 0.5f) * slot;
            p.setColor(i < now.p * WAVES ? style.button : ReciteArt.fade(style.button, 0.45f));
            c.drawRoundRect(x - thick / 2, h / 2 - half, x + thick / 2, h / 2 + half,
                    thick / 2, thick / 2, p);
        }
    }
}
