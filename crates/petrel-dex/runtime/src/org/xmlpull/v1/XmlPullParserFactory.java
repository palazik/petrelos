// SPDX-License-Identifier: GPL-3.0-or-later
package org.xmlpull.v1;

public class XmlPullParserFactory {
    public static XmlPullParserFactory newInstance() { return new XmlPullParserFactory(); }
    public void setFeature(String name, boolean on) {}
    public void setNamespaceAware(boolean on) {}
    public boolean isNamespaceAware() { return true; }
    public void setValidating(boolean on) {}
    public XmlPullParser newPullParser() { return new petrel.TextXml(); }
    public XmlSerializer newSerializer() { return new petrel.XmlWriter(); }
}
