// SPDX-License-Identifier: GPL-3.0-or-later
package org.xmlpull.v1;

public class XmlPullParserFactory {
    public static final String PROPERTY_NAME = "org.xmlpull.v1.XmlPullParserFactory";
    protected final java.util.HashMap<String, Boolean> features = new java.util.HashMap<>();

    protected XmlPullParserFactory() {}
    public static XmlPullParserFactory newInstance() throws XmlPullParserException { return new XmlPullParserFactory(); }
    public static XmlPullParserFactory newInstance(String names, Class from) throws XmlPullParserException { return newInstance(); }
    public void setFeature(String name, boolean on) throws XmlPullParserException { features.put(name, on); }
    public boolean getFeature(String name) { return Boolean.TRUE.equals(features.get(name)); }
    public void setNamespaceAware(boolean on) { features.put(XmlPullParser.FEATURE_PROCESS_NAMESPACES, on); }
    public boolean isNamespaceAware() { return getFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES); }
    public void setValidating(boolean on) { features.put(XmlPullParser.FEATURE_VALIDATION, on); }
    public boolean isValidating() { return getFeature(XmlPullParser.FEATURE_VALIDATION); }

    public XmlPullParser newPullParser() throws XmlPullParserException {
        XmlPullParser parser = new petrel.TextXml();
        for (java.util.Map.Entry<String, Boolean> one : features.entrySet()) if (one.getValue()) parser.setFeature(one.getKey(), true);
        return parser;
    }

    public XmlSerializer newSerializer() throws XmlPullParserException { return new petrel.XmlWriter(); }
}
