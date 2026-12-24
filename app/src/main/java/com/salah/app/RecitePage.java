package com.salah.app;

import android.graphics.Canvas;
import android.graphics.Shader;

/**
 * نص السورة وهو متقسّم سطور، بالبكسل من أول النص. الرسم بيتعامل مع دي مش مع Layout
 * عشان يترسم على الكمبيوتر كمان من غير موبايل.
 */
interface RecitePage {

    int lineCount();

    /** السطر اللي عند الارتفاع ده (أول أو آخر سطر لو بره النص). */
    int lineAt(float y);

    float top(int line);

    float bottom(int line);

    /** السطر اللي الحروف قاعدة عليه. */
    float base(int line);

    float left(int line);

    float right(int line);

    /** حجم الخط بالبكسل. */
    float size();

    /**
     * يرسم السطور من first لـ last جوه القصّ الحالي للـ canvas بلون واحد أو تدرّج
     * (مع التدرّج شفافية color هي اللي بتتاخد)، وعلامات الآيات بلونها هي.
     * كل سطر بيترسم لوحده، فالقصّ ينفع يبقى أوسع من السطر من غير ما يبان من اللي جنبه حاجة.
     */
    void draw(Canvas c, int first, int last, int color, Shader shader, int markColor);

    /** مكان الآية الشغالة وكلماتها. */
    final class Aya {
        /** سطر أول الآية وآخرها. */
        int firstLine, lastLine;
        /** النص ماشي من اليمين: الآية بتبدأ من startX في أول سطر وبتخلص عند endX في آخر سطر. */
        float startX, endX;
        /** لكل كلمة سطرها وحدودها. فاضيين لو مفيش توقيت كلمات. */
        int[] line = {};
        float[] left = {}, right = {};
        /** الكلمة آخرها ميم صغيرة (ـٌۢ) بتطلع ناحية الكلمة اللي بعدها. */
        boolean[] meem = {};
    }
}
