// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface Document extends Node {
    DocumentType getDoctype();
    DOMImplementation getImplementation();
    Element getDocumentElement();
    Element createElement(String name);
    DocumentFragment createDocumentFragment();
    Text createTextNode(String name);
    Comment createComment(String name);
    CDATASection createCDATASection(String name);
    ProcessingInstruction createProcessingInstruction(String name, String value);
    Attr createAttribute(String name);
    EntityReference createEntityReference(String name);
    NodeList getElementsByTagName(String name);
    Node importNode(Node node, boolean deep);
    Element createElementNS(String space, String name);
    Attr createAttributeNS(String space, String name);
    NodeList getElementsByTagNameNS(String space, String name);
    Element getElementById(String name);
    String getInputEncoding();
    String getXmlEncoding();
    boolean getXmlStandalone();
    void setXmlStandalone(boolean on);
    String getXmlVersion();
    void setXmlVersion(String value);
    boolean getStrictErrorChecking();
    void setStrictErrorChecking(boolean on);
    String getDocumentURI();
    void setDocumentURI(String value);
    Node adoptNode(Node node);
    DOMConfiguration getDomConfig();
    void normalizeDocument();
    Node renameNode(Node node, String space, String name);
}
