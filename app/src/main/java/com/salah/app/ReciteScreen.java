package com.salah.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.content.res.AppCompatResources;

/**
 * شاشة التلاوة بواحد من الأشكال الـ١٢: العنوان والنص والمشغّل فوق الرسم (ReciteStage).
 * نفس الشاشة دي بالظبط هي اللي بتبان في شاشة الاختيار، بس متصغّرة.
 */
final class ReciteScreen extends FrameLayout {

    /** «آية آية»: الخط أكبر من الاختيار العادي بكده. */
    private static final float FOCUS_SIZE = 1.4f;
    /** أطول كلمة في المصحف بالخط ده حوالي ٥ أضعاف حجمه: لو الخط كبر عن كده بتتكسر على سطرين. */
    private static final float LONGEST_WORD = 5.2f;

    final ReciteStyle style;
    final ReciteStage stage;
    final ReciteText body;
    final ScrollView scroll;
    final LinearLayout column, player;
    final TextView title, sub, who, where;
    final ImageView moon, before, play, after, more;

    private final Head head;
    private final float d;
    private int fontSp;
    private int laidW, laidH;
    /** السورة من غير سطر بسملة فوق أول آية (الفاتحة والتوبة). */
    boolean bare;

    ReciteScreen(Context c, ReciteStyle style) {
        super(c);
        this.style = style;
        d = getResources().getDisplayMetrics().density;
        Typeface bold = Ui.boldTypeface(c);

        title = text(style.title, 25, bold);
        sub = text(style.title, 13, null);
        sub.setAlpha(0.85f);
        sub.setVisibility(style.sub ? VISIBLE : GONE);
        head = new Head(c);
        head.addView(title);
        head.addView(sub);

        body = new ReciteText(c);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setTextDirection(TEXT_DIRECTION_FIRST_STRONG_RTL);
        body.setTextColor(style.ink);
        body.setIncludeFontPadding(false);
        Ui.applyQuranFont(body);
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.addView(body, -1, -2);

        who = text(style.controls, 18, bold);
        who.setEllipsize(TextUtils.TruncateAt.END);
        where = text(style.controls, 14, null);
        LinearLayout names = row();
        names.setGravity(Gravity.TOP); // الاسم والآية على نفس السطر بالظبط (baseline)
        names.addView(who, new LinearLayout.LayoutParams(0, -2, 1));
        names.addView(where);
        ((LinearLayout.LayoutParams) where.getLayoutParams()).setMarginStart(px(10));

        LinearLayout buttons = row();
        moon = button(R.drawable.ic_sleep, "مؤقت النوم");
        before = button(R.drawable.ic_next, "الآية اللي فاتت");
        play = new ImageView(c);
        play.setScaleType(ImageView.ScaleType.CENTER);
        play.setColorFilter(style.buttonIcon);
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        disc.setColor(style.button);
        play.setBackground(new RippleDrawable(
                ColorStateList.valueOf(ReciteArt.fade(style.buttonIcon, 0.25f)), disc, null));
        after = button(R.drawable.ic_next, "الآية الجاية");
        // الجاية ناحية الشمال زي اتجاه القراية
        after.setScaleX(-1);
        more = button(R.drawable.ic_quran, "التلاوة والحفظ وشكل الشاشة");
        for (ImageView b : new ImageView[]{moon, before, play, after, more}) {
            buttons.addView(b, b == play ? new LinearLayout.LayoutParams(px(62), px(62))
                    : new LinearLayout.LayoutParams(0, px(48), 1));
        }

        ReciteBar bar = style.player == ReciteStyle.NAME_BUTTONS ? null : new ReciteBar(c, style);
        player = new LinearLayout(c);
        player.setOrientation(LinearLayout.VERTICAL);
        player.setPadding(px(22), px(8), px(22), px(12));
        // اللمسة بين الأزرار ماتعدّيش للي ورا المشغّل
        player.setClickable(true);
        int barTall = style.player == ReciteStyle.WAVE_NAME_BUTTONS ? 40 : 4;
        switch (style.player) {
            case ReciteStyle.BUTTONS_BAR_NAME:
                add(buttons, 0, -2);
                add(bar, 7, px(barTall));
                add(names, 4, -2);
                break;
            case ReciteStyle.BAR_NAME_BUTTONS:
            case ReciteStyle.WAVE_NAME_BUTTONS:
                add(bar, 0, px(barTall));
                add(names, 6, -2);
                add(buttons, 6, -2);
                break;
            case ReciteStyle.NAME_BUTTONS:
                add(names, 0, -2);
                add(buttons, 10, -2);
                break;
            default:
                add(names, 0, -2);
                add(bar, 8, px(barTall));
                add(buttons, 8, -2);
        }
        FrameLayout foot = new FrameLayout(c);
        FrameLayout.LayoutParams in = new FrameLayout.LayoutParams(-1, -2);
        if (style.panel) {
            GradientDrawable plate = new GradientDrawable();
            plate.setCornerRadius(px(26));
            plate.setColor(0xF20A4A39);
            plate.setStroke(px(1), 0x66D9A93F);
            player.setBackground(plate);
            player.setPadding(px(18), px(12), px(18), px(10));
            in.setMargins(px(14), 0, px(14), px(14));
        }
        foot.addView(player, in);

        stage = new ReciteStage(c, style, body, scroll, foot, bar);
        if (bar != null) bar.now = stage.now;
        column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(head, -1, 0);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        column.addView(foot, -1, -2);
        addView(stage, -1, -1);
        addView(column, -1, -1);
        setLayoutDirection(LAYOUT_DIRECTION_RTL);
        column.setLayoutDirection(LAYOUT_DIRECTION_RTL);
    }

    /** حجم خط المصحف اللي المستخدم اختاره. */
    void fontSize(int sp) {
        fontSp = sp;
        sizeText();
    }

    private void sizeText() {
        float want = fontSp * getResources().getDisplayMetrics().scaledDensity
                * (style.focus ? FOCUS_SIZE : 1);
        // قبل أول قياس: النص بيتجهّز بالحجم ده في الخلفية، فلازم يبقى مظبوط من الأول
        float wide = laidW > 0 ? laidW : getResources().getConfiguration().screenWidthDp * d;
        float room = wide * (1 - 2 * style.side / ReciteArt.W);
        body.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                Math.min(want, room / LONGEST_WORD));
    }

    /** يلفّ للآية: أولها في تلت الشاشة، أو في النص في «آية آية». */
    void reveal(int from, int to, boolean smooth) {
        android.text.Layout l = body.getLayout();
        if (l == null) return;
        int line = l.getLineForOffset(from), view = scroll.getHeight();
        int above = view / 3;
        if (style.focus) {
            // الأطول من الشاشة بتبدأ من فوق
            int tall = l.getLineBottom(l.getLineForOffset(to - 1)) - l.getLineTop(line);
            above = Math.max(view / 8, (view - tall) / 2);
        }
        int y = Math.max(0, l.getLineTop(line) + body.getPaddingTop() - above);
        if (smooth) scroll.smoothScrollTo(0, y);
        else scroll.scrollTo(0, y);
    }

    /** المقاسات كلها بنسبة من عرض الشاشة وطولها زي الرسم، فبتتظبط مع أي موبايل. */
    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        if (w > 0 && h > 0 && (w != laidW || h != laidH)) {
            laidW = w;
            laidH = h;
            float u = w / ReciteArt.W, tall = h / u;
            head.getLayoutParams().height = Math.round(style.topFor(tall) * u);
            ((LinearLayout.LayoutParams) scroll.getLayoutParams()).bottomMargin =
                    Math.round(style.gapFor(tall) * u);
            // «آية آية»: أول آية وآخر آية لازم يعرفوا ييجوا في النص هما كمان
            int above = Math.round((style.focus ? tall * (bare ? 0.25f : 0.18f) : 4) * u);
            int under = Math.round((style.focus ? tall * 0.22f : 20) * u);
            int side = Math.round(style.side * u);
            body.setPadding(side, above, side, under);
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, headSize(25, u));
            sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, headSize(13, u));
            sizeText();
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    /** العنوان قاعد جوه لوحة مرسومة، فالخط الكبير مايطلعش بره حروفها. */
    private float headSize(float size, float u) {
        return Math.min(size * getResources().getDisplayMetrics().scaledDensity, size * 1.15f * u);
    }

    /** مكان العنوان بيتاخد من الرسم: نصه عند titleY، ولو الرسم اتصغّر بيتصغّر معاه. */
    private final class Head extends FrameLayout {
        Head(Context c) {
            super(c);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            float u = getWidth() / ReciteArt.W;
            float shrink = getHeight() / (style.top * u);
            int middle = Math.round((style.titleY * shrink + 12) * u);
            // الخط الكبير محتاج مسافة أكبر بين السطرين، ولو نزل على الكلام الاتنين بيطلعوا لفوق
            int under = Math.round(title.getTextSize() * 1.1f);
            if (sub.getVisibility() == VISIBLE) {
                middle -= Math.max(0, middle + under + sub.getMeasuredHeight() / 2 - getHeight());
            }
            // حروف الأميري أوطى من نص سطره
            center(title, middle - Math.round(4.5f * u));
            center(sub, middle + under);
        }

        private void center(View v, int middle) {
            int x = (getWidth() - v.getMeasuredWidth()) / 2;
            int y = middle - v.getMeasuredHeight() / 2;
            v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
        }
    }

    private TextView text(int color, float sp, Typeface face) {
        TextView t = new TextView(getContext());
        t.setTextColor(color);
        t.setTextSize(sp);
        t.setMaxLines(1);
        if (face != null) t.setTypeface(face);
        t.setLayoutParams(new FrameLayout.LayoutParams(-2, -2));
        return t;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(getContext());
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setLayoutDirection(LAYOUT_DIRECTION_RTL);
        return l;
    }

    private ImageView button(int icon, String what) {
        ImageView b = new ImageView(getContext());
        b.setImageDrawable(AppCompatResources.getDrawable(getContext(), icon));
        b.setScaleType(ImageView.ScaleType.CENTER);
        b.setColorFilter(style.controls);
        b.setContentDescription(what);
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf(ReciteArt.fade(style.controls, 0.25f)), null, null));
        return b;
    }

    private void add(View v, int above, int height) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, height);
        lp.topMargin = px(above);
        player.addView(v, lp);
    }

    private int px(float dp) {
        return Math.round(dp * d);
    }

    /** ألوان شريط الحالة وشريط التنقّل من الشكل نفسه. */
    static void edges(Window w, int top, int bottom, boolean darkTopIcons, boolean darkFootIcons) {
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.getDecorView().setBackgroundColor(top);
        w.setStatusBarColor(top);
        w.setNavigationBarColor(bottom);
        if (android.os.Build.VERSION.SDK_INT >= 28) w.setNavigationBarDividerColor(Color.TRANSPARENT);
        w.getDecorView().setSystemUiVisibility(
                (darkTopIcons ? SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0)
                        | (darkFootIcons ? SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
    }
}
