// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface DocumentType extends Node {
    String getName();
    NamedNodeMap getEntities();
    NamedNodeMap getNotations();
    String getPublicId();
    String getSystemId();
    String getInternalSubset();
}
