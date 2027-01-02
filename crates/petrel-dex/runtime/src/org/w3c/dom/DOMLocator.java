// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface DOMLocator {
    int getLineNumber();
    int getColumnNumber();
    int getByteOffset();
    int getUtf16Offset();
    Node getRelatedNode();
    String getUri();
}
