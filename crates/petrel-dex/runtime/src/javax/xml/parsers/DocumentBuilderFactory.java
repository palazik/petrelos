// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.parsers;

public abstract class DocumentBuilderFactory {
    private static final String FEATURES = "http://xml.org/sax/features/";
    private boolean spaces, checks, blanks, expand = true, notes, join;

    protected DocumentBuilderFactory() {}
    public static DocumentBuilderFactory newInstance(String name, ClassLoader from) { return newInstance(); }

    public static DocumentBuilderFactory newInstance() {
        return new DocumentBuilderFactory() {
            public DocumentBuilder newDocumentBuilder() throws ParserConfigurationException {
                if (isValidating()) throw new ParserConfigurationException("No validating DocumentBuilder implementation available");
                return new petrel.TreeReader(isNamespaceAware(), !isIgnoringComments(), isCoalescing());
            }

            public void setAttribute(String name, Object value) { throw new IllegalArgumentException(name); }
            public Object getAttribute(String name) { throw new IllegalArgumentException(name); }

            public void setFeature(String name, boolean on) throws ParserConfigurationException {
                if (name == null) throw new NullPointerException("name == null");
                if (name.equals(FEATURES + "namespaces")) setNamespaceAware(on);
                else if (name.equals(FEATURES + "validation")) setValidating(on);
                // Nothing outside of a document is ever read by itself, so these are as they should be.
                else if (!(on ? name.equals(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING) : name.startsWith(FEATURES + "external-"))) throw new ParserConfigurationException(name);
            }

            public boolean getFeature(String name) throws ParserConfigurationException {
                if (name.equals(FEATURES + "namespaces")) return isNamespaceAware();
                if (name.equals(FEATURES + "validation")) return isValidating();
                if (name.equals(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING)) return true;
                throw new ParserConfigurationException(name);
            }
        };
    }

    public abstract DocumentBuilder newDocumentBuilder() throws ParserConfigurationException;
    public abstract void setAttribute(String name, Object value) throws IllegalArgumentException;
    public abstract Object getAttribute(String name) throws IllegalArgumentException;
    public abstract void setFeature(String name, boolean on) throws ParserConfigurationException;
    public abstract boolean getFeature(String name) throws ParserConfigurationException;
    public void setNamespaceAware(boolean on) { spaces = on; }
    public boolean isNamespaceAware() { return spaces; }
    public void setValidating(boolean on) { checks = on; }
    public boolean isValidating() { return checks; }
    public void setIgnoringElementContentWhitespace(boolean on) { blanks = on; }
    public boolean isIgnoringElementContentWhitespace() { return blanks; }
    public void setExpandEntityReferences(boolean on) { expand = on; }
    public boolean isExpandEntityReferences() { return expand; }
    public void setIgnoringComments(boolean on) { notes = on; }
    public boolean isIgnoringComments() { return notes; }
    public void setCoalescing(boolean on) { join = on; }
    public boolean isCoalescing() { return join; }
    public void setXIncludeAware(boolean on) { if (on) throw new UnsupportedOperationException("XInclude"); }
    public boolean isXIncludeAware() { return false; }
}
