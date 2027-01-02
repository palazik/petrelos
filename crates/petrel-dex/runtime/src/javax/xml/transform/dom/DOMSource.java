// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform.dom;

import org.w3c.dom.Node;

public class DOMSource implements javax.xml.transform.Source {
    public static final String FEATURE = "http://javax.xml.transform.dom.DOMSource/feature";
    private Node node;
    private String id;

    public DOMSource() {}

    public DOMSource(Node node) {
        this.node = node;
    }

    public DOMSource(Node node, String id) {
        this.node = node;
        this.id = id;
    }

    public void setNode(Node one) { node = one; }
    public Node getNode() { return node; }
    public void setSystemId(String id) { this.id = id; }
    public String getSystemId() { return id; }
}
