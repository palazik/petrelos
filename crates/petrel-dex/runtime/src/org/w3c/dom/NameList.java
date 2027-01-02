// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface NameList {
    String getName(int index);
    String getNamespaceURI(int index);
    int getLength();
    boolean contains(String name);
    boolean containsNS(String space, String name);
}
