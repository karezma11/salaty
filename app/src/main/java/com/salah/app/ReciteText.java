package com.salah.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Shader;
import android.text.Layout;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;
import android.util.SparseArray;

import androidx.appcompat.widget.AppCompatTextView;

import java.util.List;

/**
 * نص السورة في أشكال التلاوة: بيتقاس ويتلمس ويتقري بقارئ الشاشة زي أي TextView، بس مابيترسمش.
 * الرسم في ReciteStage: بيرسم السطور اللي باينة بس، فالكلمة بتتحرك كل فريم حتى في البقرة
 * (الـ TextView كان هيعيد رسم ٥٥ ألف حرف في كل مرة).
 */
final class ReciteText extends AppCompatTextView {

    /**
     * سطور الأميري الطبيعية واسعة (٢٫٤٥ من حجم الخط)، والأشكال متصممة على ٢٫١. بس علامات الوقف
     * بتطلع فوق الكلمة قوي: السورة اللي فيها وقف بتاخد السطر الطبيعي، وإلا العلامة تلزق في
     * السطر اللي فوقها وتبان كأنها بتاعته.
     */
    private static final float LINES = 0.86f;
    /** الحد بين كل سطرين: تحت أغلب الحروف، مش عند حدود Layout. */
    private static final float DROP = 0.67f;

    /** لون علامات الآيات في الرسمة الجاية. */
    final int[] mark = {0xFF888888};
    /** الرسم وقع لأي سبب: النص يترسم بالطريقة العادية بدل ما الشاشة تفضى. */
    boolean plain;
    private Page page;

    ReciteText(Context c) {
        super(c);
    }

    @Override
    public void setText(CharSequence text, BufferType type) {
        setLineSpacing(0, lines(text));
        super.setText(text, type);
    }

    static float lines(CharSequence text) {
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= '\u06D6' && ch <= '\u06DB') return 1;
        }
        return LINES;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (plain) super.onDraw(c);
    }

    /** السطور زي ما هي مقاسة دلوقتي، أو null لو لسه. */
    RecitePage page() {
        Layout l = getLayout();
        if (l == null) return null;
        if (page == null || page.l != l) page = new Page(l, mark);
        return page;
    }

    static RecitePage page(Layout l, int[] mark) {
        return new Page(l, mark);
    }

    private static final class Page implements RecitePage {
        final Layout l;
        final int[] mark;
        private final SparseArray<Row> rows = new SparseArray<>();
        private final Matrix own = new Matrix(), moved = new Matrix();

        Page(Layout l, int[] mark) {
            this.l = l;
            this.mark = mark;
        }

        @Override
        public int lineCount() {
            return l.getLineCount();
        }

        @Override
        public int lineAt(float y) {
            int line = l.getLineForVertical((int) y);
            if (line > 0 && y < top(line)) return line - 1;
            return line < l.getLineCount() - 1 && y >= bottom(line) ? line + 1 : line;
        }

        @Override
        public float top(int line) {
            return line == 0 ? 0 : bottom(line - 1);
        }

        @Override
        public float bottom(int line) {
            return l.getLineBaseline(line) + DROP * size();
        }

        @Override
        public float base(int line) {
            return l.getLineBaseline(line);
        }

        @Override
        public float left(int line) {
            return l.getLineLeft(line);
        }

        @Override
        public float right(int line) {
            return l.getLineRight(line);
        }

        @Override
        public float size() {
            return l.getPaint().getTextSize();
        }

        @Override
        public void draw(Canvas c, int first, int last, int color, Shader shader, int markColor) {
            TextPaint p = l.getPaint();
            int oldColor = p.getColor();
            Shader oldShader = p.getShader();
            p.setColor(color);
            mark[0] = markColor;
            if (shader != null) shader.getLocalMatrix(own);
            for (int i = first; i <= last; i++) {
                Row r = row(i);
                if (shader != null) {
                    // التدرّج متظبط على أماكن الصفحة، والسطر متزحلق لمكانه
                    moved.set(own);
                    moved.postTranslate(-r.x, -r.y);
                    shader.setLocalMatrix(moved);
                }
                p.setShader(shader);
                c.translate(r.x, r.y);
                r.one.draw(c);
                c.translate(-r.x, -r.y);
            }
            if (shader != null) shader.setLocalMatrix(own);
            p.setColor(oldColor);
            p.setShader(oldShader);
        }

        private Row row(int i) {
            Row r = rows.get(i);
            if (r == null) {
                // اللي باين على الشاشة عمره ما بيوصل للعدد ده
                if (rows.size() > 60) rows.clear();
                rows.put(i, r = new Row(l, i));
            }
            return r;
        }
    }

    /**
     * سطر واحد لوحده، ومكانه في الصفحة. كسرة «ٱلرَّحِيمِ» وعلامات الوقف بيعدّوا حدود سطرهم على
     * السطر اللي جنبه، فلو السورة كلها Layout واحد القصّ بيقطع حتة منهم. ومع كده السورة الطويلة
     * بتترسم بسرعة القصيرة: السطر مافيهوش غير علامات آياته.
     */
    private static final class Row {
        final Layout one;
        final float x, y;

        Row(Layout l, int line) {
            int first = l.getLineStart(line), last = l.getLineEnd(line);
            if (last > first && l.getText().charAt(last - 1) == '\n') last--;
            CharSequence text = new SpannableString(l.getText().subSequence(first, last));
            one = StaticLayout.Builder.obtain(text, 0, text.length(), l.getPaint(), 2 * l.getWidth())
                    .setTextDirection(TextDirectionHeuristics.RTL).build();
            x = l.getLineRight(line) - one.getPrimaryHorizontal(0);
            y = l.getLineBaseline(line) - one.getLineBaseline(0);
        }
    }

    /** علامة الآية: أصغر من الكلام، ولونها بيتغيّر مع الشكل من غير ما النص يتقاس من جديد. */
    private static final class MarkInk extends MetricAffectingSpan {
        private final int[] color;

        MarkInk(int[] color) {
            this.color = color;
        }

        @Override
        public void updateMeasureState(TextPaint p) {
            p.setTextSize(p.getTextSize() * 0.8f);
        }

        @Override
        public void updateDrawState(TextPaint p) {
            updateMeasureState(p);
            p.setShader(null);
            p.setColor(color[0]);
        }
    }

    /**
     * نص السورة: البسملة في سطر لوحدها، ومع oneByOne كل آية في سطر جديد. السطر الجديد
     * بياخد مكان مسافة موجودة، فأماكن الحروف بتفضل زي ما هي في المصحف.
     */
    static SpannableStringBuilder compose(List<Quran.Aya> ayas, int sura, boolean oneByOne,
                                          int[] start, int[] end, int[] markColor) {
        SpannableStringBuilder text = new SpannableStringBuilder();
        for (Quran.Aya aya : ayas) {
            int from = text.length();
            String words = Quran.keepMarks(aya.text);
            text.append(aya.number == 1 ? WordTimings.basmalaLine(words, sura) : words);
            int m = text.length();
            String sign = Quran.ayaMark(aya.number);
            boolean last = aya.number == ayas.size();
            text.append(oneByOne && !last ? sign.substring(0, sign.length() - 1) + "\n" : sign);
            text.setSpan(new MarkInk(markColor), m, text.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (aya.number < start.length) {
                start[aya.number] = from;
                end[aya.number] = text.length();
            }
        }
        return text;
    }

    /** مكان الآية على السطور، ومكان كل كلمة لو spots مش null (بداية ونهاية لكل كلمة من أول الآية). */
    static RecitePage.Aya place(Layout l, int start, int end, int[] spots) {
        RecitePage.Aya a = new RecitePage.Aya();
        Ruler ruler = new Ruler(l);
        a.firstLine = l.getLineForOffset(start);
        a.lastLine = l.getLineForOffset(end - 1);
        a.startX = ruler.x(a.firstLine, start);
        a.endX = ruler.leftOf(a.lastLine, end);
        int n = spots == null ? 0 : spots.length / 2;
        a.line = new int[n];
        a.left = new float[n];
        a.right = new float[n];
        a.meem = new boolean[n];
        for (int i = 0; i < n; i++) {
            int from = start + spots[2 * i];
            int line = l.getLineForOffset(from);
            a.line[i] = line;
            a.right[i] = ruler.x(line, from);
            a.left[i] = ruler.leftOf(line, start + spots[2 * i + 1]);
            a.meem[i] = l.getText().charAt(start + spots[2 * i + 1] - 1) == '\u06E2';
        }
        return a;
    }

    /**
     * مكان الحرف على السطر. النص المتقاس في الخلفية (PrecomputedText) أندرويد بيرجّع لكل حروفه
     * نفس المكان في getPrimaryHorizontal، فبنقيس السطر لوحده كنص عادي (مرة لكل سطر في الآية).
     */
    private static final class Ruler {
        private final Layout l;
        private Row row;
        private int line = -1, first;

        Ruler(Layout l) {
            this.l = l;
        }

        float x(int at, int offset) {
            if (at != line) {
                line = at;
                first = l.getLineStart(at);
                row = new Row(l, at);
            }
            int k = Math.min(offset - first, row.one.getText().length());
            return row.x + row.one.getPrimaryHorizontal(k);
        }

        /** الحد الشمال لكلام بيخلص عند offset: لو الحرف ده نزل للسطر اللي بعده يبقى آخر السطر. */
        float leftOf(int at, int offset) {
            return l.getLineForOffset(offset) == at && offset < l.getText().length()
                    ? x(at, offset) : l.getLineLeft(at);
        }
    }
}
