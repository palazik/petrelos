// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.io.InputStream;
import org.xml.sax.ContentHandler;
import org.xml.sax.DTDHandler;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.SAXNotRecognizedException;
import org.xml.sax.SAXNotSupportedException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;
import org.xml.sax.ext.DeclHandler;
import org.xml.sax.ext.LexicalHandler;
import org.xml.sax.helpers.AttributesImpl;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Reads XML for those who want to be told. */
public final class SaxParser extends javax.xml.parsers.SAXParser implements XMLReader, Locator {
    private static final String FEATURES = "http://xml.org/sax/features/", PROPERTIES = "http://xml.org/sax/properties/";

    private final boolean aware;
    private boolean spaces = true, declares;
    private ContentHandler to;
    private ErrorHandler errors;
    private DTDHandler types;
    private EntityResolver entities;
    private LexicalHandler lexical;
    private DeclHandler declarations;
    private InputSource from;
    TextXml parser = new TextXml();

    public SaxParser(boolean aware) { this.aware = aware; }
    public XMLReader getXMLReader() { return this; }
    public boolean isNamespaceAware() { return aware; }
    public boolean isValidating() { return false; }

    public boolean getFeature(String name) throws SAXNotRecognizedException {
        if (name.equals(FEATURES + "namespaces")) return spaces;
        if (name.equals(FEATURES + "namespace-prefixes")) return declares;
        if (name.equals(FEATURES + "string-interning") || name.startsWith(FEATURES + "external-") || name.equals(FEATURES + "validation")) return false;
        throw new SAXNotRecognizedException(name);
    }

    public void setFeature(String name, boolean on) throws SAXNotRecognizedException, SAXNotSupportedException {
        if (name.equals(FEATURES + "namespaces")) spaces = on;
        else if (name.equals(FEATURES + "namespace-prefixes")) declares = on;
        else if (on && getFeature(name) != on) throw new SAXNotSupportedException(name);
        else if (!on) getFeature(name);
    }

    public Object getProperty(String name) throws SAXNotRecognizedException {
        if (name.equals(PROPERTIES + "lexical-handler")) return lexical;
        if (name.equals(PROPERTIES + "declaration-handler")) return declarations;
        throw new SAXNotRecognizedException(name);
    }

    public void setProperty(String name, Object value) throws SAXNotRecognizedException, SAXNotSupportedException {
        if (name.equals(PROPERTIES + "lexical-handler") && (value == null || value instanceof LexicalHandler)) lexical = (LexicalHandler) value;
        else if (name.equals(PROPERTIES + "declaration-handler") && (value == null || value instanceof DeclHandler)) declarations = (DeclHandler) value;
        else if (name.startsWith(PROPERTIES)) throw new SAXNotSupportedException(name);
        else throw new SAXNotRecognizedException(name);
    }

    public void reset() {
        to = null;
        errors = null;
        types = null;
        entities = null;
        lexical = null;
        declarations = null;
    }

    public void setEntityResolver(EntityResolver one) { entities = one; }
    public EntityResolver getEntityResolver() { return entities; }
    public void setDTDHandler(DTDHandler one) { types = one; }
    public DTDHandler getDTDHandler() { return types; }
    public void setContentHandler(ContentHandler one) { to = one; }
    public ContentHandler getContentHandler() { return to; }
    public void setErrorHandler(ErrorHandler one) { errors = one; }
    public ErrorHandler getErrorHandler() { return errors; }
    public void parse(String uri) throws IOException, SAXException { parse(new InputSource(uri)); }

    public String getPublicId() { return from == null ? null : from.getPublicId(); }
    public String getSystemId() { return from == null ? null : from.getSystemId(); }
    public int getLineNumber() { return parser.getLineNumber(); }
    public int getColumnNumber() { return parser.getColumnNumber(); }

    private static void give(XmlPullParser parser, InputSource from) throws IOException, XmlPullParserException {
        if (from.getCharacterStream() != null) {
            parser.setInput(from.getCharacterStream());
        } else if (from.getByteStream() != null) {
            parser.setInput(from.getByteStream(), from.getEncoding());
        } else {
            String id = from.getSystemId();
            if (id == null) throw new IOException("the input has no stream, no reader and no address");
            try (InputStream own = id.startsWith("/") ? new java.io.FileInputStream(id) : new java.net.URL(id).openStream()) {
                parser.setInput(own, from.getEncoding());
            }
        }
    }

    /** What stands in another document. Only the app's own resolver may bring that. */
    private String outside(TextXml.Entity one) {
        try {
            InputSource found = entities == null ? null : entities.resolveEntity(one.publicId, one.systemId);
            if (found == null) {
                if (to != null) to.skippedEntity(one.name);
                return null;
            }
            java.io.Reader in = found.getCharacterStream();
            if (in == null && found.getByteStream() == null) return null;
            if (in == null) in = new java.io.InputStreamReader(found.getByteStream(), found.getEncoding() == null ? "UTF-8" : found.getEncoding());
            StringBuilder out = new StringBuilder();
            for (int c; (c = in.read()) >= 0; ) out.append((char) c);
            return out.toString();
        } catch (IOException | SAXException e) {
            return null;
        }
    }

    public void parse(InputSource from) throws IOException, SAXException {
        this.from = from;
        ContentHandler to = this.to == null ? new org.xml.sax.helpers.DefaultHandler() : this.to;
        try {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, spaces);
            parser.declares = declares;
            parser.strict = true;
            parser.outside = this::outside;
            to.setDocumentLocator(this);
            give(parser, from);
            to.startDocument();
            while (one(to)) { }
            to.endDocument();
        } catch (XmlPullParserException e) {
            SAXParseException out = new SAXParseException(e.getMessage(), this, e);
            if (errors != null) errors.fatalError(out);
            throw out;
        }
    }

    private boolean one(ContentHandler to) throws SAXException, XmlPullParserException {
        int kind = parser.step(false), depth = parser.getDepth();
        String text = parser.getText();
        switch (kind) {
            case XmlPullParser.END_DOCUMENT: return false;
            case XmlPullParser.START_TAG: {
                for (int i = parser.getNamespaceCount(depth - 1); i < parser.getNamespaceCount(depth); i++) to.startPrefixMapping(none(parser.getNamespacePrefix(i)), parser.getNamespaceUri(i));
                AttributesImpl all = new AttributesImpl();
                for (int i = 0; i < parser.getAttributeCount(); i++) {
                    String name = parser.getAttributeName(i), prefix = parser.getAttributePrefix(i);
                    all.addAttribute(parser.getAttributeNamespace(i), spaces ? name : "", prefix == null ? name : prefix + ":" + name, parser.getAttributeType(i), parser.getAttributeValue(i));
                }
                to.startElement(parser.getNamespace(), spaces ? parser.getName() : "", parser.fullName(), all);
                break;
            }
            case XmlPullParser.END_TAG:
                to.endElement(parser.getNamespace(), spaces ? parser.getName() : "", parser.fullName());
                for (int i = parser.getNamespaceCount(depth) - 1; i >= parser.getNamespaceCount(depth - 1); i--) to.endPrefixMapping(none(parser.getNamespacePrefix(i)));
                break;
            case XmlPullParser.TEXT: to.characters(text.toCharArray(), 0, text.length()); break;
            case XmlPullParser.CDSECT:
                if (lexical != null) lexical.startCDATA();
                to.characters(text.toCharArray(), 0, text.length());
                if (lexical != null) lexical.endCDATA();
                break;
            case XmlPullParser.COMMENT:
                if (lexical != null) lexical.comment(text.toCharArray(), 0, text.length());
                break;
            case XmlPullParser.PROCESSING_INSTRUCTION: {
                int end = 0;
                while (end < text.length() && text.charAt(end) > ' ') end++;
                int start = end;
                while (start < text.length() && text.charAt(start) <= ' ') start++;
                to.processingInstruction(text.substring(0, end), text.substring(start));
                break;
            }
            case XmlPullParser.DOCDECL:
                if (lexical != null) lexical.startDTD(parser.rootName, parser.publicId, parser.systemId);
                for (TextXml.Entity one : parser.entities.values()) {
                    if (one.notation != null && types != null) types.unparsedEntityDecl(one.name, one.publicId, one.systemId, one.notation);
                    if (declarations != null && one.value != null) declarations.internalEntityDecl(one.name, one.value);
                    if (declarations != null && one.value == null && one.notation == null) declarations.externalEntityDecl(one.name, one.publicId, one.systemId);
                }
                if (lexical != null) lexical.endDTD();
                break;
        }
        return true;
    }

    private static String none(String text) { return text == null ? "" : text; }
}
