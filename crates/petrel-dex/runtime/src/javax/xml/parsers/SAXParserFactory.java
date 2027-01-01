// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.parsers;

import org.xml.sax.SAXException;

public abstract class SAXParserFactory {
    private boolean spaces, checks;
    protected SAXParserFactory() {}

    public static SAXParserFactory newInstance() {
        return new SAXParserFactory() {
            public SAXParser newSAXParser() { return new petrel.SaxParser(isNamespaceAware()); }
            public void setFeature(String name, boolean on) {}
            public boolean getFeature(String name) { return false; }
        };
    }

    public abstract SAXParser newSAXParser() throws ParserConfigurationException, SAXException;
    public abstract void setFeature(String name, boolean on) throws ParserConfigurationException, org.xml.sax.SAXNotRecognizedException, org.xml.sax.SAXNotSupportedException;
    public abstract boolean getFeature(String name) throws ParserConfigurationException, org.xml.sax.SAXNotRecognizedException, org.xml.sax.SAXNotSupportedException;
    public void setNamespaceAware(boolean on) { spaces = on; }
    public boolean isNamespaceAware() { return spaces; }
    public void setValidating(boolean on) { checks = on; }
    public boolean isValidating() { return checks; }
}
