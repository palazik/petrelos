// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.ext;

import java.io.IOException;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class DefaultHandler2 extends org.xml.sax.helpers.DefaultHandler implements LexicalHandler, DeclHandler, EntityResolver2 {
    public void startCDATA() throws SAXException {}
    public void endCDATA() throws SAXException {}
    public void startDTD(String name, String publicId, String systemId) throws SAXException {}
    public void endDTD() throws SAXException {}
    public void startEntity(String name) throws SAXException {}
    public void endEntity(String name) throws SAXException {}
    public void comment(char[] text, int start, int count) throws SAXException {}
    public void attributeDecl(String element, String name, String type, String mode, String value) throws SAXException {}
    public void elementDecl(String name, String model) throws SAXException {}
    public void externalEntityDecl(String name, String publicId, String systemId) throws SAXException {}
    public void internalEntityDecl(String name, String value) throws SAXException {}
    public InputSource getExternalSubset(String name, String base) throws SAXException, IOException { return null; }
    public InputSource resolveEntity(String name, String publicId, String base, String systemId) throws SAXException, IOException { return null; }
    public InputSource resolveEntity(String publicId, String systemId) throws SAXException, IOException { return resolveEntity(null, publicId, null, systemId); }
}
