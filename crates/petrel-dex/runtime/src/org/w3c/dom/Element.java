// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface Element extends Node {
    String getTagName();
    String getAttribute(String name);
    void setAttribute(String name, String value);
    void removeAttribute(String name);
    Attr getAttributeNode(String name);
    Attr setAttributeNode(Attr attribute);
    Attr removeAttributeNode(Attr attribute);
    NodeList getElementsByTagName(String name);
    String getAttributeNS(String space, String name);
    void setAttributeNS(String space, String name, String value);
    void removeAttributeNS(String space, String name);
    Attr getAttributeNodeNS(String space, String name);
    Attr setAttributeNodeNS(Attr attribute);
    NodeList getElementsByTagNameNS(String space, String name);
    boolean hasAttribute(String name);
    boolean hasAttributeNS(String space, String name);
    TypeInfo getSchemaTypeInfo();
    void setIdAttribute(String value, boolean on);
    void setIdAttributeNS(String space, String name, boolean on);
    void setIdAttributeNode(Attr attribute, boolean on);
}
