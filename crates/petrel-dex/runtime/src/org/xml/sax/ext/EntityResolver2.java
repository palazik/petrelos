// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.ext;

public interface EntityResolver2 extends org.xml.sax.EntityResolver {
    org.xml.sax.InputSource getExternalSubset(String name, String value) throws org.xml.sax.SAXException, java.io.IOException;
    org.xml.sax.InputSource resolveEntity(String name, String value, String more, String last) throws org.xml.sax.SAXException, java.io.IOException;
}
