// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import org.w3c.dom.DOMImplementation;
import org.w3c.dom.Document;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/** Reads documents into trees. */
public final class TreeReader extends javax.xml.parsers.DocumentBuilder {
    private final boolean spaces, notes, join;
    private EntityResolver resolver;
    private ErrorHandler errors;

    public TreeReader(boolean spaces, boolean notes, boolean join) {
        this.spaces = spaces;
        this.notes = notes;
        this.join = join;
    }

    public Document parse(InputSource from) throws SAXException, IOException {
        if (from == null) throw new IllegalArgumentException("InputSource cannot be null");
        SaxParser parser = new SaxParser(spaces);
        Document out = Dom.document();
        out.setDocumentURI(from.getSystemId());
        Dom.Builder builder = new Dom.Builder(out, null, parser.parser, spaces, notes, join);
        parser.setFeature("http://xml.org/sax/features/namespaces", spaces);
        parser.setFeature("http://xml.org/sax/features/namespace-prefixes", true);
        parser.setContentHandler(builder);
        parser.setProperty("http://xml.org/sax/properties/lexical-handler", builder);
        parser.setEntityResolver(resolver);
        parser.setErrorHandler(errors != null ? errors : new org.xml.sax.helpers.DefaultHandler() {
            public void fatalError(SAXParseException e) { System.err.println("[Fatal Error] :" + e.getLineNumber() + ":" + e.getColumnNumber() + ": " + e.getMessage()); }
        });
        parser.parse(from);
        return out;
    }

    public void reset() {
        resolver = null;
        errors = null;
    }

    public boolean isNamespaceAware() { return spaces; }
    public boolean isValidating() { return false; }
    public void setEntityResolver(EntityResolver one) { resolver = one; }
    public void setErrorHandler(ErrorHandler one) { errors = one; }
    public Document newDocument() { return Dom.document(); }
    public DOMImplementation getDOMImplementation() { return Dom.ONLY; }
}
