package com.salah.app;

/** حالة التلاوة في لحظة: الرسم كله (الخلفية والكلمة المنوّرة) بيتحسب منها ومن غير أي حاجة تانية. */
final class ReciteNow {

    /** بعد ما الكلمة تخلص نورها بينطفي في المدة دي. */
    static final float FADE_MS = 450;

    /** ساعة الحركة بالمللي ثانية (تمايل القنديل، موج النيل…). واقفة مع «تقليل الحركة». */
    long t;
    /** فيه تلاوة للسورة دي (شغّالة أو واقفة مؤقتًا). من غيرها الكلام كله واضح ومفيش نور. */
    boolean on;
    /** الآية الشغالة من ١، وعدد آيات السورة. */
    int ayah = 1, count = 1;
    /** وصلنا فين في الآية، وفي السورة كلها: من ٠ لـ ١. */
    float q, p;
    /** من ٠ لـ ١ بعد ما الآية تتغيّر على طول (لفّة الوردة). */
    float turn = 1;

    /** فيه توقيت كلمات؟ لو لأ بتتنوّر الآية كلها. */
    boolean words;
    /** الكلمة الشغالة (من word لـ wordEnd، غالبًا واحدة)، أو −1 قبل أول كلمة. */
    int word = -1, wordEnd = -1;
    /** اتقال قد إيه من الكلمة، من ٠ لـ ١. */
    float said;
    /** من إمتى الكلمة بدأت، بالمللي ثانية. */
    float since;
    /** قوة النور: ١ وهي بتتقال، وبيقل لحد ٠ بعدها. */
    float lit;
    /** الكلمة خلصت ولسه اللي بعدها مابدأتش. */
    boolean read;
    /** الكلمة نفسها، لقلب الوردة، واسم السورة لو النص مخفي (وضع الحفظ). */
    String text = "", name = "";
    boolean hide;

    /** يحسب الكلمة من مكان الصوت في ملف الآية. */
    void at(WordTimings.Aya a, float ms) {
        words = true;
        int i = -1;
        while (i + 1 < a.on.length && a.on[i + 1] <= ms) i++;
        if (i < 0) {
            word = wordEnd = -1;
            said = lit = since = 0;
            read = false;
            return;
        }
        int first = i;
        while (first > 0 && a.on[first - 1] == a.on[i]) first--;
        word = first;
        wordEnd = i;
        float on = a.on[i];
        float off = Math.min(a.off[i], i + 1 < a.on.length ? a.on[i + 1] : a.end);
        since = ms - on;
        said = clamp((ms - on) / Math.max(1, off - on));
        read = ms >= off;
        lit = read ? clamp(1 - (ms - off) / FADE_MS) : 1;
    }

    /** من غير توقيت كلمات: الآية كلها. */
    void wholeAyah() {
        words = false;
        word = wordEnd = -1;
        said = since = 0;
        lit = 1;
        read = false;
    }

    /** مكان الآية والسورة. */
    void place(int ayah, int count, float q) {
        this.ayah = ayah;
        this.count = Math.max(1, count);
        this.q = clamp(q);
        p = clamp((ayah - 1 + this.q) / this.count);
    }

    static float clamp(float x) {
        return x < 0 ? 0 : x > 1 ? 1 : x;
    }

    static float mix(float a, float b, float p) {
        return a + (b - a) * p;
    }

    /** بداية ونهاية ناعمين. */
    static float ease(float x) {
        float p = clamp(x);
        return p < 0.5f ? 4 * p * p * p : 1 - (float) Math.pow(-2 * p + 2, 3) / 2;
    }

    /** بيجري في الأول ويهدى في الآخر. */
    static float out(float x) {
        return 1 - (float) Math.pow(1 - clamp(x), 3);
    }
}
