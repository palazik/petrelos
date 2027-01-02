// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.xpath;

public interface XPathFunctionResolver {
    XPathFunction resolveFunction(javax.xml.namespace.QName name, int index);
}
