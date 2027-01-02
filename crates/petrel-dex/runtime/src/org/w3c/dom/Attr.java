// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface Attr extends Node {
    String getName();
    boolean getSpecified();
    String getValue();
    void setValue(String value);
    Element getOwnerElement();
    TypeInfo getSchemaTypeInfo();
    boolean isId();
}
