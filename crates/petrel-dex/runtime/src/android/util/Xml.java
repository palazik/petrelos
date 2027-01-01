// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlSerializer;

public class Xml {
    public static final String FEATURE_RELAXED = "http://xmlpull.org/v1/doc/features.html#relaxed";

    public enum Encoding { US_ASCII, UTF_8, UTF_16, ISO_8859_1 }

    private Xml() {}

    public static XmlPullParser newPullParser() {
        petrel.TextXml parser = new petrel.TextXml();
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
        return parser;
    }

    public static XmlSerializer newSerializer() { return new petrel.XmlWriter(); }

    public static AttributeSet asAttributeSet(XmlPullParser parser) {
        return parser instanceof AttributeSet ? (AttributeSet) parser : new petrel.PlainAttributes(parser);
    }
}
