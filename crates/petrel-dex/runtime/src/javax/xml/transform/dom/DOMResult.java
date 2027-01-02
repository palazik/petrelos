// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform.dom;

import org.w3c.dom.Node;

public class DOMResult implements javax.xml.transform.Result {
    public static final String FEATURE = "http://javax.xml.transform.dom.DOMResult/feature";
    private Node node, next;
    private String id;

    public DOMResult() {}

    public DOMResult(Node node) {
        this(node, null, null);
    }

    public DOMResult(Node node, String id) {
        this(node, null, id);
    }

    public DOMResult(Node node, Node next) {
        this(node, next, null);
    }

    public DOMResult(Node node, Node next, String id) {
        if (next != null && node == null) throw new IllegalArgumentException("Cannot create a DOMResult when the nextSibling is contained by the \"null\" node.");
        if (next != null && next.getParentNode() != node) throw new IllegalArgumentException("Cannot create a DOMResult when the nextSibling is not contained by the node.");
        this.node = node;
        this.next = next;
        this.id = id;
    }

    public void setNode(Node one) {
        if (next != null && (one == null || next.getParentNode() != one)) throw new IllegalArgumentException("the next sibling is not contained by the node");
        node = one;
    }

    public Node getNode() { return node; }

    public void setNextSibling(Node one) {
        if (one != null && node == null) throw new IllegalStateException("Cannot create a DOMResult when the nextSibling is contained by the \"null\" node.");
        if (one != null && one.getParentNode() != node) throw new IllegalArgumentException("the next sibling is not contained by the node");
        next = one;
    }

    public Node getNextSibling() { return next; }
    public void setSystemId(String id) { this.id = id; }
    public String getSystemId() { return id; }
}
