// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax;

public interface XMLFilter extends XMLReader {
    void setParent(XMLReader xMLReader);
    XMLReader getParent();
}
