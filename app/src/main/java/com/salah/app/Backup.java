package com.salah.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;

/** نسخ احتياطي للإعدادات والعلامات وسجل الصلوات. */
public final class Backup {

    private Backup() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("salah", Context.MODE_PRIVATE);
    }

    /** ملف الإعدادات (Prefs): لحد 3.24 ماكانش بيتحفظ في النسخة مع إن الزرار بيقول «إعداداتك». */
    private static SharedPreferences settings(Context c) {
        return c.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE);
    }

    /** حاجات تخص الموبايل ده واللحظة دي، مش بيانات المستخدم. */
    private static boolean skip(String key) {
        return key.startsWith("guard_") || key.equals("adhan_log") || key.equals("saved_filter")
                || key.equals("seen_welcome")
                // حالة منبّه الفجر وهو شغّال، وآخر تسجيل: مؤقتين
                || key.equals("wake_now") || key.equals("wake_snooze") || key.equals("wake_asked")
                || key.equals("logged_at");
    }

    /** النوع بيتكتب مع القيمة: من غيره long صغير بيرجع int والتطبيق يقع وهو بيقراه. */
    static JSONObject typed(Object v) throws org.json.JSONException {
        JSONObject o = new JSONObject();
        String t = v instanceof Boolean ? "b" : v instanceof Integer ? "i"
                : v instanceof Long ? "l" : v instanceof Float ? "f"
                : v instanceof String ? "s" : null;
        return t == null ? null : o.put("t", t).put("v", String.valueOf(v));
    }

    private static boolean putTyped(SharedPreferences.Editor e, String k, JSONObject o) {
        String v = o.optString("v");
        try {
            switch (o.optString("t")) {
                case "b": e.putBoolean(k, Boolean.parseBoolean(v)); return true;
                case "i": e.putInt(k, Integer.parseInt(v)); return true;
                case "l": e.putLong(k, Long.parseLong(v)); return true;
                case "f": e.putFloat(k, Float.parseFloat(v)); return true;
                case "s": e.putString(k, v); return true;
                default: return false;
            }
        } catch (NumberFormatException bad) {
            return false;
        }
    }

    /** يكتب كل الإعدادات في ملف JSON ويرجّع مكانه. */
    public static File export(Context c) throws Exception {
        JSONObject prefs = new JSONObject();
        for (Map.Entry<String, ?> e : settings(c).getAll().entrySet()) {
            JSONObject v = skip(e.getKey()) ? null : typed(e.getValue());
            if (v != null) prefs.put(e.getKey(), v);
        }
        JSONObject root = new JSONObject();
        for (Map.Entry<String, ?> e : sp(c).getAll().entrySet()) {
            if (skip(e.getKey())) continue;
            Object v = e.getValue();
            if (v instanceof Set) {
                root.put(e.getKey(), new org.json.JSONArray((Set<?>) v));
            } else {
                root.put(e.getKey(), v);
            }
        }
        JSONObject out = new JSONObject();
        out.put("app", "salaty");
        out.put("version", 1);
        out.put("saved", System.currentTimeMillis());
        out.put("data", root);
        out.put("prefs", prefs);

        File dir = new File(c.getCacheDir(), "share");
        dir.mkdirs();
        File f = new File(dir, "salaty-backup.json");
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(out.toString(2).getBytes("UTF-8"));
        }
        return f;
    }

    /** يقرأ ملف نسخة احتياطية ويطبّقه. يرجّع عدد القيم المستوردة. */
    public static int restore(Context c, InputStream in) throws Exception {
        // البايتات كلها الأول: التحويل كل ٨ كيلو كان بيكسر حرف عربي لو جه على الحد
        java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) all.write(buf, 0, n);
        JSONObject out = new JSONObject(all.toString("UTF-8"));
        if (!"salaty".equals(out.optString("app"))) {
            throw new IllegalArgumentException("الملف ده مش نسخة احتياطية من صلاتي");
        }
        JSONObject data = out.getJSONObject("data");
        SharedPreferences.Editor e = sp(c).edit();
        int count = 0;
        java.util.Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            if (skip(k)) continue;
            Object v = data.get(k);
            if (v instanceof org.json.JSONArray) {
                org.json.JSONArray arr = (org.json.JSONArray) v;
                java.util.Set<String> set = new java.util.HashSet<>();
                for (int i = 0; i < arr.length(); i++) set.add(arr.getString(i));
                e.putStringSet(k, set);
            } else if (v instanceof Boolean) {
                e.putBoolean(k, (Boolean) v);
            } else if (v instanceof Integer) {
                e.putInt(k, (Integer) v);
            } else if (v instanceof Long) {
                e.putLong(k, (Long) v);
            } else if (v instanceof Double) {
                e.putFloat(k, ((Double) v).floatValue());
            } else {
                e.putString(k, String.valueOf(v));
            }
            count++;
        }
        e.apply();
        // النسخ القديمة مافيهاش الجزء ده
        JSONObject prefs = out.optJSONObject("prefs");
        if (prefs != null) {
            SharedPreferences.Editor p = settings(c).edit();
            java.util.Iterator<String> names = prefs.keys();
            while (names.hasNext()) {
                String k = names.next();
                JSONObject v = prefs.optJSONObject(k);
                if (!skip(k) && v != null && putTyped(p, k, v)) count++;
            }
            p.apply();
        }
        return count;
    }
}
