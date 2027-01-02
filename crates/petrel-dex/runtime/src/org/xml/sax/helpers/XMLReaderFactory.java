// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.helpers;

import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;

public final class XMLReaderFactory {
    private XMLReaderFactory() {}
    public static XMLReader createXMLReader() throws SAXException { return new petrel.SaxParser(true); }

    public static XMLReader createXMLReader(String name) throws SAXException {
        try {
            return (XMLReader) Class.forName(name).newInstance();
        } catch (ReflectiveOperationException | ClassCastException e) {
            throw new SAXException("SAX2 driver class " + name + " not found", e instanceof Exception ? (Exception) e : null);
        }
    }
}
