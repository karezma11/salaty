package com.salah.app;

/**
 * مكان الصوت بين كل سؤال للمشغّل والتاني: بيمشي بالساعة، والسؤال بيظبطه من غير ما الكلمة ترجع لورا.
 */
final class ReciteClock {

    static final int ASK_MS = 200;
    /** فرق أكبر من كده مش غلطة قياس: الشيخ بدأ من الأول أو المستخدم نطّ. */
    private static final float JUMP_MS = 160;

    private float ms = -1;
    private long at, asked;
    private float speed = 1;

    boolean due(long now) {
        return ms < 0 || now - asked >= ASK_MS;
    }

    void heard(int position, long now, float speed) {
        float guess = at(now);
        ms = guess < 0 || Math.abs(position - guess) > JUMP_MS ? position
                : Math.max(guess, guess + (position - guess) * 0.3f);
        at = asked = now;
        this.speed = speed;
    }

    /** المشغّل ساكت: نفضل عند آخر مكان. */
    void hold(long now) {
        if (ms >= 0) ms = at(now);
        at = asked = now;
        speed = 0;
    }

    void reset() {
        ms = -1;
    }

    /** −1 = لسه مانعرفش. */
    float at(long now) {
        return ms < 0 ? -1 : ms + (now - at) * speed;
    }
}
