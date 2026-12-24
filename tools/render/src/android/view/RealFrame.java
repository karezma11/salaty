package android.view;

import com.android.layoutlib.bridge.Bridge;
import com.android.layoutlib.bridge.impl.RenderAction;

import java.lang.reflect.Field;

/**
 * One vsync. layoutlib's own doFrame goes over its single list twice (animation, then traversal), so a callback
 * that posts itself again ran twice in the same frame: animations drew double and counters counted double.
 */
public final class RealFrame {
    private RealFrame() {
    }

    public static void run(long nanos) {
        Choreographer c = Choreographer.getInstance();
        set(c, "mLastFrameTimeNanos", nanos);
        set(c, "mCallbacksRunning", true);
        RenderAction.getCurrentContext().getSessionInteractiveData().getChoreographerCallbacks()
                .execute(nanos, Bridge.getLog());
        set(c, "mCallbacksRunning", false);
    }

    private static void set(Choreographer c, String field, Object value) {
        try {
            Field f = Choreographer.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(c, value);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
