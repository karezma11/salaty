package com.salah.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.FontScaleConverterFactory;

import com.android.layoutlib.bridge.android.BridgeContext;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * layoutlib's context forgets preferences and has no files folder; the app needs both.
 * Preferences live in memory and are shared by all the phones of one run.
 */
final class RealContext extends ContextWrapper {

    private static final Map<String, Prefs> files = new HashMap<>();

    private final Map<String, Object> services = new HashMap<>();

    RealContext(Context base) {
        super(base);
    }

    @Override
    public SharedPreferences getSharedPreferences(String name, int mode) {
        return files.computeIfAbsent(name, n -> new Prefs());
    }

    @Override
    public String getSystemServiceName(Class<?> type) {
        String own = RealSystem.name(type);
        return own != null ? own : super.getSystemServiceName(type);
    }

    @Override
    public Object getSystemService(String name) {
        Object own = services.computeIfAbsent(name, n -> RealSystem.manager(this, n));
        return own != null ? own : super.getSystemService(name);
    }

    @Override
    public Context getApplicationContext() {
        return this;
    }

    /** BaseActivity changes the font size this way. There is one phone, so the change is made in place. */
    @Override
    public Context createConfigurationContext(Configuration cfg) {
        BridgeContext phone = (BridgeContext) BridgeContext.getBaseContext(this);
        if (cfg.fontScale > 0 && cfg.fontScale != phone.getConfiguration().fontScale) {
            phone.getConfiguration().fontScale = cfg.fontScale;
            phone.getMetrics().scaledDensity = phone.getMetrics().density * cfg.fontScale;
            phone.getMetrics().fontScaleConverter = FontScaleConverterFactory.forScale(cfg.fontScale);
            phone.getResources().getDisplayMetrics().setTo(phone.getMetrics());
            phone.getResources().getConfiguration().fontScale = cfg.fontScale;
        }
        return this;
    }

    @Override
    public String getPackageName() {
        return "com.salah.app";
    }

    @Override
    public File getFilesDir() {
        return dir("files");
    }

    @Override
    public File getCacheDir() {
        return dir("cache");
    }

    @Override
    public File getExternalFilesDir(String type) {
        return dir(type == null ? "external" : "external/" + type);
    }

    private static File dir(String name) {
        File f = new File(System.getProperty("real.data"), name);
        f.mkdirs();
        return f;
    }

    @Override
    public void startActivity(Intent intent) {
        System.out.println("startActivity " + intent);
    }

    @Override
    public void sendBroadcast(Intent intent) {
        System.out.println("sendBroadcast " + intent);
    }

    private static final class Prefs implements SharedPreferences, SharedPreferences.Editor {
        private final Map<String, Object> map = new HashMap<>();
        private final Set<OnSharedPreferenceChangeListener> listeners = new HashSet<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(map);
        }

        @SuppressWarnings("unchecked")
        private <T> T get(String key, T def) {
            Object v = map.get(key);
            return v == null ? def : (T) v;
        }

        @Override
        public String getString(String key, String def) {
            return get(key, def);
        }

        @Override
        public Set<String> getStringSet(String key, Set<String> def) {
            return get(key, def);
        }

        @Override
        public int getInt(String key, int def) {
            return get(key, def);
        }

        @Override
        public long getLong(String key, long def) {
            return get(key, def);
        }

        @Override
        public float getFloat(String key, float def) {
            return get(key, def);
        }

        @Override
        public boolean getBoolean(String key, boolean def) {
            return get(key, def);
        }

        @Override
        public boolean contains(String key) {
            return map.containsKey(key);
        }

        @Override
        public Editor edit() {
            return this;
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
            listeners.add(l);
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
            listeners.remove(l);
        }

        private Editor put(String key, Object value) {
            if (value == null) map.remove(key);
            else map.put(key, value);
            for (OnSharedPreferenceChangeListener l : new HashSet<>(listeners)) l.onSharedPreferenceChanged(this, key);
            return this;
        }

        @Override
        public Editor putString(String key, String v) {
            return put(key, v);
        }

        @Override
        public Editor putStringSet(String key, Set<String> v) {
            return put(key, v);
        }

        @Override
        public Editor putInt(String key, int v) {
            return put(key, v);
        }

        @Override
        public Editor putLong(String key, long v) {
            return put(key, v);
        }

        @Override
        public Editor putFloat(String key, float v) {
            return put(key, v);
        }

        @Override
        public Editor putBoolean(String key, boolean v) {
            return put(key, v);
        }

        @Override
        public Editor remove(String key) {
            return put(key, null);
        }

        @Override
        public Editor clear() {
            map.clear();
            return this;
        }

        @Override
        public boolean commit() {
            return true;
        }

        @Override
        public void apply() {
        }
    }
}
