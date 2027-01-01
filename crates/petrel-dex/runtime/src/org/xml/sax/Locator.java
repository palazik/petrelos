// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax;

public interface Locator {
    String getPublicId();
    String getSystemId();
    int getLineNumber();
    int getColumnNumber();
}
