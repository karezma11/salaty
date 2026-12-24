package com.salah.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Handler_Delegate;
import android.os.Looper_Accessor;
import android.util.TypedValue;
import android.view.Choreographer_Delegate;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.android.ide.common.rendering.api.AttrResourceValue;
import com.android.ide.common.rendering.api.HardwareConfig;
import com.android.ide.common.rendering.api.ILayoutLog;
import com.android.ide.common.rendering.api.RenderSession;
import com.android.ide.common.rendering.api.ResourceNamespace;
import com.android.ide.common.rendering.api.ResourceReference;
import com.android.ide.common.rendering.api.ResourceValue;
import com.android.ide.common.rendering.api.Result;
import com.android.ide.common.rendering.api.SessionParams;
import com.android.ide.common.rendering.api.ViewInfo;
import com.android.ide.common.resources.ResourceItem;
import com.android.ide.common.resources.ResourceMerger;
import com.android.ide.common.resources.ResourceRepositoryUtil;
import com.android.ide.common.resources.ResourceResolver;
import com.android.ide.common.resources.ResourceSet;
import com.android.ide.common.resources.ResourceValueMap;
import com.android.ide.common.resources.TestResourceRepository;
import com.android.ide.common.resources.configuration.DensityQualifier;
import com.android.ide.common.resources.configuration.FolderConfiguration;
import com.android.ide.common.resources.configuration.LayoutDirectionQualifier;
import com.android.ide.common.resources.configuration.LocaleQualifier;
import com.android.ide.common.resources.configuration.NightModeQualifier;
import com.android.ide.common.resources.configuration.ScreenHeightQualifier;
import com.android.ide.common.resources.configuration.ScreenOrientationQualifier;
import com.android.ide.common.resources.configuration.ScreenWidthQualifier;
import com.android.ide.common.resources.configuration.SmallestScreenWidthQualifier;
import com.android.ide.common.resources.configuration.VersionQualifier;
import com.android.internal.lang.System_Delegate;
import com.android.layoutlib.bridge.Bridge;
import com.android.layoutlib.bridge.BridgeRenderSession;
import com.android.layoutlib.bridge.impl.RenderSessionImpl;
import com.android.resources.Density;
import com.android.resources.LayoutDirection;
import com.android.resources.NightMode;
import com.android.resources.ResourceType;
import com.android.resources.ScreenOrientation;
import com.android.resources.ScreenRound;
import com.android.resources.ScreenSize;
import com.android.utils.ILogger;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;

/**
 * Real Android views on this PC, without an emulator: starts the layoutlib of Android Studio.
 *
 * One phone at a time: a new context(...) call shuts the previous one, so finish drawing the old
 * views first. Everything runs on the calling thread, which plays the main thread. Time stands
 * still until advance(...) is called.
 */
public final class Real {
    private Real() {
    }

    /** Set before context(...) to see layoutlib's warnings and Log.* of the framework. */
    static boolean verbose = Boolean.getBoolean("real.verbose");
    /** Problems layoutlib reported (errors only). Look here when a picture is wrong. */
    static final List<String> errors = new java.util.ArrayList<>();

    static RenderSession session;
    static RenderSessionImpl impl;
    static RealContext current;
    static int screenW, screenH;

    private static Bridge bridge;
    private static TestResourceRepository appRes, sysRes;
    /** The phone has been on for three days, like a real one: a float made from uptimeMillis() is already coarse. */
    private static long now = 3L * 24 * 3600 * 1_000_000_000L;

    // ---------- the phone ----------

    /** The usual phone: 1080×2340, density 3, Egyptian Arabic, day. */
    static Context context() {
        return context(1080, 2340, 3f, 1f, "ar-EG", false);
    }

    /**
     * A context that behaves like the app's on a phone.
     *
     * @param density   3 = 480dpi (any value works: 2.75, 2.625 …)
     * @param fontScale the system font size (1 = normal)
     * @param locale    "ar-EG", "en-US" …; an RTL language also makes the layout RTL like the app's
     */
    static Context context(int widthPx, int heightPx, float density, float fontScale, String locale, boolean night) {
        try {
            return start(widthPx, heightPx, density, fontScale, locale, night);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static Context start(int w, int h, float density, float fontScale, String locale, boolean night)
            throws Exception {
        close();
        boot();
        screenW = w;
        screenH = h;
        Locale loc = Locale.forLanguageTag(locale);
        Locale.setDefault(loc); // like a phone set to that language: String.format uses its digits
        boolean rtl = Bridge.isLocaleRtl(loc.getLanguage());
        int dpi = Math.round(density * 160);
        Density d = Density.create(dpi);
        int wDp = Math.round(w / density), hDp = Math.round(h / density);
        ScreenOrientation turn = h >= w ? ScreenOrientation.PORTRAIT : ScreenOrientation.LANDSCAPE;

        FolderConfiguration cfg = FolderConfiguration.createDefault();
        cfg.setLocaleQualifier(new LocaleQualifier(null, loc.getLanguage(),
                loc.getCountry().isEmpty() ? null : loc.getCountry(), null));
        cfg.setLayoutDirectionQualifier(new LayoutDirectionQualifier(rtl ? LayoutDirection.RTL : LayoutDirection.LTR));
        cfg.setSmallestScreenWidthQualifier(new SmallestScreenWidthQualifier(Math.min(wDp, hDp)));
        cfg.setScreenWidthQualifier(new ScreenWidthQualifier(wDp));
        cfg.setScreenHeightQualifier(new ScreenHeightQualifier(hDp));
        cfg.setScreenOrientationQualifier(new ScreenOrientationQualifier(turn));
        cfg.setNightModeQualifier(new NightModeQualifier(night ? NightMode.NIGHT : NightMode.NOTNIGHT));
        cfg.setDensityQualifier(new DensityQualifier(d));
        cfg.setVersionQualifier(new VersionQualifier(SDK));

        Map<ResourceNamespace, Map<ResourceType, ResourceValueMap>> all = new HashMap<>();
        all.put(ResourceNamespace.ANDROID, configured(sysRes, ResourceNamespace.ANDROID, cfg));
        all.put(ResourceNamespace.RES_AUTO, configured(appRes, ResourceNamespace.RES_AUTO, cfg));
        ResourceResolver resolver = ResourceResolver.create(all,
                ResourceReference.style(ResourceNamespace.RES_AUTO, "Theme.Salaty"));

        HardwareConfig hw = new HardwareConfig(w, h, d, dpi, dpi, ScreenSize.NORMAL, turn, ScreenRound.NOTROUND, false);
        RealCallback callback = new RealCallback();
        SessionParams params = new SessionParams(
                new RealParser(new StringReader("<FrameLayout xmlns:android=\"http://schemas.android.com/apk/res/android\""
                        + " android:layout_width=\"match_parent\" android:layout_height=\"match_parent\"/>"),
                        ResourceNamespace.RES_AUTO),
                SessionParams.RenderingMode.NORMAL, "salah", hw, resolver, callback, 26, 34, LOG);
        params.setForceNoDecor();
        params.setRtlSupport(true);
        params.setLocale(loc.toLanguageTag());
        params.setFontScale(fontScale);
        params.setUiMode(0x01 | (night ? 0x20 : 0x10));
        params.setAssetRepository(new RealAssets());
        params.setTimeout(60_000);
        params.setFlag(com.android.layoutlib.bridge.android.RenderParamsFlags.FLAG_DO_NOT_RENDER_ON_CREATE, true);

        session = bridge.createSession(params);
        check(session.getResult());

        // the session closes itself after every call; keep it open so mains are plain linear code
        Field f = BridgeRenderSession.class.getDeclaredField("mSession");
        f.setAccessible(true);
        impl = (RenderSessionImpl) f.get(session);
        Looper_Accessor.setupThread(impl);
        check(impl.acquire(60_000));
        System_Delegate.setBootTimeNanos(0); // the clock belongs to the session, so only after it starts
        clock();
        // layoutlib keeps its own list of runnables and ignores handleMessage and removeCallbacks: use the real queue
        Handler_Delegate.setCallback((handler, msg, when) -> android.os.RealLoop.send(handler, msg, when));

        current = new RealContext(host().getContext());
        return current;
    }

    /** Ends the current phone. Called by run.sh's launcher and by the next context(...). */
    static void close() {
        if (impl == null) return;
        Handler_Delegate.setCallback(null);
        impl.release();
        Looper_Accessor.cleanupThread();
        session.dispose();
        impl = null;
        session = null;
        current = null;
    }

    // ---------- pictures ----------

    /** Puts the view in the phone's window (so it is attached, RTL resolved …), measured and laid out at w×h px. */
    static void show(View root, int w, int h) {
        FrameLayout host = host();
        if (root.getParent() != host) {
            if (root.getParent() != null) throw new IllegalStateException("root already has another parent");
            host.removeAllViews();
            host.addView(root, new FrameLayout.LayoutParams(w, h));
        } else {
            ViewGroup.LayoutParams p = root.getLayoutParams();
            if (p.width != w || p.height != h) root.setLayoutParams(new FrameLayout.LayoutParams(w, h));
        }
        relayout();
        android.os.RealLoop.run();
    }

    /** Runs the pending requestLayout() of the shown view. */
    static void relayout() {
        View top = host().getRootView();
        top.measure(View.MeasureSpec.makeMeasureSpec(screenW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(screenH, View.MeasureSpec.EXACTLY));
        top.layout(0, 0, screenW, screenH);
        host().getViewTreeObserver().dispatchOnGlobalLayout();
        host().getViewTreeObserver().dispatchOnPreDraw();
    }

    /**
     * Measures, lays out and draws a view tree to a PNG. h = ViewGroup.LayoutParams.WRAP_CONTENT (-2) takes the
     * view's own height (long pages too). The window colour of the app is painted behind it.
     * Software canvas: no elevation shadows (see screenshot).
     */
    static void png(View root, int w, int h, String file) {
        save(bitmap(root, w, h), file);
    }

    static Bitmap bitmap(View root, int w, int h) {
        show(root, w, h);
        if (h < 0 && root.getMeasuredHeight() >= screenH) { // taller than the screen: let it be as long as it wants
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            root.layout(0, 0, w, root.getMeasuredHeight());
        }
        Bitmap b = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(windowColor());
        root.draw(c);
        return b;
    }

    /** android:colorBackground of the theme (follows night). */
    static int windowColor() {
        TypedValue v = new TypedValue();
        return current.getTheme().resolveAttribute(android.R.attr.colorBackground, v, true) ? v.data : 0xFFFFFFFF;
    }

    /**
     * What the phone's own renderer (HWUI) shows for the whole screen, with elevation shadows and render nodes.
     * Use it to check hardware-only effects; png(...) is enough for the rest.
     */
    static void screenshot(View root, String file) {
        show(root, screenW, screenH);
        check(impl.render(false));
        try (com.android.ide.common.rendering.api.RecyclableImage image = impl.getRecyclableImage()) {
            write(image.getCopy(), file);
        }
    }


    static void save(Bitmap b, String file) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, w, h, px, 0, w);
        write(out, file);
    }

    private static void write(BufferedImage image, String file) {
        try {
            File f = new File(file).getAbsoluteFile();
            f.getParentFile().mkdirs();
            ImageIO.write(image, "png", f);
            System.out.println("png " + f.getPath().replace('\\', '/') + " " + image.getWidth() + "x" + image.getHeight());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    // ---------- whole screens ----------

    /**
     * Starts a real Activity of the app (attachBaseContext, onCreate, onStart, onResume) on the current phone.
     * Picture: screenshot(a.getWindow().getDecorView(), file). No system bars, no insets, no other screens:
     * startActivity only prints a line, services answer nothing, dialogs are not drawn.
     */
    static <T extends android.app.Activity> T activity(Class<T> type, Intent intent) {
        try {
            android.app.Application app = new android.app.Application();
            java.lang.reflect.Method base = android.content.ContextWrapper.class
                    .getDeclaredMethod("attachBaseContext", Context.class);
            base.setAccessible(true);
            base.invoke(app, current);
            android.content.pm.ActivityInfo info = new android.content.pm.ActivityInfo();
            info.applicationInfo = current.getApplicationInfo();
            info.packageName = current.getPackageName();
            info.name = type.getName();
            info.theme = info.applicationInfo.theme = R.style.Theme_Salaty;
            android.app.Instrumentation run = new android.app.Instrumentation() {
                @Override
                public ActivityResult execStartActivity(Context who, android.os.IBinder thread, android.os.IBinder token,
                                                        android.app.Activity target, Intent go, int code, android.os.Bundle options) {
                    System.out.println("startActivity " + go);
                    return null;
                }
            };
            intent.setClassName(current.getPackageName(), type.getName());
            android.app.Activity a = run.newActivity(type, current, new android.os.Binder(), app, intent, info,
                    "", null, null, null);
            Field thread = android.app.Activity.class.getDeclaredField("mMainThread");
            thread.setAccessible(true);
            thread.set(a, RealSystem.blank(android.app.ActivityThread.class));
            Field runner = android.app.Activity.class.getDeclaredField("mInstrumentation");
            runner.setAccessible(true);
            runner.set(a, run);
            a.setTheme(info.theme);
            run.callActivityOnCreate(a, null);
            for (String step : new String[]{"onStart", "onPostCreate", "onResume", "onPostResume"}) {
                if (a.isFinishing()) break; // it sent the user somewhere else
                boolean post = step.equals("onPostCreate");
                java.lang.reflect.Method m = method(type, step, post ? new Class<?>[]{android.os.Bundle.class} : new Class<?>[0]);
                m.setAccessible(true);
                m.invoke(a, post ? new Object[]{null} : new Object[0]);
            }
            return type.cast(a);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new RuntimeException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static java.lang.reflect.Method method(Class<?> c, String name, Class<?>[] args) throws NoSuchMethodException {
        for (; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredMethod(name, args);
            } catch (NoSuchMethodException e) {
                // the parent has it
            }
        }
        throw new NoSuchMethodException(name);
    }

    // ---------- time ----------

    /** layoutlib's time = last frame's time + (last set value − the one before it); this makes it exactly now. */
    private static void clock() {
        Choreographer_Delegate.sChoreographerTime = now;
        System_Delegate.setNanosTime(now);
        System_Delegate.setNanosTime(now);
    }

    /** Waits for the app's own background threads for realMs, then runs what they posted. */
    static void settle(long realMs) {
        try {
            Thread.sleep(realMs);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        advance(50);
    }

    /**
     * Moves the phone's clock (SystemClock, handlers, animators, postInvalidateOnAnimation) forward,
     * frame by frame at 60fps, and lays out again after each frame. System.currentTimeMillis() in app
     * code is the PC's clock and does not move with it.
     */
    static void advance(long ms) {
        long end = now + ms * 1_000_000L;
        while (now < end) {
            now = Math.min(end, now + 16_666_667L);
            clock();
            android.os.RealLoop.run();
            android.view.RealFrame.run(now);
            relayout();
        }
    }

    /** advance(ms) then png(...) for each instant: writes prefix + "_" + ms-since-start + ".png". */
    static void frames(View root, int w, int h, String prefix, long... atMs) {
        show(root, w, h);
        long t = 0;
        for (long at : atMs) {
            advance(at - t);
            t = at;
            png(root, w, h, prefix + "_" + at + ".png");
        }
    }

    // ---------- starting layoutlib ----------

    private static final int SDK = 37;

    private static void boot() throws Exception {
        if (bridge != null) return;
        long t = System.currentTimeMillis();
        String data = System.getProperty("real.layoutlib") + "/data";
        sysRes = repo(ResourceNamespace.ANDROID, List.of(System.getProperty("real.fw")));
        if (verbose) System.out.println("framework resources read in " + (System.currentTimeMillis() - t) + " ms");
        appRes = repo(ResourceNamespace.RES_AUTO, List.of(System.getProperty("real.res").split(";")));

        if (verbose) System.out.println("app resources read in " + (System.currentTimeMillis() - t) + " ms");
        Map<String, Map<String, Integer>> enums = new HashMap<>();
        for (ResourceItem item : sysRes.getResources(ResourceNamespace.ANDROID, ResourceType.ATTR).values()) {
            ResourceValue v = item.getResourceValue();
            if (v instanceof AttrResourceValue && !((AttrResourceValue) v).getAttributeValues().isEmpty()) {
                enums.put(v.getName(), ((AttrResourceValue) v).getAttributeValues());
            }
        }
        Map<String, String> props = new HashMap<>();
        for (String line : java.nio.file.Files.readAllLines(
                new File(System.getProperty("real.layoutlib"), "build.prop").toPath())) {
            int eq = line.indexOf('=');
            if (eq > 0 && !line.startsWith("#")) props.put(line.substring(0, eq), line.substring(eq + 1));
        }
        Bridge b = new Bridge();
        boolean ok = b.init(props, new File(data, "fonts"), data + "/win/lib64/", data + "/icu/icudt78l.dat",
                data + "/hyphen-data", new String[]{data + "/keyboards/Generic.kcm"}, enums, LOG);
        if (!ok) throw new IllegalStateException("layoutlib did not start: " + errors);
        RealSystem.install();
        bridge = b;
        if (verbose) System.out.println("layoutlib started in " + (System.currentTimeMillis() - t) + " ms");
    }

    private static TestResourceRepository repo(ResourceNamespace ns, List<String> dirs) throws Exception {
        ResourceMerger merger = new ResourceMerger(26);
        for (String dir : dirs) {
            ResourceSet set = new ResourceSet(dir, ns, null, false, null);
            set.setShouldParseResourceIds(false);
            set.setCheckDuplicates(false);
            set.addSource(new File(dir));
            set.loadFromFiles(NO_LOG);
            merger.addDataSet(set);
        }
        TestResourceRepository out = new TestResourceRepository(ns);
        out.update(merger);
        return out;
    }

    private static Map<ResourceType, ResourceValueMap> configured(TestResourceRepository repo, ResourceNamespace ns,
                                                                  FolderConfiguration cfg) {
        return ResourceRepositoryUtil.getConfiguredResources(repo, cfg).row(ns);
    }

    /** The empty FrameLayout inflated at start: every shown view lives in it. */
    static FrameLayout host() {
        List<ViewInfo> roots = session.getRootViews();
        return (FrameLayout) roots.get(0).getViewObject();
    }

    private static void check(Result r) {
        if (r == null || r.isSuccess()) return;
        RuntimeException e = new RuntimeException("layoutlib: " + r.getStatus() + " " + r.getErrorMessage() + " " + errors,
                r.getException());
        throw e;
    }

    static final ILayoutLog LOG = new ILayoutLog() {
        @Override
        public void warning(String tag, String message, Object cookie, Object data) {
            if (verbose) System.out.println("[warn] " + tag + ": " + message);
        }

        @Override
        public void fidelityWarning(String tag, String message, Throwable t, Object cookie, Object data) {
            if (verbose) System.out.println("[fidelity] " + tag + ": " + message);
        }

        @Override
        public void error(String tag, String message, Object cookie, Object data) {
            errors.add(tag + ": " + message);
            System.out.println("[error] " + tag + ": " + message);
        }

        @Override
        public void error(String tag, String message, Throwable t, Object cookie, Object data) {
            errors.add(tag + ": " + message + " " + t);
            System.out.println("[error] " + tag + ": " + message);
            if (t != null) t.printStackTrace(System.out);
        }

        @Override
        public void logAndroidFramework(int priority, String tag, String message) {
            if (verbose) System.out.println("[log] " + tag + ": " + message);
        }
    };

    private static final ILogger NO_LOG = new ILogger() {
        @Override
        public void error(Throwable t, String msg, Object... args) {
            System.out.println("[res error] " + msg + " " + t);
        }

        @Override
        public void warning(String msg, Object... args) {
        }

        @Override
        public void info(String msg, Object... args) {
        }

        @Override
        public void verbose(String msg, Object... args) {
        }
    };
}
