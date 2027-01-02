// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.xpath;

public interface XPath {
    void reset();
    void setXPathVariableResolver(XPathVariableResolver xPathVariableResolver);
    XPathVariableResolver getXPathVariableResolver();
    void setXPathFunctionResolver(XPathFunctionResolver xPathFunctionResolver);
    XPathFunctionResolver getXPathFunctionResolver();
    void setNamespaceContext(javax.xml.namespace.NamespaceContext namespaceContext);
    javax.xml.namespace.NamespaceContext getNamespaceContext();
    XPathExpression compile(String name) throws XPathExpressionException;
    Object evaluate(String name, Object value, javax.xml.namespace.QName name2) throws XPathExpressionException;
    String evaluate(String name, Object value) throws XPathExpressionException;
    Object evaluate(String name, org.xml.sax.InputSource from, javax.xml.namespace.QName name2) throws XPathExpressionException;
    String evaluate(String name, org.xml.sax.InputSource from) throws XPathExpressionException;
}
