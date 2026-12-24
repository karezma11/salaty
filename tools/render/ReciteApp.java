package com.salah.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.MediaPlayer;
import android.view.View;

/**
 * بيرسم شاشة التلاوة وشاشة الاختيار كاملين على الكمبيوتر (من غير محاكي) ويحفظهم PNG:
 *   bash tools/render/check.sh build/render/app
 *   bash tools/render/run.sh build/render/app tools/render/ReciteApp.java -- C:/tmp/x_ 1080 2260 3 1 sura:9:11:18:10:9000
 * بعد أول الملف: العرض والطول والكثافة وحجم خط النظام، وبعدهم أي عدد من:
 * classic | invite | pick:الشكل:النور | sura:الشكل:النور:السورة:الآية:الوقت بالمللي[:حجم الخط[:القارئ]] (الآية 0 = واقفة).
 */
public final class ReciteApp {
    static int at, length;
    static final class Fake extends MediaPlayer {
        @Override public boolean isPlaying() { return true; }
        @Override public int getCurrentPosition() { return at; }
        @Override public int getDuration() { return length; }
        @Override public void pause() { }
        @Override public void stop() { }
        @Override public void release() { }
    }

    public static void main(String[] a) throws Exception {
        int w = Integer.parseInt(a[1]), h = Integer.parseInt(a[2]);
        float density = Float.parseFloat(a[3]), scale = Float.parseFloat(a[4]);
        for (int i = 5; i < a.length; i++) {
            try {
                job(a[0], w, h, density, scale, a[i].split(":"));
            } catch (Throwable t) {
                System.out.println("FAILED " + a[i]);
                t.printStackTrace(System.out);
            }
            for (String e : Real.errors) System.out.println("ERR " + e);
        }
    }

    static void job(String out, int w, int h, float density, float scale, String[] j) throws Exception {
        Context c = Real.context(w, h, density, scale, "ar-EG", false);
        fonts(c);
        Prefs.setSeenWelcome(c, true);
        if (!j[0].equals("invite")) Prefs.setSeenRecite(c);
        Class<? extends Activity> type = SuraActivity.class;
        int sura = 93, ayah = 0, ms = 0;
        Prefs.setRecite(c, 0, 0);
        Prefs.setQuranFontSize(c, 24);
        if (j[0].equals("pick")) type = ReciteStyleActivity.class;
        if (j[0].equals("pick") || j[0].equals("sura")) Prefs.setRecite(c, Integer.parseInt(j[1]), Integer.parseInt(j[2]));
        if (j[0].equals("sura")) {
            sura = Integer.parseInt(j[3]);
            ayah = Integer.parseInt(j[4]);
            ms = Integer.parseInt(j[5]);
            if (j.length > 6) Prefs.setQuranFontSize(c, Integer.parseInt(j[6]));
            Prefs.setReciter(c, j.length > 7 ? j[7] : "basit");
        }
        set("player", null); set("sura", 0); set("ayah", 0);
        if (ayah > 0) {
            java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            set("player", ((sun.misc.Unsafe) f.get(null)).allocateInstance(Fake.class));
            set("sura", sura); set("ayah", ayah); set("lastAyah", Quran.suras(c).get(sura - 1).ayas); set("app", c);
            WordTimings t = WordTimings.load(c, Prefs.reciter(c), sura);
            WordTimings.Aya times = t == null ? null : t.of(ayah);
            length = times == null ? 6000 : times.end + 300;
            at = ms;
        }
        Activity act = Real.activity(type, new Intent().putExtra("sura", sura).putExtra("aya", ayah));
        View root = act.getWindow().getDecorView();
        Real.show(root, w, h);
        // the PC engine drops what was posted before attach: a phone runs it
        if (type == ReciteStyleActivity.class) {
            java.lang.reflect.Method m = type.getDeclaredMethod("choose", int.class, int.class);
            m.setAccessible(true);
            int id = Integer.parseInt(j[1]);
            m.invoke(act, id == 1 ? 2 : 1, 1);
            Real.advance(50);
            m.invoke(act, j.length > 3 ? Integer.parseInt(j[3]) : Math.max(1, id), Integer.parseInt(j[2]));
        }
        for (int i = 0; i < (j[0].equals("pick") ? 30 : 12); i++) {
            Real.settle(i < 8 ? 250 : 20);
            Real.bitmap(root, w, h);
            Real.advance(100);
        }
        String file = out + String.join("_", j) + ".png";
        Real.screenshot(root, file);
    }

    static void set(String name, Object v) throws Exception {
        java.lang.reflect.Field f = RecitationPlayer.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(null, v);
    }

    static void fonts(Context c) throws Exception {
        Object[][] f = {{"quran", R.font.amiri_quran}, {"naskh", R.font.amiri_regular}, {"bold", R.font.amiri_bold}, {"loaded", null}};
        for (Object[] x : f) {
            java.lang.reflect.Field k = Ui.class.getDeclaredField((String) x[0]);
            k.setAccessible(true);
            k.set(null, x[1] == null ? (Object) true : c.getResources().getFont((Integer) x[1]));
        }
    }
}
