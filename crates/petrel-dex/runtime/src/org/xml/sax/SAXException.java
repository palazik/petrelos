// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax;

public class SAXException extends Exception {
    private final Exception inner;

    public SAXException() {
        inner = null;
    }

    public SAXException(String message) {
        super(message);
        inner = null;
    }

    public SAXException(Exception e) {
        this(null, e);
    }

    public SAXException(String message, Exception e) {
        super(message, e);
        inner = e;
    }

    public String getMessage() { return super.getMessage() == null && inner != null ? inner.getMessage() : super.getMessage(); }
    public Exception getException() { return inner; }
}
