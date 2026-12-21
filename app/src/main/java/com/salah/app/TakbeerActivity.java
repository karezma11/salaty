package com.salah.app;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** تكبيرات العيد: النص، وزرار تشغيل بيكرر التسجيل لحد ما توقّفه، حتى والشاشة مقفولة. */
public class TakbeerActivity extends RamadanScreen {

    static final String ASSET = "takbeer/eid.mp3";
    private static final String ID = "takbeer";

    private TextView button;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setup("تكبيرات العيد", "بتتكرر لحد ما توقّفها، والشاشة مقفولة كمان");
        float d = getResources().getDisplayMetrics().density;

        TextView text = new TextView(this);
        text.setText("اللهُ أَكْبَرُ اللهُ أَكْبَرُ اللهُ أَكْبَرُ\nلَا إِلَهَ إِلَّا اللهُ\n"
                + "اللهُ أَكْبَرُ اللهُ أَكْبَرُ\nوَلِلَّهِ الْحَمْدُ");
        text.setTextSize(24);
        text.setLineSpacing(10 * d, 1f);
        text.setGravity(Gravity.CENTER);
        text.setTextColor(getColor(R.color.green_900));
        Ui.applyNaskh(text, true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFFFFF);
        bg.setCornerRadius(22 * d);
        bg.setStroke(Math.round(2 * d), 0xFFE2B04A);
        text.setBackground(bg);
        int p = Math.round(20 * d);
        text.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Math.round(16 * d), 0, Math.round(16 * d), Math.round(18 * d));
        list.addView(text, lp);

        button = new TextView(this);
        button.setTextSize(20);
        button.setTextColor(0xFFF3D27A);
        button.setGravity(Gravity.CENTER);
        Ui.applyNaskh(button, true);
        GradientDrawable round = new GradientDrawable();
        round.setColor(0xFF0B5D3B);
        round.setCornerRadius(40 * d);
        button.setBackground(round);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                Math.round(220 * d), Math.round(64 * d));
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        list.addView(button, blp);
        button.setOnClickListener(v -> {
            if (ID.equals(Audio.currentId())) {
                Audio.stop();
            } else if (!Audio.playLoop(this, ASSET, ID, "تكبيرات العيد", "بتتكرر لحد ما توقّفها")) {
                Toast.makeText(this, "تعذّر تشغيل التكبيرات", Toast.LENGTH_SHORT).show();
            }
        });
        refresh();
    }

    @Override
    protected void refresh() {
        if (button == null) return;
        button.setText(ID.equals(Audio.currentId()) ? "■  وقّف التكبيرات" : "▶  شغّل التكبيرات");
    }
}
