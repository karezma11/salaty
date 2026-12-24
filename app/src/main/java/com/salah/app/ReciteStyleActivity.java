package com.salah.app;

import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * اختيار شكل شاشة التلاوة ونور الكلمة: فوق الشاشة نفسها شغّالة على سورة الضحى من غير صوت،
 * وتحتها الأشكال والأنوار. مفيش حاجة بتتغيّر غير لما يدوس «استخدمه».
 */
public class ReciteStyleActivity extends BaseActivity {

    /** الشاشة اللي ورا ينفع تعرض شكل من الجداد؟ (الموبايل بالعرض = لأ). */
    static final String EXTRA_FITS = "fits";
    private static final int SURA = 93;
    private static final int BACK = 0xFF071F17, CARD = 0xFF0E3226, GOLD = 0xFFE2B04A,
            SOFT = 0xFFC9DDD2;
    /** سكتة بين كل آيتين في العرض. */
    private static final int BREATH = 500;

    private final TextView[] styleNames = new TextView[ReciteStyle.COUNT + 1];
    private final ImageView[] styleCards = new ImageView[ReciteStyle.COUNT + 1];
    private final ReciteSample[] lights = new ReciteSample[ReciteStyle.LIGHTS.length + 1];
    private Preview preview;
    private TextView name, note, lightNote;
    private View lightRow;
    private View[] around;

    private List<Quran.Aya> ayas;
    private WordTimings timings;
    private ReciteScreen screen;
    private ReciteFollow follow;
    private int[] start, end;
    private int style, light;
    private int ayah = 2;
    private float ms;
    private long last;
    private boolean big;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ReciteScreen.edges(getWindow(), BACK, BACK, false, false);
        ayas = Quran.ayas(this, SURA);
        // اللي داخل من الشكل العادي جاي يشوف الجديد
        int mine = Prefs.reciteScreen(this);
        style = saved != null ? saved.getInt("style") : Math.max(1, mine);
        light = saved != null ? saved.getInt("light") : lightFor(style);
        Prefs.setSeenRecite(this);
        setContentView(build());
        choose(style, light);
        drawCards();
        new Thread(() -> {
            WordTimings t = WordTimings.load(getApplicationContext(), WordTimings.READY[0], SURA);
            runOnUiThread(() -> {
                timings = t;
                if (follow != null) follow.timings(t, 0);
            });
        }).start();
    }

    /** الشكل اللي مختاره قبل كده بيرجع بنوره، وأي شكل تاني بالنور اللي متصمم معاه. */
    private int lightFor(int id) {
        if (id == ReciteStyle.CLASSIC) return light;
        ReciteStyle s = ReciteStyle.of(id);
        return id == Prefs.reciteScreen(this) ? Prefs.reciteLight(this, s) : s.light;
    }

    private View build() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView title = text("شكل شاشة التلاوة", 20, 0xFFFFFFFF, Ui.boldTypeface(this));
        title.setGravity(Gravity.CENTER);
        page.addView(title, margins(-1, -2, 16, 8, 16, 4));

        preview = new Preview();
        preview.setContentDescription("عرض حي للشكل، دوس عليه يكبر");
        preview.setOnClickListener(v -> grow(!big));
        page.addView(preview, new LinearLayout.LayoutParams(-1, 0, 1));

        name = text("", 18, GOLD, Ui.boldTypeface(this));
        name.setGravity(Gravity.CENTER);
        page.addView(name, margins(-1, -2, 16, 6, 16, 0));
        note = text("", 13, SOFT, null);
        note.setGravity(Gravity.CENTER);
        note.setMaxLines(2);
        page.addView(note, margins(-1, -2, 20, 0, 20, 6));

        LinearLayout shapes = row();
        for (int i = 0; i <= ReciteStyle.COUNT; i++) shapes.addView(card(i),
                margins(-2, -2, 4, 0, 4, 0));
        View shapeRow = strip(shapes);
        page.addView(shapeRow, -1, -2);

        lightNote = text("", 13, SOFT, null);
        lightNote.setGravity(Gravity.CENTER);
        page.addView(lightNote, margins(-1, -2, 16, 8, 16, 4));
        LinearLayout glows = row();
        for (int i = 1; i <= lights.length; i++) {
            // «الآية كلها» في الآخر
            final int id = i % lights.length;
            lights[id] = new ReciteSample(this, id, ayas);
            lights[id].setOnClickListener(v -> choose(style, id));
            glows.addView(lights[id], margins(px(112), px(66), 4, 0, 4, 0));
        }
        lightRow = strip(glows);
        page.addView(lightRow, -1, -2);

        TextView use = text("استخدمه", 17, 0xFF1D1500, Typeface.DEFAULT_BOLD);
        use.setGravity(Gravity.CENTER);
        GradientDrawable gold = new GradientDrawable();
        gold.setCornerRadius(px(26));
        gold.setColor(GOLD);
        use.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40000000), gold, null));
        use.setMinHeight(px(52));
        use.setOnClickListener(v -> save());
        page.addView(use, margins(-1, -2, 16, 10, 16, 12));

        around = new View[]{title, name, note, shapeRow, lightNote, lightRow};
        return page;
    }

    /** صورة الشكل واسمه تحتها. */
    private View card(int id) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView picture = new ImageView(this);
        picture.setPadding(px(3), px(3), px(3), px(3));
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(picture, px(58), px(108));
        TextView label = text(styleName(id), 12, SOFT, null);
        label.setMaxLines(1);
        card.addView(label, margins(-2, -2, 2, 2, 2, 0));
        card.setOnClickListener(v -> choose(id, lightFor(id)));
        styleCards[id] = picture;
        styleNames[id] = label;
        return card;
    }

    private static String styleName(int id) {
        return id == ReciteStyle.CLASSIC ? "الشكل العادي" : ReciteStyle.of(id).name;
    }

    private void choose(int newStyle, int newLight) {
        boolean other = newStyle != style || preview.getChildCount() == 0;
        style = newStyle;
        light = newLight;
        boolean classic = style == ReciteStyle.CLASSIC;
        if (other) {
            if (classic) showClassic();
            else showStyle(ReciteStyle.of(style));
        }
        if (screen != null) {
            screen.stage.light = light;
            screen.stage.start();
        }
        name.setText(styleName(style));
        note.setText(classic ? "شاشة التلاوة زي ما كانت، والآية بتتظلل"
                : ReciteStyle.of(style).note);
        for (int i = 0; i < styleCards.length; i++) {
            styleCards[i].setBackground(ring(i == style));
            styleNames[i].setTextColor(i == style ? GOLD : SOFT);
            ((View) styleCards[i].getParent()).setSelected(i == style);
        }
        lightRow.setAlpha(classic ? 0.35f : 1);
        for (ReciteSample s : lights) {
            s.show(classic ? null : ReciteStyle.of(style), light);
            s.setEnabled(!classic);
        }
        lightNote.setText(classic ? "الأنوار دي للأشكال الجديدة"
                : light == 0 ? "من غير نور للكلمة: الآية كلها بتبان"
                : WordTimings.has(Prefs.reciter(this)) ? ReciteStyle.LIGHT_NOTES[light - 1]
                : "نور الكلمة مع عبد الباسط والحصري والمنشاوي بس. مع "
                        + Reciters.current(this).name + " الآية كلها بتنوّر");
        styleCards[style].post(() -> reveal((View) styleCards[style].getParent()));
        lights[light].post(() -> reveal(lights[light]));
    }

    /** يخلّي المختار باين في نص الشريط. */
    private static void reveal(View card) {
        HorizontalScrollView s = (HorizontalScrollView) card.getParent().getParent();
        s.smoothScrollTo(card.getLeft() + s.getPaddingLeft()
                - (s.getWidth() - card.getWidth()) / 2, 0);
    }

    private void showStyle(ReciteStyle look) {
        stopStage();
        screen = new ReciteScreen(this, look);
        Quran.Sura sura = Quran.suras(this).get(SURA - 1);
        screen.title.setText("سورة " + sura.name);
        screen.sub.setText(sura.type + " · " + Ui.arabicDigits(sura.ayas) + " آية");
        screen.who.setText(Reciters.ALL[0].name);
        screen.play.setImageResource(R.drawable.ic_pause);
        screen.fontSize(Prefs.quranFontSize(this));
        start = new int[ayas.size() + 1];
        end = new int[ayas.size() + 1];
        CharSequence text = ReciteText.compose(ayas, SURA, look.focus, start, end,
                screen.body.mark);
        screen.body.setText(text);
        follow = new ReciteFollow(screen, SURA, sura.name);
        follow.text(text, start, end, ayas.size());
        follow.timings(timings, 0);
        screen.stage.source(this::tick);
        last = 0;
        preview.show(screen);
        preview.post(() -> goTo(false));
    }

    /** الشكل العادي: صورة ثابتة من الشاشة القديمة نفسها. */
    private void showClassic() {
        stopStage();
        screen = null;
        follow = null;
        View v = LayoutInflater.from(this).inflate(R.layout.activity_sura, preview, false);
        Quran.Sura sura = Quran.suras(this).get(SURA - 1);
        TextView title = v.findViewById(R.id.suraName);
        title.setText("سورة " + sura.name);
        Ui.applyNaskh(title, true);
        ((TextView) v.findViewById(R.id.suraMeta)).setText(
                sura.type + " · " + Ui.arabicDigits(sura.ayas) + " آية");
        TextView body = v.findViewById(R.id.body);
        Ui.applyQuranFont(body);
        body.setTextSize(Prefs.quranFontSize(this));
        SpannableStringBuilder text = new SpannableStringBuilder();
        for (Quran.Aya a : ayas) {
            int from = text.length();
            text.append(a.text).append(Quran.ayaMark(a.number));
            if (a.number == 3) {
                text.setSpan(new BackgroundColorSpan(getColor(R.color.highlight)), from,
                        text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        body.setText(text);
        ((TextView) v.findViewById(R.id.playerSub)).setText("بصوت " + Reciters.ALL[0].name);
        preview.show(v);
    }

    /** الصوت في العرض ساعة بس: الآيات ورا بعض بتوقيتها الحقيقي، وبعد الأخيرة من الأول. */
    private int tick(ReciteNow now, long time) {
        ms += last == 0 ? 0 : Math.min(100, time - last);
        last = time;
        if (ms >= length()) {
            ms = 0;
            ayah = ayah % ayas.size() + 1;
            goTo(true);
        }
        follow.play(ayah, ms, length(), time);
        return ReciteStage.MOVE;
    }

    private int length() {
        WordTimings.Aya times = timings == null ? null : timings.of(ayah);
        return times == null ? 4000 : times.end + BREATH;
    }

    private void goTo(boolean smooth) {
        if (screen == null) return;
        screen.where.setText("الآية " + Ui.arabicDigits(ayah) + " من "
                + Ui.arabicDigits(ayas.size()));
        screen.reveal(start[ayah], end[ayah], smooth);
    }

    /** دوسة على العرض بتكبّره لحد الشاشة كلها، ودوسة تانية ترجّعه. */
    private void grow(boolean on) {
        big = on;
        for (View v : around) v.setVisibility(on ? View.GONE : View.VISIBLE);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (big) grow(false);
        else super.onBackPressed();
    }

    private void save() {
        Prefs.setRecite(this, style, light);
        Configuration c = getResources().getConfiguration();
        boolean shows = style == ReciteStyle.CLASSIC || getIntent().getBooleanExtra(EXTRA_FITS, true)
                && ReciteStyle.fits(c.screenWidthDp, c.screenHeightDp);
        Toast.makeText(this, shows ? "شاشة التلاوة بقت: " + styleName(style)
                        : "اتحفظ، وهيظهر والموبايل واقف والتطبيق مالي الشاشة",
                shows ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
        finish();
    }

    /** صور الأشكال الصغيرة بتترسم على جنب وبتظهر واحدة واحدة. */
    private void drawCards() {
        final ReciteSample.Cards cards = new ReciteSample.Cards(this, ayas, px(52), px(102));
        new Thread(() -> {
            for (int i = 0; i <= ReciteStyle.COUNT; i++) {
                final int id = i;
                final Bitmap b;
                try {
                    b = cards.draw(id);
                } catch (RuntimeException | OutOfMemoryError e) {
                    continue; // الاسم والعرض الكبير كفاية
                }
                runOnUiThread(() -> styleCards[id].setImageBitmap(b));
            }
        }).start();
    }

    private void stopStage() {
        if (screen != null) screen.stage.stop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        last = 0;
        if (screen != null) screen.stage.start();
    }

    @Override
    protected void onPause() {
        stopStage();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        out.putInt("style", style);
        out.putInt("light", light);
        super.onSaveInstanceState(out);
    }

    // ---------- أجزاء الشاشة ----------

    /** الشاشة الحقيقية بحجم الموبايل كله، ومتصغّرة على قد المكان: اللي بيتشاف هو اللي هيطلع. */
    private final class Preview extends FrameLayout {
        private final int fullW, fullH;
        private final Paint hint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Preview() {
            super(ReciteStyleActivity.this);
            hint.setTextAlign(Paint.Align.CENTER);
            hint.setTextSize(Math.min(12 * getResources().getDisplayMetrics().scaledDensity, px(15)));
            hint.setStrokeCap(Paint.Cap.ROUND);
            Configuration c = getResources().getConfiguration();
            fullW = px(c.screenWidthDp);
            fullH = ReciteStyle.fits(c.screenWidthDp, c.screenHeightDp) ? px(c.screenHeightDp)
                    : fullW * 2;
        }

        void show(View v) {
            removeAllViews();
            v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            v.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline o) {
                    o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), px(30));
                }
            });
            v.setClipToOutline(true);
            addView(v, new FrameLayout.LayoutParams(fullW, fullH));
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(fullW, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(fullH, MeasureSpec.EXACTLY));
            }
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            float fit = Math.min((r - l) / (float) fullW, (b - t) / (float) fullH);
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                v.layout(0, 0, fullW, fullH);
                v.setPivotX(0);
                v.setPivotY(0);
                v.setScaleX(fit);
                v.setScaleY(fit);
                v.setTranslationX((r - l - fullW * fit) / 2);
                v.setTranslationY((b - t - fullH * fit) / 2);
            }
        }

        /** علامة التكبير جنب العرض مش فوقه، ولو العرض مالي المكان مالهاش لازمة. */
        @Override
        protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            if (big || getChildCount() == 0) return;
            float r = px(17), x = getChildAt(0).getTranslationX() - px(14) - r;
            float y = getHeight() - r - px(24), a = r * 0.42f, b = r * 0.12f, k = r * 0.32f;
            if (x < r + px(4)) return;
            hint.setStyle(Paint.Style.FILL);
            hint.setColor(CARD);
            c.drawCircle(x, y, r, hint);
            hint.setStyle(Paint.Style.STROKE);
            hint.setStrokeWidth(px(2));
            hint.setColor(GOLD);
            c.drawLine(x + b, y - b, x + a, y - a, hint);
            c.drawLine(x + a - k, y - a, x + a, y - a, hint);
            c.drawLine(x + a, y - a, x + a, y - a + k, hint);
            c.drawLine(x - b, y + b, x - a, y + a, hint);
            c.drawLine(x - a + k, y + a, x - a, y + a, hint);
            c.drawLine(x - a, y + a, x - a, y + a - k, hint);
            hint.setStyle(Paint.Style.FILL);
            hint.setColor(SOFT);
            c.drawText("كبّر", x, y + r + px(17), hint);
        }

        /** العرض للفرجة: اللمسة كلها للتكبير. */
        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            return true;
        }
    }

    private GradientDrawable ring(boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(12));
        g.setColor(CARD);
        g.setStroke(px(2), on ? GOLD : 0);
        return g;
    }

    private HorizontalScrollView strip(LinearLayout inside) {
        HorizontalScrollView s = new HorizontalScrollView(this);
        s.setHorizontalScrollBarEnabled(false);
        s.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        s.setClipToPadding(false);
        s.setPadding(px(12), 0, px(12), 0);
        s.addView(inside);
        return s;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }

    private TextView text(String s, float sp, int color, Typeface face) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (face != null) {
            t.setTypeface(face);
            // الأميري سطوره واسعة، والمكان ده للعرض
            t.setIncludeFontPadding(false);
        }
        return t;
    }

    /** المقاس بالبكسل (أو −1 و−2)، والهوامش بالـ dp. */
    private LinearLayout.LayoutParams margins(int w, int h, int left, int top, int right,
                                              int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.setMargins(px(left), px(top), px(right), px(bottom));
        return lp;
    }

    private int px(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
