// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.ext;

public interface DeclHandler {
    void elementDecl(String name, String value) throws org.xml.sax.SAXException;
    void attributeDecl(String name, String value, String more, String last, String other) throws org.xml.sax.SAXException;
    void internalEntityDecl(String name, String value) throws org.xml.sax.SAXException;
    void externalEntityDecl(String name, String value, String more) throws org.xml.sax.SAXException;
}
