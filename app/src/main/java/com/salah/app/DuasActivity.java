package com.salah.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * أدعية رمضان: من السنة (نصها وصوتها من الأذكار اللي جوه التطبيق)، ومن القرآن (نص المصحف،
 * والضغط يفتح السورة على الآية ويشغّل التلاوة).
 */
public class DuasActivity extends RamadanScreen {

    /** {المناسبة، رقم الباب في الأذكار، رقم الذكر} */
    private static final Object[][] SUNNA = {
            {"رؤية الهلال", 68, 195},
            {"عند الإفطار", 69, 196},
            {"لمن فطّرك", 74, 204},
            {"لو حد سابّك وانت صايم", 76, 206},
            {"قنوت الوتر", 33, 136},
            {"بعد الوتر", 34, 139},
    };

    /** {رقم السورة، رقم الآية} */
    private static final int[][] QURAN = {
            {2, 201}, {3, 8}, {2, 127}, {25, 74}, {14, 40}, {23, 118},
    };

    private static final String QADR = "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي";

    private final List<TextView> values = new ArrayList<>();
    private final List<Dhikr.Item> items = new ArrayList<>();
    private final List<String> names = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setup("أدعية رمضان", "من السنة ومن القرآن");

        for (Object[] s : SUNNA) {
            for (Dhikr.Item it : Dhikr.items(this, (Integer) s[1])) {
                if (it.id == (Integer) s[2]) {
                    items.add(it);
                    names.add((String) s[0]);
                }
            }
        }

        row("شغّل أدعية السنة ورا بعض", Ui.arabicDigits(items.size()) + " أدعية بالصوت",
                v -> playFrom(0));
        row(QADR, "ليلة القدر · رواه الترمذي", null);
        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            View row = row(items.get(i).text, "", v -> {
                if (idOf(index).equals(Audio.currentId())) Audio.stop();
                else playFrom(index);
            });
            values.add(row.findViewById(R.id.value));
        }
        for (int[] q : QURAN) {
            for (Quran.Aya a : Quran.ayas(this, q[0])) {
                if (a.number != q[1]) continue;
                final int sura = q[0], aya = q[1];
                String name = Quran.suras(this).get(sura - 1).name;
                View row = row(a.text,
                        "سورة " + name + " · الآية " + Ui.arabicDigits(aya) + " · اضغط تسمعها",
                        v -> startActivity(new Intent(this, SuraActivity.class)
                                .putExtra(SuraActivity.EXTRA_SURA, sura)
                                .putExtra(SuraActivity.EXTRA_AYA, aya)
                                .putExtra(SuraActivity.EXTRA_PLAY, true)));
                Ui.applyQuranFont(row.findViewById(R.id.label));
            }
        }
        refresh();
    }

    private String idOf(int index) {
        return "dua-" + items.get(index).id;
    }

    private void playFrom(int start) {
        List<String> assets = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        for (int i = start; i < items.size(); i++) {
            assets.add(Dhikr.asset(items.get(i)));
            ids.add(idOf(i));
            titles.add(names.get(i));
        }
        if (!Audio.playQueue(this, assets, ids, titles, "أدعية رمضان")) {
            Toast.makeText(this, "تعذّر تشغيل الدعاء", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void refresh() {
        String playing = Audio.currentId();
        for (int i = 0; i < values.size(); i++) {
            values.get(i).setText(names.get(i) + " · "
                    + (idOf(i).equals(playing) ? "جاري التشغيل ■" : "استمع ▶"));
        }
    }
}
