// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import org.xmlpull.v1.XmlPullParser;

/** Attributes of XML that is only text. */
public final class PlainAttributes implements android.util.AttributeSet {
    private final XmlPullParser in;

    public PlainAttributes(XmlPullParser in) {
        this.in = in;
    }

    private int find(String space, String name) {
        for (int i = 0; i < in.getAttributeCount(); i++) {
            if (in.getAttributeName(i).equals(name) && (space == null || space.equals(in.getAttributeNamespace(i)))) return i;
        }
        return -1;
    }

    private String value(int index) { return index < 0 ? null : in.getAttributeValue(index); }

    public int getAttributeCount() { return in.getAttributeCount(); }
    public String getAttributeName(int index) { return in.getAttributeName(index); }
    public String getAttributeNamespace(int index) { return in.getAttributeNamespace(index); }
    public String getAttributeValue(int index) { return in.getAttributeValue(index); }
    public String getAttributeValue(String space, String name) { return in.getAttributeValue(space, name); }
    public String getPositionDescription() { return in.getPositionDescription(); }
    public int getAttributeNameResource(int index) { return 0; }
    public int getAttributeListValue(String space, String name, String[] options, int or) { return getAttributeListValue(find(space, name), options, or); }
    public boolean getAttributeBooleanValue(String space, String name, boolean or) { return getAttributeBooleanValue(find(space, name), or); }
    public int getAttributeResourceValue(String space, String name, int or) { return getAttributeResourceValue(find(space, name), or); }
    public int getAttributeIntValue(String space, String name, int or) { return getAttributeIntValue(find(space, name), or); }
    public int getAttributeUnsignedIntValue(String space, String name, int or) { return getAttributeIntValue(space, name, or); }
    public float getAttributeFloatValue(String space, String name, float or) { return getAttributeFloatValue(find(space, name), or); }
    public int getAttributeUnsignedIntValue(int index, int or) { return getAttributeIntValue(index, or); }

    public int getAttributeListValue(int index, String[] options, int or) {
        int at = java.util.Arrays.asList(options).indexOf(value(index));
        return at < 0 ? or : at;
    }

    public boolean getAttributeBooleanValue(int index, boolean or) { return value(index) == null ? or : value(index).equals("true"); }

    public int getAttributeResourceValue(int index, int or) {
        String value = value(index);
        return value == null || !value.startsWith("@") ? or : getNumber(value.substring(1), or);
    }

    public int getAttributeIntValue(int index, int or) { return value(index) == null ? or : getNumber(value(index), or); }

    private static int getNumber(String text, int or) {
        try {
            return Long.decode(text).intValue();
        } catch (NumberFormatException e) {
            return or;
        }
    }

    public float getAttributeFloatValue(int index, float or) {
        try {
            return value(index) == null ? or : Float.parseFloat(value(index));
        } catch (NumberFormatException e) {
            return or;
        }
    }

    public String getIdAttribute() { return getAttributeValue(null, "id"); }
    public String getClassAttribute() { return getAttributeValue(null, "class"); }
    public int getIdAttributeResourceValue(int or) { return getAttributeResourceValue(null, "id", or); }
    public int getStyleAttribute() { return getAttributeResourceValue(null, "style", 0); }
}
