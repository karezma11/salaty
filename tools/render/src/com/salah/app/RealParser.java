package com.salah.app;

import com.android.ide.common.rendering.api.ILayoutPullParser;
import com.android.ide.common.rendering.api.ResourceNamespace;

import org.kxml2.io.KXmlParser;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;

/** A text XML file (layout, drawable, colour …) as layoutlib wants it. */
final class RealParser extends KXmlParser implements ILayoutPullParser {

    private final ResourceNamespace ns;

    RealParser(Reader xml, ResourceNamespace ns) {
        this.ns = ns;
        try {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
            setInput(xml);
        } catch (XmlPullParserException e) {
            throw new RuntimeException(e);
        }
    }

    RealParser(String path, ResourceNamespace ns) {
        this.ns = ns;
        try {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
            setInput(new ByteArrayInputStream(Files.readAllBytes(new File(path).toPath())), "UTF-8");
        } catch (XmlPullParserException | IOException e) {
            throw new RuntimeException(path, e);
        }
    }

    @Override
    public Object getViewCookie() {
        return null;
    }

    @Override
    public ResourceNamespace getLayoutNamespace() {
        return ns;
    }
}
