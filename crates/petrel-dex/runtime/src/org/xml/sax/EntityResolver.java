// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax;

public interface EntityResolver {
    InputSource resolveEntity(String publicId, String systemId) throws SAXException, java.io.IOException;
}
