// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.xpath;

public class XPathException extends Exception {
    public XPathException(String message) {
        super(message);
        if (message == null) throw new NullPointerException("message can't be null");
    }

    public XPathException(Throwable cause) {
        super(cause);
        if (cause == null) throw new NullPointerException("cause can't be null");
    }
}
