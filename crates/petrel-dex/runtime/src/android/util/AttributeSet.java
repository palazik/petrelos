// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public interface AttributeSet {
    int getAttributeCount();
    String getAttributeName(int index);
    String getAttributeValue(int index);
    String getAttributeValue(String space, String name);
    String getPositionDescription();
    int getAttributeNameResource(int index);
    int getAttributeListValue(String space, String name, String[] options, int or);
    boolean getAttributeBooleanValue(String space, String name, boolean or);
    int getAttributeResourceValue(String space, String name, int or);
    int getAttributeIntValue(String space, String name, int or);
    int getAttributeUnsignedIntValue(String space, String name, int or);
    float getAttributeFloatValue(String space, String name, float or);
    int getAttributeListValue(int index, String[] options, int or);
    boolean getAttributeBooleanValue(int index, boolean or);
    int getAttributeResourceValue(int index, int or);
    int getAttributeIntValue(int index, int or);
    int getAttributeUnsignedIntValue(int index, int or);
    float getAttributeFloatValue(int index, float or);
    String getIdAttribute();
    String getClassAttribute();
    int getIdAttributeResourceValue(int or);
    int getStyleAttribute();
    default String getAttributeNamespace(int index) { return null; }
}
