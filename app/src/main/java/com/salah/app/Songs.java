package com.salah.app;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * أغاني وأناشيد رمضان: ملفات المستخدم (بتتنسخ جوه التطبيق مرة واحدة)، واللي مرفوعة في
 * فولدر songs في مستودع التطبيق على GitHub وبتتحمّل بضغطة.
 */
final class Songs {

    private static final String BASE =
            "https://raw.githubusercontent.com/karezma11/salaty/main/songs/";

    private Songs() {
    }

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "songs");
        d.mkdirs();
        return d;
    }

    static List<File> all(Context c) {
        List<File> out = new ArrayList<>();
        File[] files = dir(c).listFiles();
        if (files != null) {
            Arrays.sort(files);
            for (File f : files) {
                if (f.isFile() && !f.getName().endsWith(".part")) out.add(f);
            }
        }
        return out;
    }

    /** اسم الأغنية من اسم الملف من غير الامتداد. */
    static String title(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    /** اسم ملف آمن: من غير مسارات ولا رموز ممنوعة، ومش طويل. */
    static String safeName(String name) {
        String s = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim();
        while (s.startsWith(".")) s = s.substring(1).trim();
        if (s.endsWith(".part")) s = s.substring(0, s.length() - 5);
        if (s.length() > 80) {
            int dot = s.lastIndexOf('.');
            String ext = dot > 0 && s.length() - dot <= 6 ? s.substring(dot) : "";
            s = s.substring(0, 80 - ext.length()) + ext;
        }
        return s.isEmpty() ? "أغنية" : s;
    }

    /** ينسخ ملف اختاره المستخدم. يرجّع false لو فشل. */
    static boolean add(Context c, Uri uri) {
        String name = null;
        try (Cursor cur = c.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) name = cur.getString(0);
        } catch (RuntimeException ignored) {
        }
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            return in != null && save(in, new File(dir(c), safeName(name)));
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private static boolean save(InputStream in, File target) {
        File part = new File(target.getPath() + ".part");
        try (OutputStream out = new FileOutputStream(part)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } catch (IOException e) {
            part.delete();
            return false;
        }
        if (part.length() > 0 && part.renameTo(target)) return true;
        part.delete();
        return false;
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(20000);
        h.setReadTimeout(60000);
        if (h.getResponseCode() != 200) {
            h.disconnect();
            throw new IOException("HTTP " + h.getResponseCode());
        }
        return h;
    }

    /**
     * يحمّل اللي ناقص من القايمة على GitHub (سطر لكل أغنية: اسم_الملف|العنوان).
     * يرجّع {المتاح، اللي اتحمّل دلوقتي، اللي فشل}، أو null لو القايمة نفسها ماوصلتش.
     * بيتنادى من خيط جانبي.
     */
    static int[] download(Context c) {
        List<String[]> wanted = new ArrayList<>();
        try {
            HttpURLConnection h = open(BASE + "list.txt");
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(h.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    String[] p = line.split("\\|", 2);
                    String file = p[0].trim();
                    if (file.contains("/") || file.contains("..")) continue;
                    int dot = file.lastIndexOf('.');
                    String ext = dot > 0 ? file.substring(dot) : ".mp3";
                    wanted.add(new String[]{file,
                            safeName((p.length > 1 ? p[1].trim() : title(file)) + ext)});
                }
            }
        } catch (IOException e) {
            return null;
        }
        int got = 0, failed = 0;
        for (String[] w : wanted) {
            File target = new File(dir(c), w[1]);
            if (target.exists()) continue;
            try {
                HttpURLConnection h = open(BASE + URLEncoder.encode(w[0], "UTF-8").replace("+", "%20"));
                try (InputStream in = h.getInputStream()) {
                    if (save(in, target)) got++;
                    else failed++;
                }
            } catch (IOException e) {
                failed++;
            }
        }
        return new int[]{wanted.size(), got, failed};
    }
}
