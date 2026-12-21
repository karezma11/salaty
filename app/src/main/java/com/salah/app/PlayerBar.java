package com.salah.app;

import android.app.Activity;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** مشغّل صغير ثابت تحت شاشات «رمضان والعيد»: تشغيل/إيقاف، ومؤقت النوم، وإنهاء. */
final class PlayerBar {

    private final LinearLayout bar;
    private final TextView toggle, title, sub;

    private PlayerBar(Activity a) {
        float d = a.getResources().getDisplayMetrics().density;
        bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setBackgroundColor(0xFF07402A);
        int p = Math.round(10 * d);
        bar.setPadding(p, p, p, p);

        toggle = button(a, "⏸", 22, 0xFFE2B04A);
        toggle.setOnClickListener(v -> Audio.toggle());
        bar.addView(toggle);

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(p);
        bar.addView(col, lp);
        title = new TextView(a);
        title.setTextColor(Color.WHITE);
        title.setTextSize(15);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        Ui.applyNaskh(title, true);
        col.addView(title);
        sub = new TextView(a);
        sub.setTextColor(0xFFCFEBDD);
        sub.setTextSize(12);
        sub.setSingleLine(true);
        col.addView(sub);

        TextView sleep = button(a, "مؤقت", 13, 0xFFF3D27A);
        sleep.setOnClickListener(v -> {
            SleepTimer.cycle(false);
            Toast.makeText(a, SleepTimer.isActive()
                            ? "مؤقت النوم: " + SleepTimer.shortLabel() : "اتقفل مؤقت النوم",
                    Toast.LENGTH_SHORT).show();
        });
        bar.addView(sleep);
        TextView stop = button(a, "✕", 18, 0xFFCFEBDD);
        stop.setContentDescription("إنهاء");
        stop.setOnClickListener(v -> Audio.stop());
        bar.addView(stop);
    }

    private static TextView button(Activity a, String text, int size, int color) {
        float d = a.getResources().getDisplayMetrics().density;
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(Math.round(44 * d));
        t.setMinHeight(Math.round(44 * d));
        return t;
    }

    /** يتحط آخر حاجة في root (LinearLayout رأسي). */
    static PlayerBar attach(Activity a, ViewGroup root) {
        PlayerBar b = new PlayerBar(a);
        root.addView(b.bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        b.refresh();
        return b;
    }

    void refresh() {
        bar.setVisibility(Audio.isActive() ? View.VISIBLE : View.GONE);
        if (!Audio.isActive()) return;
        toggle.setText(Audio.isPlaying() ? "⏸" : "▶");
        toggle.setContentDescription(Audio.isPlaying() ? "إيقاف مؤقت" : "تشغيل");
        title.setText(Audio.title());
        sub.setText(Audio.subtitle());
    }
}
