// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.xpath;

public interface XPathFunction {
    Object evaluate(java.util.List<?> list) throws XPathFunctionException;
}
