// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml;

public final class XMLConstants {
    public static final String NULL_NS_URI = "", DEFAULT_NS_PREFIX = "", XML_NS_URI = "http://www.w3.org/XML/1998/namespace", XML_NS_PREFIX = "xml",
        XMLNS_ATTRIBUTE_NS_URI = "http://www.w3.org/2000/xmlns/", XMLNS_ATTRIBUTE = "xmlns", W3C_XML_SCHEMA_NS_URI = "http://www.w3.org/2001/XMLSchema",
        W3C_XML_SCHEMA_INSTANCE_NS_URI = "http://www.w3.org/2001/XMLSchema-instance", W3C_XPATH_DATATYPE_NS_URI = "http://www.w3.org/2003/11/xpath-datatypes",
        XML_DTD_NS_URI = "http://www.w3.org/TR/REC-xml", RELAXNG_NS_URI = "http://relaxng.org/ns/structure/1.0",
        FEATURE_SECURE_PROCESSING = "http://javax.xml.XMLConstants/feature/secure-processing",
        ACCESS_EXTERNAL_DTD = "http://javax.xml.XMLConstants/property/accessExternalDTD",
        ACCESS_EXTERNAL_SCHEMA = "http://javax.xml.XMLConstants/property/accessExternalSchema",
        ACCESS_EXTERNAL_STYLESHEET = "http://javax.xml.XMLConstants/property/accessExternalStylesheet";

    private XMLConstants() {}
}
