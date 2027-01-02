// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.helpers;

import org.xml.sax.Locator;

public class LocatorImpl implements Locator {
    private String publicId, systemId;
    private int line, column;

    public LocatorImpl() {}

    public LocatorImpl(Locator other) {
        publicId = other.getPublicId();
        systemId = other.getSystemId();
        line = other.getLineNumber();
        column = other.getColumnNumber();
    }

    public String getPublicId() { return publicId; }
    public String getSystemId() { return systemId; }
    public int getLineNumber() { return line; }
    public int getColumnNumber() { return column; }
    public void setPublicId(String id) { publicId = id; }
    public void setSystemId(String id) { systemId = id; }
    public void setLineNumber(int line) { this.line = line; }
    public void setColumnNumber(int column) { this.column = column; }
}
