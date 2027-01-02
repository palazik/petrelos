// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface DOMImplementation {
    boolean hasFeature(String name, String value);
    DocumentType createDocumentType(String name, String value, String more);
    Document createDocument(String space, String name, DocumentType documentType);
    Object getFeature(String name, String value);
}
