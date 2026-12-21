package com.salah.app;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * تنزيل ملف كبير على أجزاء بأكتر من اتصال مع بعض، وبيكمّل من مكانه لو النت قطع أو
 * التطبيق اتقفل: الأجزاء اللي خلصت متسجّلة في ملف جنبه. من غير أندرويد، عشان يتختبر.
 */
final class SegmentedDownload {

    /** حجم الجزء: لو التنزيل وقف، أقصى اللي يتعاد هو جزء لكل اتصال. */
    static final int CHUNK = 2 * 1024 * 1024;
    private static final int ATTEMPTS = 8;
    /** أول انتظار قبل إعادة المحاولة (الاختبارات بتصغّره). */
    static int retryDelayMs = 1000;

    interface Control {
        boolean cancelled();

        /** يستنى لحد ما الشبكة تبقى مناسبة («على الواي فاي بس»). */
        void await() throws InterruptedException;

        void progress(long done, long total);
    }

    /** السيرفر مابيدعمش طلب جزء من الملف. */
    private static final class NoRange extends IOException {
    }

    private SegmentedDownload() {
    }

    static File part(File target) {
        return new File(target.getPath() + ".part");
    }

    static File map(File target) {
        return new File(target.getPath() + ".chunks");
    }

    /** نسبة اللي خلص من تنزيل واقف (٠–١٠٠)، أو -١. */
    static int percent(File target, long size) {
        if (size <= 0 || !part(target).exists()) return -1;
        Set<Integer> done = readMap(map(target), size, CHUNK);
        return done == null ? 0 : (int) Math.min(99, done.size() * (long) CHUNK * 100 / size);
    }

    /**
     * ينزّل url (طوله size بالظبط) في target.
     * يرجّع true لو خلص، وfalse لو اتلغى. IOException لو فشل (والأجزاء اللي خلصت بتفضل).
     */
    static boolean fetch(String url, long size, File target, int threads, int chunkSize,
                         Control ctl) throws IOException {
        if (size <= 0) throw new IOException("حجم الملف مش معروف");
        File part = part(target);
        File map = map(target);
        int count = (int) ((size + chunkSize - 1) / chunkSize);

        Set<Integer> done = part.length() == size ? readMap(map, size, chunkSize) : null;
        if (done == null) {
            done = new HashSet<>();
            synchronized (SegmentedDownload.class) {
                if (ctl.cancelled()) return false;
                part.delete();
                try (RandomAccessFile f = new RandomAccessFile(part, "rw")) {
                    f.setLength(size);
                }
                try (FileOutputStream o = new FileOutputStream(map)) {
                    o.write((size + " " + chunkSize + "\n").getBytes("UTF-8"));
                }
            }
        }

        ConcurrentLinkedQueue<Integer> queue = new ConcurrentLinkedQueue<>();
        AtomicLong bytes = new AtomicLong();
        for (int i = 0; i < count; i++) {
            if (done.contains(i)) bytes.addAndGet(length(i, size, chunkSize));
            else queue.add(i);
        }
        ctl.progress(bytes.get(), size);

        AtomicReference<IOException> error = new AtomicReference<>();
        AtomicBoolean stop = new AtomicBoolean();
        List<Thread> workers = new ArrayList<>();
        int n = Math.min(threads, queue.size());
        for (int w = 0; w < n; w++) {
            Thread t = new Thread(() -> {
                Integer i;
                while (!stop.get() && !ctl.cancelled() && (i = queue.poll()) != null) {
                    try {
                        chunk(url, size, part, i, chunkSize, bytes, stop, ctl);
                        record(map, i, ctl);
                    } catch (IOException e) {
                        error.compareAndSet(null, e);
                        stop.set(true);
                    } catch (InterruptedException e) {
                        stop.set(true);
                    }
                }
            });
            workers.add(t);
            t.start();
        }
        try {
            for (Thread t : workers) t.join();
        } catch (InterruptedException e) {
            stop.set(true);
            return false;
        }

        if (ctl.cancelled()) return false;
        if (error.get() instanceof NoRange) {
            whole(url, size, part, ctl);
            if (ctl.cancelled()) return false;
        } else if (error.get() != null) {
            throw error.get();
        } else if (bytes.get() != size) {
            throw new IOException("التنزيل ما كملش");
        }

        synchronized (SegmentedDownload.class) {
            if (ctl.cancelled()) return false;
            target.delete();
            if (!part.renameTo(target)) throw new IOException("تعذّر حفظ الملف");
            map.delete();
        }
        return true;
    }

    private static long length(int i, long size, int chunkSize) {
        return Math.min(chunkSize, size - i * (long) chunkSize);
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "Salaty-Android");
        c.setRequestProperty("Accept-Encoding", "identity");
        return c;
    }

    /** جزء واحد، مع إعادة المحاولة. */
    private static void chunk(String url, long size, File part, int i, int chunkSize,
                              AtomicLong bytes, AtomicBoolean stop, Control ctl)
            throws IOException, InterruptedException {
        long from = i * (long) chunkSize;
        long len = length(i, size, chunkSize);
        for (int attempt = 1; ; attempt++) {
            ctl.await();
            if (stop.get() || ctl.cancelled()) throw new InterruptedException();
            long got = 0;
            HttpURLConnection c = null;
            try {
                c = open(url);
                c.setRequestProperty("Range", "bytes=" + from + "-" + (from + len - 1));
                int code = c.getResponseCode();
                if (code == 200) {
                    c.disconnect();
                    throw new NoRange();
                }
                if (code != 206) throw new IOException("رد السيرفر " + code);
                String range = c.getHeaderField("Content-Range");
                if (range != null && !range.endsWith("/" + size)) {
                    throw new IOException("الملف على السيرفر اتغيّر");
                }
                try (InputStream in = c.getInputStream();
                     RandomAccessFile out = new RandomAccessFile(part, "rw")) {
                    out.seek(from);
                    byte[] buf = new byte[32768];
                    int n;
                    while (got < len && (n = in.read(buf, 0,
                            (int) Math.min(buf.length, len - got))) > 0) {
                        if (stop.get() || ctl.cancelled()) throw new InterruptedException();
                        out.write(buf, 0, n);
                        got += n;
                        ctl.progress(bytes.addAndGet(n), size);
                    }
                }
                if (got != len) throw new IOException("الاتصال اتقطع");
                return; // من غير disconnect، عشان الاتصال يتعاد استخدامه
            } catch (NoRange e) {
                throw e;
            } catch (IOException e) {
                bytes.addAndGet(-got);
                if (c != null) c.disconnect();
                if (attempt >= ATTEMPTS) throw e;
                Thread.sleep(Math.min(10L * retryDelayMs, (long) retryDelayMs << (attempt - 1)));
            }
        }
    }

    /** لو السيرفر مابيدعمش الأجزاء: الملف كله باتصال واحد. */
    private static void whole(String url, long size, File part, Control ctl) throws IOException {
        HttpURLConnection c = open(url);
        try {
            if (c.getResponseCode() != 200) {
                throw new IOException("رد السيرفر " + c.getResponseCode());
            }
            long got = 0;
            try (InputStream in = c.getInputStream();
                 FileOutputStream out = new FileOutputStream(part)) {
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (ctl.cancelled()) return;
                    out.write(buf, 0, n);
                    got += n;
                    ctl.progress(got, size);
                }
            }
            if (got != size) throw new IOException("التنزيل ما كملش");
        } finally {
            c.disconnect();
        }
    }

    private static void record(File map, int i, Control ctl) throws IOException {
        // بعد الإلغاء ماينفعش نكتب: الملفات اتمسحت وممكن يكون تنزيل جديد بدأ
        synchronized (SegmentedDownload.class) {
            if (ctl.cancelled()) return;
            try (FileOutputStream o = new FileOutputStream(map, true)) {
                o.write((i + "\n").getBytes("UTF-8"));
            }
        }
    }

    /** الأجزاء اللي خلصت، أو null لو مفيش سجل مناسب للملف ده. */
    private static Set<Integer> readMap(File map, long size, int chunkSize) {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(new FileInputStream(map), "UTF-8"))) {
            if (!(size + " " + chunkSize).equals(r.readLine())) return null;
            Set<Integer> out = new HashSet<>();
            String line;
            while ((line = r.readLine()) != null) {
                try {
                    out.add(Integer.parseInt(line.trim()));
                } catch (NumberFormatException ignored) {
                }
            }
            return out;
        } catch (IOException e) {
            return null;
        }
    }
}
