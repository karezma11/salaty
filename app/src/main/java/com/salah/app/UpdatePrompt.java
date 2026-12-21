package com.salah.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

/**
 * لما التطبيق يتفتح: لو فيه نسخة أحدث على GitHub بيعرض تنزيلها، ولو اتنزّلت بيعرض
 * تثبيتها. من غير نت مابيظهرش حاجة. «بعدين» بتسكّته يوم.
 */
final class UpdatePrompt {

    private static final long CHECK_EVERY = 60 * 60 * 1000L;
    private static final long SNOOZE = 24 * 60 * 60 * 1000L;

    /** مرة واحدة لكل تشغيل للتطبيق، عشان مايزنّش. */
    private static boolean shown;
    private static boolean checking;

    private UpdatePrompt() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("update_check", Context.MODE_PRIVATE);
    }

    static void onOpen(Activity a) {
        Context app = a.getApplicationContext();
        int state = Updater.state(app);
        if (state == Updater.DOWNLOADING) {
            Updater.refresh(app);
            return;
        }
        if (state == Updater.READY
                && Updater.isNewer(Updater.version(app), Updater.installedVersion(app))) {
            offerInstall(a);
            return;
        }
        if (shown) return;
        if (System.currentTimeMillis() - sp(app).getLong("at", 0) < CHECK_EVERY) {
            offer(a, cached(app));
            return;
        }
        if (checking) return;
        checking = true;
        new Thread(() -> {
            Updater.Release found = null;
            try {
                found = Updater.fetchLatest();
                remember(app, found);
            } catch (Exception ignored) {
                // مفيش نت: ولا حاجة
            }
            Updater.Release r = found;
            a.runOnUiThread(() -> {
                checking = false;
                offer(a, r);
            });
        }).start();
    }

    private static void remember(Context c, Updater.Release r) {
        sp(c).edit()
                .putLong("at", System.currentTimeMillis())
                .putString("version", r.version)
                .putString("url", r.url)
                .putString("digest", r.digest)
                .putString("notes", r.notes)
                .putLong("size", r.size)
                .apply();
    }

    private static Updater.Release cached(Context c) {
        Updater.Release r = new Updater.Release();
        r.version = sp(c).getString("version", "");
        r.url = sp(c).getString("url", null);
        r.digest = sp(c).getString("digest", "");
        r.notes = sp(c).getString("notes", "");
        r.size = sp(c).getLong("size", 0);
        return r;
    }

    private static boolean gone(Activity a) {
        return a.isFinishing() || a.isDestroyed();
    }

    private static void offer(Activity a, Updater.Release r) {
        if (shown || r == null || r.url == null || gone(a)) return;
        if (!Updater.isNewer(r.version, Updater.installedVersion(a))) return;
        if (Updater.state(a) == Updater.DOWNLOADING || Updater.isDebugSigned(a)) return;
        SharedPreferences sp = sp(a);
        if (r.version.equals(sp.getString("snoozed", ""))
                && System.currentTimeMillis() < sp.getLong("snoozedUntil", 0)) {
            return;
        }
        shown = true;
        StringBuilder msg = new StringBuilder();
        if (r.size > 0) {
            msg.append("حجم الملف: ").append(Ui.arabicDigits(r.size / 1048576)).append(" ميجا");
        }
        if (!r.notes.isEmpty()) msg.append("\n\n").append(r.notes);
        new AlertDialog.Builder(a)
                .setTitle("فيه تحديث جديد: " + r.version)
                .setMessage(msg.toString().trim())
                .setPositiveButton("نزّله", (d, w) -> start(a, r, false))
                .setNeutralButton("على الواي فاي بس", (d, w) -> start(a, r, true))
                .setNegativeButton("بعدين", (d, w) -> sp.edit()
                        .putString("snoozed", r.version)
                        .putLong("snoozedUntil", System.currentTimeMillis() + SNOOZE)
                        .apply())
                .show();
    }

    private static void start(Activity a, Updater.Release r, boolean wifiOnly) {
        try {
            Updater.download(a, r, wifiOnly);
            Toast.makeText(a, "بدأ التنزيل — تابعه في الإشعارات", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(a, "تعذّر بدء التنزيل", Toast.LENGTH_SHORT).show();
        }
    }

    private static boolean offeredInstall;

    private static void offerInstall(Activity a) {
        if (offeredInstall || gone(a)) return;
        java.io.File f = Updater.file(a);
        if (f == null || !f.exists()) return;
        offeredInstall = true;
        new AlertDialog.Builder(a)
                .setTitle("تحديث " + Updater.version(a) + " جاهز")
                .setMessage("إعداداتك وعلاماتك وسجل صلواتك هيفضلوا زي ما هما.")
                .setPositiveButton("ثبّته", (d, w) -> install(a, f))
                .setNegativeButton("بعدين", null)
                .show();
    }

    private static void install(Activity a, java.io.File f) {
        try {
            if (Updater.needsInstallPermission(a)) {
                Toast.makeText(a, "فعّل «السماح من هذا المصدر» وبعدين ارجع للتطبيق",
                        Toast.LENGTH_LONG).show();
                offeredInstall = false;
                Intent permission = Updater.installPermissionIntent(a);
                a.startActivity(permission);
                return;
            }
            a.startActivity(Updater.installIntent(a, f));
        } catch (Exception e) {
            Toast.makeText(a, "تعذّر فتح المثبّت — جرّب من الإعدادات", Toast.LENGTH_LONG).show();
        }
    }
}
