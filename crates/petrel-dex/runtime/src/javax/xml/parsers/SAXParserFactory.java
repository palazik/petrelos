// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.parsers;

import org.xml.sax.SAXException;

public abstract class SAXParserFactory {
    private boolean spaces, checks;
    protected SAXParserFactory() {}

    public static SAXParserFactory newInstance(String name, ClassLoader from) { return newInstance(); }

    public static SAXParserFactory newInstance() {
        return new SAXParserFactory() {
            private final petrel.SaxParser like = new petrel.SaxParser(false);

            public SAXParser newSAXParser() throws ParserConfigurationException, SAXException {
                if (isValidating()) throw new ParserConfigurationException("No validating SAXParser implementation available");
                petrel.SaxParser parser = new petrel.SaxParser(isNamespaceAware());
                for (String name : new String[] {"namespaces", "namespace-prefixes"}) parser.setFeature("http://xml.org/sax/features/" + name, like.getFeature("http://xml.org/sax/features/" + name));
                return parser;
            }

            public void setFeature(String name, boolean on) throws org.xml.sax.SAXNotRecognizedException, org.xml.sax.SAXNotSupportedException { like.setFeature(name, on); }
            public boolean getFeature(String name) throws org.xml.sax.SAXNotRecognizedException { return like.getFeature(name); }
        };
    }

    public abstract SAXParser newSAXParser() throws ParserConfigurationException, SAXException;
    public abstract void setFeature(String name, boolean on) throws ParserConfigurationException, org.xml.sax.SAXNotRecognizedException, org.xml.sax.SAXNotSupportedException;
    public abstract boolean getFeature(String name) throws ParserConfigurationException, org.xml.sax.SAXNotRecognizedException, org.xml.sax.SAXNotSupportedException;
    public void setNamespaceAware(boolean on) { spaces = on; }
    public boolean isNamespaceAware() { return spaces; }
    public void setValidating(boolean on) { checks = on; }
    public boolean isValidating() { return checks; }
    public void setXIncludeAware(boolean on) { if (on) throw new UnsupportedOperationException("XInclude"); }
    public boolean isXIncludeAware() { return false; }
}
