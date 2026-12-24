package android.os;

import com.android.layoutlib.bridge.impl.RenderAction;

/** The main thread's message loop, run by hand. In this package because the queue's methods are hidden. */
public final class RealLoop {
    private RealLoop() {
    }

    public static boolean send(Handler handler, Message msg, long when) {
        return handler.sendMessageAtTime_Original(msg, when);
    }

    /** Runs everything whose time has come, including what those runs post without a delay (up to a limit). */
    public static void run() {
        String last = "";
        for (int i = 0; i < 10_000; i++) {
            MessageQueue q = Looper.myLooper().mQueue;
            Long next = q.peekWhenForTest(); // poll itself does not look at the clock
            Message m = next != null && next <= SystemClock.uptimeMillis() ? q.pollForTest() : null;
            if (m != null) {
                if (i > 9_990) last = m.target + " " + m;
                m.target.dispatchMessage(m);
                m.recycleUnchecked();
                continue;
            }
            // posted from a background thread: layoutlib put it in its own list
            Runnable r = RenderAction.getCurrentContext().getSessionInteractiveData().getHandlerMessageQueue()
                    .extractFirst(SystemClock.uptimeMillis());
            if (r == null) return;
            r.run();
        }
        System.out.println("handler loop never ends: something posts itself without a delay: " + last);
    }
}
