// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.xpath;

import javax.xml.namespace.QName;

public class XPathConstants {
    private static final String SPACE = "http://www.w3.org/1999/XSL/Transform";
    public static final QName NUMBER = new QName(SPACE, "NUMBER"), STRING = new QName(SPACE, "STRING"), BOOLEAN = new QName(SPACE, "BOOLEAN"),
        NODESET = new QName(SPACE, "NODESET"), NODE = new QName(SPACE, "NODE");
    public static final String DOM_OBJECT_MODEL = "http://java.sun.com/jaxp/xpath/dom";

    private XPathConstants() {}
}
