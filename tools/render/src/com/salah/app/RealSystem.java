package com.salah.app;

import android.content.Context;
import android.os.IInterface;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;

/**
 * The phone's services (notifications, alarms, activities …) as deaf-mutes: every call is accepted, does nothing and
 * answers 0 / false / null. Enough for a screen to start; nothing here behaves like the real service.
 */
final class RealSystem {
    private RealSystem() {
    }

    /** The services that activities reach through hidden singletons. */
    static void install() throws ReflectiveOperationException {
        for (String[] s : new String[][]{
                {"android.app.ActivityTaskManager", "IActivityTaskManagerSingleton", "android.app.IActivityTaskManager"},
                {"android.app.ActivityManager", "IActivityManagerSingleton", "android.app.IActivityManager"}}) {
            Field f = Class.forName(s[0]).getDeclaredField(s[1]);
            f.setAccessible(true);
            Field in = android.util.Singleton.class.getDeclaredField("mInstance");
            in.setAccessible(true);
            in.set(f.get(null), nothing(Class.forName(s[2])));
        }
    }

    private static final String[][] NAMES = {
            {Context.ALARM_SERVICE, "android.app.AlarmManager"},
            {Context.NOTIFICATION_SERVICE, "android.app.NotificationManager"},
            {Context.KEYGUARD_SERVICE, "android.app.KeyguardManager"},
            {Context.LOCATION_SERVICE, "android.location.LocationManager"},
            {Context.WIFI_SERVICE, "android.net.wifi.WifiManager"},
            {Context.STORAGE_SERVICE, "android.os.storage.StorageManager"},
            {Context.MEDIA_SESSION_SERVICE, "android.media.session.MediaSessionManager"},
            {Context.APPWIDGET_SERVICE, "android.appwidget.AppWidgetManager"},
            {Context.JOB_SCHEDULER_SERVICE, "android.app.job.JobScheduler"},
            {Context.DOWNLOAD_SERVICE, "android.app.DownloadManager"}};

    /** getSystemService(AlarmManager.class) asks for the name first. */
    static String name(Class<?> type) {
        for (String[] n : NAMES) if (n[1].equals(type.getName())) return n[0];
        return null;
    }

    static <T> T blank(Class<T> type) throws ReflectiveOperationException {
        Field u = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        u.setAccessible(true);
        return type.cast(((sun.misc.Unsafe) u.get(null)).allocateInstance(type));
    }

    /** A manager object for getSystemService(name) that layoutlib does not have; null if it is not in the list above. */
    static Object manager(Context c, String name) {
        try {
            String type = null;
            for (String[] n : NAMES) if (n[0].equals(name)) type = n[1];
            if (type == null) return null;
            Class<?> cls = Class.forName(type);
            Object manager = blank(cls);
            for (Class<?> k = cls; k != null && k != Object.class; k = k.getSuperclass()) {
                for (Field f : k.getDeclaredFields()) {
                    if (Modifier.isFinal(f.getModifiers()) && Modifier.isStatic(f.getModifiers())) continue;
                    f.setAccessible(true);
                    if (IInterface.class.isAssignableFrom(f.getType()) && f.getType().isInterface()) {
                        f.set(manager, nothing(f.getType()));
                    } else if (f.getType() == Context.class) {
                        f.set(manager, c);
                    } else if (f.getType() == android.os.Handler.class) {
                        f.set(manager, new android.os.Handler(android.os.Looper.myLooper()));
                    }
                }
            }
            return manager;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static Object nothing(Class<?> type) {
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, m, args) -> {
            Class<?> r = m.getReturnType();
            if (m.getDeclaringClass() == Object.class) {
                switch (m.getName()) {
                    case "hashCode":
                        return System.identityHashCode(self);
                    case "equals":
                        return self == args[0];
                    default:
                        return "nothing:" + type.getName();
                }
            }
            if (r == java.util.List.class) return new java.util.ArrayList<>();
            if (r == void.class || !r.isPrimitive()) {
                return r.isInterface() && IInterface.class.isAssignableFrom(r) ? nothing(r) : null;
            }
            if (r == boolean.class) return false;
            if (r == long.class) return 0L;
            if (r == float.class) return 0f;
            return 0;
        });
    }
}
