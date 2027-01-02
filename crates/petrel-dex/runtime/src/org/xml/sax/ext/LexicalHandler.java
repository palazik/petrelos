// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.ext;

public interface LexicalHandler {
    void startDTD(String name, String value, String more) throws org.xml.sax.SAXException;
    void endDTD() throws org.xml.sax.SAXException;
    void startEntity(String name) throws org.xml.sax.SAXException;
    void endEntity(String name) throws org.xml.sax.SAXException;
    void startCDATA() throws org.xml.sax.SAXException;
    void endCDATA() throws org.xml.sax.SAXException;
    void comment(char[] text, int index, int count) throws org.xml.sax.SAXException;
}
