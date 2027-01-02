// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.xpath;

public class XPathFunctionException extends XPathExpressionException {
    public XPathFunctionException(String message) {
        super(message);
    }

    public XPathFunctionException(Throwable cause) {
        super(cause);
    }
}
