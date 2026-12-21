package com.salah.app;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** أغاني رمضان: من ملفات الموبايل أو من GitHub، وبتشتغل ورا بعض والشاشة مقفولة. */
public class SongsActivity extends RamadanScreen {

    private static final int REQ_PICK = 7;

    /** نسخ أو تحميل شغّال (بيكمّل حتى لو الشاشة اتقفلت). */
    private static volatile boolean busy;
    private static SongsActivity visible;

    private List<File> songs = new ArrayList<>();
    private final List<TextView> values = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setup("أغاني رمضان", "ورا بعض، والشاشة مقفولة كمان");
        build();
    }

    private void build() {
        list.removeAllViews();
        values.clear();
        songs = Songs.all(this);

        row("أضف أغاني من موبايلك",
                busy ? "جاري الإضافة…" : "اختار ملف أو أكتر مرة واحدة", v -> pick());
        row("حمّل الأناشيد من GitHub",
                busy ? "جاري التحميل…" : "محتاج نت أول مرة بس", v -> download());
        if (songs.isEmpty()) {
            row("لسه مفيش أغاني", "ضيف من موبايلك وهتلاقيها هنا", null);
            return;
        }
        row("شغّل الكل", Ui.arabicDigits(songs.size()) + " ورا بعض", v -> playFrom(0, false));
        row("ترتيب عشوائي", "كل مرة بترتيب مختلف", v -> playFrom(0, true));
        for (int i = 0; i < songs.size(); i++) {
            final int index = i;
            final File f = songs.get(i);
            View row = row(Songs.title(f.getName()), "", v -> {
                if (idOf(f).equals(Audio.currentId())) Audio.stop();
                else playFrom(index, false);
            });
            row.setOnLongClickListener(v -> {
                confirmDelete(f);
                return true;
            });
            values.add(row.findViewById(R.id.value));
        }
        refresh();
    }

    private static String idOf(File f) {
        return "song-" + f.getName();
    }

    private void playFrom(int start, boolean shuffle) {
        List<File> order = new ArrayList<>();
        for (int i = 0; i < songs.size(); i++) order.add(songs.get((start + i) % songs.size()));
        if (shuffle) Collections.shuffle(order);
        List<String> paths = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        for (File f : order) {
            paths.add(f.getAbsolutePath());
            ids.add(idOf(f));
            titles.add(Songs.title(f.getName()));
        }
        if (!Audio.playQueue(this, paths, ids, titles, "أغاني رمضان")) {
            Toast.makeText(this, "تعذّر تشغيل الملف ده", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDelete(File f) {
        new AlertDialog.Builder(this)
                .setTitle(Songs.title(f.getName()))
                .setMessage("تتمسح من التطبيق؟ الملف الأصلي على موبايلك مش هيتلمس.")
                .setPositiveButton("امسح", (d, w) -> {
                    if (idOf(f).equals(Audio.currentId())) Audio.stop();
                    f.delete();
                    build();
                })
                .setNegativeButton("لأ", null)
                .show();
    }

    private void pick() {
        if (busy) return;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("audio/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (RuntimeException e) {
            Toast.makeText(this, "الموبايل مافيهوش منتقي ملفات", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req != REQ_PICK || result != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                uris.add(data.getClipData().getItemAt(i).getUri());
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        if (uris.isEmpty()) return;
        Context app = getApplicationContext();
        work(() -> {
            int ok = 0;
            for (Uri u : uris) if (Songs.add(app, u)) ok++;
            return ok == uris.size() ? "اتضافت " + Ui.arabicDigits(ok)
                    : "اتضافت " + Ui.arabicDigits(ok) + " من " + Ui.arabicDigits(uris.size());
        });
    }

    private void download() {
        if (busy) return;
        Context app = getApplicationContext();
        work(() -> {
            int[] r = Songs.download(app);
            if (r == null) return "ماقدرناش نوصل لـ GitHub، اتأكد من النت";
            if (r[0] == 0) return "لسه مفيش أناشيد مرفوعة على GitHub";
            if (r[2] > 0) return "ما كملش: " + Ui.arabicDigits(r[2]) + " فشلوا، جرّب تاني";
            return r[1] == 0 ? "كلهم متحمّلين عندك" : "اتحمّلت " + Ui.arabicDigits(r[1]);
        });
    }

    private interface Job {
        String run();
    }

    private void work(Job job) {
        busy = true;
        build();
        Context app = getApplicationContext();
        new Thread(() -> {
            String message = job.run();
            runOnUiThread(() -> {
                busy = false;
                Toast.makeText(app, message, Toast.LENGTH_LONG).show();
                if (visible != null) visible.build();
            });
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = this;
        build();
    }

    @Override
    protected void onPause() {
        visible = null;
        super.onPause();
    }

    @Override
    protected void refresh() {
        String playing = Audio.currentId();
        for (int i = 0; i < values.size() && i < songs.size(); i++) {
            values.get(i).setText(idOf(songs.get(i)).equals(playing)
                    ? "جاري التشغيل ■" : "اضغط تشغّل · ضغطة طويلة تمسح");
        }
    }
}
