// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface NamedNodeMap {
    Node getNamedItem(String name);
    Node setNamedItem(Node node);
    Node removeNamedItem(String name);
    Node item(int index);
    int getLength();
    Node getNamedItemNS(String space, String name);
    Node setNamedItemNS(Node node);
    Node removeNamedItemNS(String space, String name);
}
