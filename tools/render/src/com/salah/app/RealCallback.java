package com.salah.app;

import com.android.ide.common.rendering.api.ActionBarCallback;
import com.android.ide.common.rendering.api.AdapterBinding;
import com.android.ide.common.rendering.api.ILayoutPullParser;
import com.android.ide.common.rendering.api.LayoutlibCallback;
import com.android.ide.common.rendering.api.ResourceNamespace;
import com.android.ide.common.rendering.api.ResourceReference;
import com.android.ide.common.rendering.api.ResourceValue;
import com.android.resources.ResourceType;

import org.kxml2.io.KXmlParser;
import org.xmlpull.v1.XmlPullParser;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** layoutlib's window on the app: R numbers <-> names, view classes, XML files. */
final class RealCallback extends LayoutlibCallback {

    private static final Map<Integer, ResourceReference> byId = new HashMap<>();
    private static final Map<ResourceReference, Integer> byName = new HashMap<>();
    private static int nextId = 0x7FFF0000;

    /** Every R class of the app and its libraries (they share one numbering). */
    private static void loadR() {
        if (!byId.isEmpty()) return;
        try (JarFile jar = new JarFile(System.getProperty("real.rjar"))) {
            for (Enumeration<JarEntry> e = jar.entries(); e.hasMoreElements(); ) {
                String n = e.nextElement().getName();
                int cut = n.lastIndexOf("/R$");
                if (cut < 0 || !n.endsWith(".class")) continue;
                ResourceType type = ResourceType.fromClassName(n.substring(cut + 3, n.length() - 6));
                if (type == null || type == ResourceType.STYLEABLE) continue;
                for (Field f : Class.forName(n.substring(0, n.length() - 6).replace('/', '.')).getDeclaredFields()) {
                    if (f.getType() != int.class || !Modifier.isStatic(f.getModifiers())) continue;
                    f.setAccessible(true);
                    ResourceReference ref = ref(type, f.getName());
                    byId.put(f.getInt(null), ref);
                    byName.put(ref, f.getInt(null));
                }
            }
        } catch (IOException | ReflectiveOperationException x) {
            throw new RuntimeException(x);
        }
    }

    /** R fields write the dots of a style as _; layoutlib looks names up either way (ResourceValueMap is lenient). */
    private static ResourceReference ref(ResourceType type, String name) {
        return new ResourceReference(ResourceNamespace.RES_AUTO, type, name);
    }

    RealCallback() {
        loadR();
    }

    @Override
    public ResourceReference resolveResourceId(int id) {
        return byId.get(id);
    }

    @Override
    public int getOrGenerateResourceId(ResourceReference ref) {
        ResourceReference key = ref(ref.getResourceType(), ref.getName().replace('.', '_').replace('-', '_'));
        Integer id = byName.get(key);
        if (id == null) {
            id = nextId++;
            byName.put(key, id);
            byId.put(id, ref);
        }
        return id;
    }

    @Override
    public Object loadView(String name, Class[] signature, Object[] args) throws Exception {
        Constructor<?> c = Class.forName(name).getDeclaredConstructor(signature);
        c.setAccessible(true);
        return c.newInstance(args);
    }

    @Override
    public Object loadClass(String name, Class[] signature, Object[] args) throws ClassNotFoundException {
        try {
            return loadView(name, signature, args);
        } catch (ClassNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new ClassNotFoundException(name, e);
        }
    }

    @Override
    public Class<?> findClass(String name) throws ClassNotFoundException {
        return Class.forName(name);
    }

    @Override
    public ILayoutPullParser getParser(ResourceValue layout) {
        String path = layout.getValue();
        return path == null || !new File(path).isFile() ? null : new RealParser(path, layout.getNamespace());
    }

    @Override
    public AdapterBinding getAdapterBinding(Object view, Map<String, String> attributes) {
        return null;
    }

    @Override
    public ActionBarCallback getActionBarCallback() {
        return new ActionBarCallback();
    }

    @Override
    public String getApplicationId() {
        return "com.salah.app";
    }

    @Override
    public String getResourcePackage() {
        return "com.salah.app";
    }

    @Override
    public boolean hasAndroidXAppCompat() {
        return true;
    }

    @Override
    public XmlPullParser createXmlParserForPsiFile(String path) {
        return createXmlParserForFile(path);
    }

    @Override
    public XmlPullParser createXmlParserForFile(String path) {
        if (path.startsWith("#")) { // androidx asks for a plain colour as if it were a colour-list file
            return new RealParser(new java.io.StringReader("<selector xmlns:android=\"http://schemas.android.com/apk/res/android\">"
                    + "<item android:color=\"" + path + "\"/></selector>"), ResourceNamespace.RES_AUTO);
        }
        return new RealParser(path, ResourceNamespace.RES_AUTO);
    }

    @Override
    public XmlPullParser createXmlParser() {
        KXmlParser p = new KXmlParser();
        try {
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return p;
    }
}
