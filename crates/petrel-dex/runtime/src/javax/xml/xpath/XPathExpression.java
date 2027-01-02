// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.xpath;

public interface XPathExpression {
    Object evaluate(Object value, javax.xml.namespace.QName name) throws XPathExpressionException;
    String evaluate(Object value) throws XPathExpressionException;
    Object evaluate(org.xml.sax.InputSource from, javax.xml.namespace.QName name) throws XPathExpressionException;
    String evaluate(org.xml.sax.InputSource from) throws XPathExpressionException;
}
