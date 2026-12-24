package com.salah.app;

/** Runs the given main, then ends the process (layoutlib leaves native threads behind). */
public final class RealMain {
    public static void main(String[] args) throws Exception {
        int code = 0;
        try {
            java.lang.reflect.Method m = Class.forName(args[0]).getDeclaredMethod("main", String[].class);
            m.setAccessible(true);
            m.invoke(null, (Object) java.util.Arrays.copyOfRange(args, 1, args.length));
            Real.close();
        } catch (java.lang.reflect.InvocationTargetException e) {
            e.getCause().printStackTrace(System.out);
            code = 1;
        }
        System.out.flush();
        Runtime.getRuntime().halt(code);
    }
}
