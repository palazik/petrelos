// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface UserDataHandler {
    short NODE_CLONED = 1, NODE_IMPORTED = 2, NODE_DELETED = 3, NODE_RENAMED = 4, NODE_ADOPTED = 5;
    void handle(short kind, String name, Object value, Node node, Node other);
}
