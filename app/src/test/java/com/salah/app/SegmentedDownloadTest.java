package com.salah.app;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/** تنزيل الأجزاء على سيرفر صغير محلي: كامل، وبإعادة توجيه، وبقطع، وبتكملة، ومن غير أجزاء. */
public class SegmentedDownloadTest {

    private final byte[] data = new byte[1_000_003];
    private ServerSocket server;
    private File dir;
    private final AtomicInteger requests = new AtomicInteger();
    /** أول كام طلب بيتقطع في نصه. */
    private volatile int cutFirst;
    private volatile boolean ignoreRange;

    @Before
    public void start() throws IOException {
        new Random(7).nextBytes(data);
        dir = Files.createTempDirectory("seg").toFile();
        SegmentedDownload.retryDelayMs = 5;
        server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        Thread t = new Thread(() -> {
            while (!server.isClosed()) {
                try {
                    Socket s = server.accept();
                    new Thread(() -> serve(s)).start();
                } catch (IOException ignored) {
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    @After
    public void stop() throws IOException {
        server.close();
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) f.delete();
        dir.delete();
    }

    private void serve(Socket s) {
        try (Socket socket = s) {
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), "US-ASCII"));
            String first = in.readLine();
            if (first == null) return;
            String range = null;
            String line;
            while ((line = in.readLine()) != null && !line.isEmpty()) {
                if (line.toLowerCase().startsWith("range:")) range = line.substring(6).trim();
            }
            OutputStream out = socket.getOutputStream();
            if (first.contains("/start")) {
                head(out, "302 Found", "Location: /file\r\nContent-Length: 0\r\n");
                return;
            }
            int n = requests.incrementAndGet();
            int from = 0, to = data.length - 1;
            if (range != null && !ignoreRange) {
                String[] p = range.substring("bytes=".length()).split("-");
                from = Integer.parseInt(p[0]);
                to = Integer.parseInt(p[1]);
                head(out, "206 Partial Content", "Content-Range: bytes " + from + "-" + to + "/"
                        + data.length + "\r\nContent-Length: " + (to - from + 1) + "\r\n");
            } else {
                head(out, "200 OK", "Content-Length: " + data.length + "\r\n");
            }
            int len = to - from + 1;
            out.write(data, from, n <= cutFirst ? len / 2 : len);
            out.flush();
        } catch (IOException ignored) {
        }
    }

    private static void head(OutputStream out, String status, String headers) throws IOException {
        out.write(("HTTP/1.1 " + status + "\r\n" + headers + "Connection: close\r\n\r\n")
                .getBytes("US-ASCII"));
    }

    private static class Ctl implements SegmentedDownload.Control {
        volatile boolean cancelled;

        @Override
        public boolean cancelled() {
            return cancelled;
        }

        @Override
        public void await() {
        }

        @Override
        public void progress(long done, long total) {
        }
    }

    private String url() {
        return "http://127.0.0.1:" + server.getLocalPort() + "/start";
    }

    private File target() {
        return new File(dir, "a.apk");
    }

    private void assertComplete() throws IOException {
        assertArrayEquals(data, Files.readAllBytes(target().toPath()));
        assertFalse(SegmentedDownload.part(target()).exists());
        assertFalse(SegmentedDownload.map(target()).exists());
    }

    @Test
    public void downloadsInPartsThroughARedirect() throws IOException {
        assertTrue(SegmentedDownload.fetch(url(), data.length, target(), 8, 65536, new Ctl()));
        assertComplete();
        assertEquals(16, requests.get());
    }

    @Test
    public void retriesACutConnection() throws IOException {
        cutFirst = 5;
        assertTrue(SegmentedDownload.fetch(url(), data.length, target(), 4, 65536, new Ctl()));
        assertComplete();
        assertEquals(21, requests.get());
    }

    @Test
    public void resumesAfterCancelAndFailure() throws IOException {
        // اتلغى بعد ٣ أجزاء
        Ctl ctl = new Ctl() {
            @Override
            public void progress(long done, long total) {
                if (done >= 3 * 65536 + 1) cancelled = true;
            }
        };
        assertFalse(SegmentedDownload.fetch(url(), data.length, target(), 1, 65536, ctl));
        // وبعدين النت بيقطع على طول: فشل، والناقص بيفضل
        cutFirst = Integer.MAX_VALUE;
        try {
            SegmentedDownload.fetch(url(), data.length, target(), 2, 65536, new Ctl());
            fail();
        } catch (IOException expected) {
            assertTrue(SegmentedDownload.part(target()).exists());
        }
        cutFirst = 0;
        requests.set(0);
        assertTrue(SegmentedDownload.fetch(url(), data.length, target(), 4, 65536, new Ctl()));
        assertComplete();
        assertEquals(13, requests.get());
    }

    @Test
    public void fallsBackWhenRangesAreIgnored() throws IOException {
        ignoreRange = true;
        assertTrue(SegmentedDownload.fetch(url(), data.length, target(), 4, 65536, new Ctl()));
        assertComplete();
    }
}
