package com.salah.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;

/** السبحة: الشاشة كلها زرار، والحبّات بتتحرّك مع كل عدّة، والعدد بيتحفظ. */
public class TasbihActivity extends BaseActivity {

    private static final int GOLD = 0xFFF3D27A;
    private static final int SOFT = 0xFFD0E2D8;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable save = this::saveNow;
    private Tasbih store;
    private int unsaved;
    private float d;

    private BeadsView beads;
    private LinearLayout middle;
    private TextView phrase, number, goal, totals;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        d = getResources().getDisplayMetrics().density;
        store = new Tasbih(this);
        AdhkarSessionActivity.scene(this, BeadsArt.TOP, BeadsArt.BOTTOM);
        keepScreenOn(true);

        // الحبّات ورا كل حاجة وبتاخد اللمس من الشاشة كلها؛ الكلام فوقها مابياخدش لمس غير الأزرار
        FrameLayout root = new FrameLayout(this);
        beads = new BeadsView(this);
        root.addView(beads);
        root.addView(column());
        setContentView(root);
        beads.jump(store.count());
        render();
    }

    private View column() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout top = new LinearLayout(this);
        top.setPadding(px(16), px(12), px(16), 0);
        TextView change = AdhkarSessionActivity.pill(this, "تغيير الذكر", false);
        change.setMinHeight(px(48));
        change.setOnClickListener(v -> pick());
        TextView more = AdhkarSessionActivity.pill(this, "المزيد", false);
        more.setMinHeight(px(48));
        more.setOnClickListener(v -> menu());
        top.addView(change);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        top.addView(more);
        col.addView(top);

        middle = new LinearLayout(this);
        middle.setOrientation(LinearLayout.VERTICAL);
        middle.setGravity(Gravity.CENTER);
        middle.setPadding(px(20), 0, px(20), 0);
        phrase = text(0xFFFFFFFF);
        phrase.setMaxLines(4);
        phrase.setTypeface(AdhkarSessionActivity.bold(this));
        number = text(0xFFFFFFFF);
        number.setIncludeFontPadding(false);
        number.setMaxLines(1);
        number.setTypeface(AdhkarSessionActivity.bold(this));
        goal = text(GOLD);
        goal.setTextSize(15);
        middle.addView(phrase);
        middle.addView(number);
        middle.addView(goal);
        middle.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> v.post(this::sizeNumber));
        col.addView(middle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // مكان الحبّات؛ في الشاشة المقسومة بنسيب مكان للعدد على الأقل
        android.content.res.Configuration cfg = getResources().getConfiguration();
        View place = new View(this);
        place.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> beads.place(b));
        col.addView(place, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                px(Math.min(BeadsArt.height(cfg.screenWidthDp), cfg.screenHeightDp * 0.3f))));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(px(16), px(6), px(16), px(18));
        totals = text(SOFT);
        totals.setTextSize(15);
        totals.setGravity(Gravity.CENTER_VERTICAL);
        totals.setLineSpacing(0, 1.15f);
        TextView undo = AdhkarSessionActivity.pill(this, "رجّع واحدة", false);
        undo.setOnClickListener(v -> {
            Haptics.tick(this);
            undo();
        });
        bottom.addView(totals, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bottom.addView(undo);
        col.addView(bottom);
        return col;
    }

    private TextView text(int color) {
        TextView t = new TextView(this);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private int px(float dp) {
        return Math.round(dp * d);
    }

    /** العدد بياخد المكان الفاضي بين الذكر والهدف: كبير على الشاشة الطويلة ومظبوط على الصغيرة. */
    private void sizeNumber() {
        float room = middle.getHeight() - phrase.getHeight() - goal.getHeight();
        float wide = (middle.getWidth() - px(40)) / (0.62f * Math.max(2, number.length()));
        float size = Math.max(px(40), Math.min(px(120), Math.min(room / 1.8f, wide)));
        if (Math.abs(size - number.getTextSize()) > 1) {
            number.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        }
    }

    // ---------- العدّ ----------

    private void count() {
        if (store.tap()) Haptics.strong(this);
        else Haptics.tick(this);
        counted();
    }

    private void undo() {
        if (store.undo()) counted();
    }

    private void counted() {
        beads.slide(store.count());
        render();
        handler.removeCallbacks(save);
        if (++unsaved >= 10) saveNow();
        else handler.postDelayed(save, 1500);
    }

    private void saveNow() {
        unsaved = 0;
        store.save();
    }

    private void render() {
        String p = store.phrase();
        if (!p.contentEquals(phrase.getText())) {
            phrase.setText(p);
            phrase.setTextSize(p.length() > 60 ? 21 : p.length() > 24 ? 25 : 34);
        }
        int digits = number.length();
        number.setText(Ui.arabicDigits(store.count()));
        if (number.length() != digits) sizeNumber();
        goal.setText(Tasbih.goal(store.count(), store.target()));
        totals.setText("النهارده " + Ui.arabicDigits(store.today())
                + "\nآخر ٧ أيام " + Ui.arabicDigits(store.week()));
        beads.setContentDescription("سبّح. العدد " + Ui.arabicDigits(store.count()));
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (!volume(code)) return super.onKeyDown(code, e);
        // الضغطة الطويلة بتتكرر لوحدها، فبنعدّ أول واحدة بس
        if (e.getRepeatCount() == 0) count();
        return true;
    }

    @Override
    public boolean onKeyUp(int code, KeyEvent e) {
        return volume(code) || super.onKeyUp(code, e);
    }

    private boolean volume(int code) {
        return (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN)
                && store.volumeKeys();
    }

    @Override
    protected void onResume() {
        super.onResume();
        store.checkDay();
        render();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(save);
        saveNow();
        super.onPause();
    }

    // ---------- القوايم ----------

    private void changed() {
        beads.jump(store.count());
        render();
    }

    private void pick() {
        List<String[]> all = store.all();
        String[] names = new String[all.size() + 1];
        for (int i = 0; i < all.size(); i++) names[i] = all.get(i)[1];
        names[all.size()] = "+ ضيف ذكر من عندك";
        new AlertDialog.Builder(this)
                .setTitle("اختر الذكر")
                .setItems(names, (x, w) -> {
                    if (w == all.size()) {
                        ask("ضيف ذكر", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE,
                                Tasbih.MAX_PHRASE, store::add);
                    } else {
                        store.choose(all.get(w)[0]);
                        changed();
                    }
                })
                .show();
    }

    private void menu() {
        List<String> names = new ArrayList<>();
        List<Runnable> run = new ArrayList<>();
        int target = store.target();
        names.add("الهدف: " + (target > 0 ? Ui.arabicDigits(target) : "من غير هدف"));
        run.add(this::pickTarget);
        boolean on = store.volumeKeys();
        names.add("العدّ بزراير الصوت: " + (on ? "مفعّل" : "مقفول"));
        run.add(() -> {
            store.setVolumeKeys(!on);
            Toast.makeText(this, on ? "زراير الصوت رجعت للصوت"
                    : "كل ضغطة على زراير الصوت بعدّة", Toast.LENGTH_SHORT).show();
        });
        names.add("مجموع كل ذكر");
        run.add(this::showTotals);
        if (!store.mine().isEmpty()) {
            names.add("امسح ذكر من اللي ضفته");
            run.add(this::pickDelete);
        }
        names.add("صفّر العدد");
        run.add(this::askReset);
        new AlertDialog.Builder(this)
                .setTitle("السبحة")
                .setItems(names.toArray(new String[0]), (x, w) -> run.get(w).run())
                .show();
    }

    private void pickTarget() {
        final int[] values = {33, 99, 100, 0};
        String[] names = {"٣٣", "٩٩", "١٠٠", "من غير هدف", "عدد تاني"};
        new AlertDialog.Builder(this)
                .setTitle("الهدف")
                .setItems(names, (x, w) -> {
                    if (w < values.length) {
                        store.setTarget(values[w]);
                        changed();
                    } else {
                        ask("الهدف كام؟", InputType.TYPE_CLASS_NUMBER, 5, s -> {
                            try {
                                store.setTarget(Integer.parseInt(s.trim()));
                            } catch (NumberFormatException ignored) {
                            }
                        });
                    }
                })
                .show();
    }

    private interface Answer {
        void got(String text);
    }

    private void ask(String title, int type, int max, Answer done) {
        EditText input = new EditText(this);
        input.setInputType(type);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        FrameLayout box = new FrameLayout(this);
        box.setPadding(px(20), px(10), px(20), 0);
        box.addView(input);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("تمام", (x, w) -> {
                    done.got(input.getText().toString());
                    changed();
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void showTotals() {
        StringBuilder sb = new StringBuilder();
        for (String[] p : store.all()) {
            int[] t = store.totals(p[0]);
            if (t[1] == 0) continue;
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(p[1]).append("\nالنهارده ").append(Ui.arabicDigits(t[0]))
                    .append(" · آخر ٧ أيام ").append(Ui.arabicDigits(t[1]));
        }
        new AlertDialog.Builder(this)
                .setTitle("مجموع كل ذكر")
                .setMessage(sb.length() == 0 ? "لسه مفيش عدّ متسجّل." : sb)
                .setPositiveButton("تمام", null)
                .show();
    }

    private void pickDelete() {
        List<String[]> mine = store.mine();
        String[] names = new String[mine.size()];
        for (int i = 0; i < names.length; i++) names[i] = mine.get(i)[1];
        new AlertDialog.Builder(this)
                .setTitle("تمسح أنهي ذكر؟")
                .setItems(names, (x, w) -> new AlertDialog.Builder(this)
                        .setTitle(names[w])
                        .setMessage("الذكر ومجموعه هيتمسحوا.")
                        .setPositiveButton("امسح", (y, z) -> {
                            store.delete(mine.get(w)[0]);
                            changed();
                        })
                        .setNegativeButton("إلغاء", null)
                        .show())
                .show();
    }

    private void askReset() {
        new AlertDialog.Builder(this)
                .setTitle("تصفّر العدد؟")
                .setMessage("العدد اللي قدامك هيرجع صفر. مجموع النهارده هيفضل زي ما هو.")
                .setPositiveButton("صفّر", (x, w) -> {
                    store.reset();
                    changed();
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    // ---------- الحبّات ----------

    /** الشاشة كلها: كل صباع بينزل = عدّة، والحبّات بتلحق العدد. */
    @SuppressLint("ViewConstructor")
    private final class BeadsView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean still = Prefs.lessMotion(TasbihActivity.this);
        private int bottom;
        private int target;
        private double shown;
        private long last;

        BeadsView(Context c) {
            super(c);
            setClickable(true);
            setDefaultFocusHighlightEnabled(false);
        }

        void place(int y) {
            bottom = y;
            invalidate();
        }

        void jump(int count) {
            target = count;
            shown = count;
            invalidate();
        }

        void slide(int count) {
            if (shown == target) last = SystemClock.uptimeMillis();
            target = count;
            if (still) shown = count;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas cv) {
            double gap = target - shown;
            if (Math.abs(gap) < 0.004 || Math.abs(gap) > 4) {
                shown = target;
            } else {
                long now = SystemClock.uptimeMillis();
                shown += gap * (1 - Math.exp((last - now) / 70.0));
                last = now;
                postInvalidateOnAnimation();
            }
            BeadsArt.draw(cv, paint, getWidth(), bottom, shown);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_POINTER_DOWN:
                    count();
                    break;
                case MotionEvent.ACTION_CANCEL:
                    // النظام خد اللمسة (سحبة الرجوع مثلًا)، فماكانتش عدّة
                    for (int i = 0; i < e.getPointerCount(); i++) undo();
                    break;
                default:
            }
            return true;
        }

        /** قارئ الشاشة ولوحة المفاتيح بيعدّوا من هنا. */
        @Override
        public boolean performClick() {
            count();
            return true;
        }
    }
}
