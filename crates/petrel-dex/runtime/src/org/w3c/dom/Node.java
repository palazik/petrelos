// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface Node {
    short ELEMENT_NODE = 1, ATTRIBUTE_NODE = 2, TEXT_NODE = 3, CDATA_SECTION_NODE = 4, ENTITY_REFERENCE_NODE = 5, ENTITY_NODE = 6,
        PROCESSING_INSTRUCTION_NODE = 7, COMMENT_NODE = 8, DOCUMENT_NODE = 9, DOCUMENT_TYPE_NODE = 10, DOCUMENT_FRAGMENT_NODE = 11,
        NOTATION_NODE = 12, DOCUMENT_POSITION_DISCONNECTED = 1, DOCUMENT_POSITION_PRECEDING = 2, DOCUMENT_POSITION_FOLLOWING = 4,
        DOCUMENT_POSITION_CONTAINS = 8, DOCUMENT_POSITION_CONTAINED_BY = 16, DOCUMENT_POSITION_IMPLEMENTATION_SPECIFIC = 32;
    String getNodeName();
    String getNodeValue();
    void setNodeValue(String value);
    short getNodeType();
    Node getParentNode();
    NodeList getChildNodes();
    Node getFirstChild();
    Node getLastChild();
    Node getPreviousSibling();
    Node getNextSibling();
    NamedNodeMap getAttributes();
    Document getOwnerDocument();
    Node insertBefore(Node node, Node other);
    Node replaceChild(Node node, Node other);
    Node removeChild(Node node);
    Node appendChild(Node node);
    boolean hasChildNodes();
    Node cloneNode(boolean deep);
    void normalize();
    boolean isSupported(String name, String value);
    String getNamespaceURI();
    String getPrefix();
    void setPrefix(String value);
    String getLocalName();
    boolean hasAttributes();
    String getBaseURI();
    short compareDocumentPosition(Node node);
    String getTextContent();
    void setTextContent(String value);
    boolean isSameNode(Node node);
    String lookupPrefix(String space);
    boolean isDefaultNamespace(String space);
    String lookupNamespaceURI(String name);
    boolean isEqualNode(Node node);
    Object getFeature(String name, String value);
    Object setUserData(String value, Object value2, UserDataHandler userDataHandler);
    Object getUserData(String name);
}
