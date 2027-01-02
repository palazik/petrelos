// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.util.HashMap;
import java.util.Properties;
import javax.xml.transform.*;
import javax.xml.transform.dom.DOMResult;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.sax.SAXResult;
import javax.xml.transform.sax.SAXSource;
import javax.xml.transform.sax.TemplatesHandler;
import javax.xml.transform.sax.TransformerHandler;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.Attributes;
import org.xml.sax.ContentHandler;
import org.xml.sax.InputSource;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.XMLFilter;
import org.xml.sax.XMLReader;
import org.xml.sax.ext.LexicalHandler;
import org.xml.sax.helpers.AttributesImpl;

/** Brings documents from one form into another: trees, text and events. There are no stylesheets. */
public final class Transforms extends javax.xml.transform.sax.SAXTransformerFactory {
    private URIResolver resolver;
    private ErrorListener errors;

    private static TransformerConfigurationException none() { return new TransformerConfigurationException("stylesheets (XSLT) are not supported"); }
    public Transformer newTransformer() { return new Same(); }
    public Transformer newTransformer(Source sheet) throws TransformerConfigurationException { throw none(); }
    public Templates newTemplates(Source sheet) throws TransformerConfigurationException { throw none(); }
    public Source getAssociatedStylesheet(Source from, String media, String title, String charset) throws TransformerConfigurationException { throw none(); }
    public TransformerHandler newTransformerHandler(Source sheet) throws TransformerConfigurationException { throw none(); }
    public TransformerHandler newTransformerHandler(Templates sheet) throws TransformerConfigurationException { throw none(); }
    public TemplatesHandler newTemplatesHandler() throws TransformerConfigurationException { throw none(); }
    public XMLFilter newXMLFilter(Source sheet) throws TransformerConfigurationException { throw none(); }
    public XMLFilter newXMLFilter(Templates sheet) throws TransformerConfigurationException { throw none(); }
    public TransformerHandler newTransformerHandler() { return new Handler(new Same()); }
    public void setURIResolver(URIResolver one) { resolver = one; }
    public URIResolver getURIResolver() { return resolver; }
    public void setErrorListener(ErrorListener one) { errors = one; }
    public ErrorListener getErrorListener() { return errors; }
    public void setAttribute(String name, Object value) { throw new IllegalArgumentException("Not supported: " + name); }
    public Object getAttribute(String name) { throw new IllegalArgumentException("Not supported: " + name); }

    public void setFeature(String name, boolean on) throws TransformerConfigurationException {
        if (!name.equals(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING)) throw new TransformerConfigurationException("Cannot set the feature '" + name + "' on this TransformerFactory.");
    }

    public boolean getFeature(String name) {
        return name.equals(DOMResult.FEATURE) || name.equals(DOMSource.FEATURE) || name.equals(SAXResult.FEATURE) || name.equals(SAXSource.FEATURE)
            || name.equals(StreamResult.FEATURE) || name.equals(StreamSource.FEATURE) || name.equals(FEATURE) || name.equals(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING);
    }

    /** Who is told of everything, and what has to be closed after that. */
    private static final class Sink {
        ContentHandler to;
        LexicalHandler lexical;
        java.io.Closeable own;
    }

    /** Brings a document somewhere else, as it is. */
    private static final class Same extends Transformer {
        private static final String AMOUNT = "indent-amount";
        private final Properties said = new Properties();
        private final HashMap<String, Object> parameters = new HashMap<>();
        private URIResolver resolver;
        private ErrorListener errors = new ErrorListener() {
            public void warning(TransformerException e) { System.err.println(e.getMessageAndLocation()); }
            public void error(TransformerException e) throws TransformerException { throw e; }
            public void fatalError(TransformerException e) throws TransformerException { throw e; }
        };

        public void reset() {
            said.clear();
            parameters.clear();
        }

        public void setParameter(String name, Object value) { parameters.put(name, value); }
        public Object getParameter(String name) { return parameters.get(name); }
        public void clearParameters() { parameters.clear(); }
        public void setURIResolver(URIResolver one) { resolver = one; }
        public URIResolver getURIResolver() { return resolver; }
        public ErrorListener getErrorListener() { return errors; }

        public void setErrorListener(ErrorListener one) {
            if (one == null) throw new IllegalArgumentException("ErrorListener");
            errors = one;
        }

        private static String known(String name) {
            boolean good = name.startsWith("{") || (" " + String.join(" ", OutputKeys.METHOD, OutputKeys.VERSION, OutputKeys.ENCODING, OutputKeys.OMIT_XML_DECLARATION, OutputKeys.STANDALONE,
                OutputKeys.DOCTYPE_PUBLIC, OutputKeys.DOCTYPE_SYSTEM, OutputKeys.CDATA_SECTION_ELEMENTS, OutputKeys.INDENT, OutputKeys.MEDIA_TYPE) + " ").contains(" " + name + " ");
            if (!good) throw new IllegalArgumentException("output property not recognized: " + name);
            return name;
        }

        public void setOutputProperties(Properties all) {
            said.clear();
            if (all != null) for (String name : all.stringPropertyNames()) said.put(known(name), all.getProperty(name));
        }

        public Properties getOutputProperties() {
            Properties out = new Properties();
            for (String name : new String[] {OutputKeys.METHOD, OutputKeys.VERSION, OutputKeys.ENCODING, OutputKeys.OMIT_XML_DECLARATION, OutputKeys.INDENT, OutputKeys.MEDIA_TYPE}) out.put(name, getOutputProperty(name));
            out.putAll(said);
            return out;
        }

        public void setOutputProperty(String name, String value) { said.put(known(name), value); }

        public String getOutputProperty(String name) {
            String found = said.getProperty(known(name));
            if (found != null) return found;
            switch (name) {
                case OutputKeys.METHOD: return "xml";
                case OutputKeys.VERSION: return "1.0";
                case OutputKeys.ENCODING: return "UTF-8";
                case OutputKeys.OMIT_XML_DECLARATION: case OutputKeys.INDENT: return "no";
                case OutputKeys.MEDIA_TYPE: return "text/xml";
                default: return null;
            }
        }

        private int amount() {
            for (String name : said.stringPropertyNames()) if (name.endsWith("}" + AMOUNT)) return Integer.parseInt(said.getProperty(name).trim());
            return 0;
        }

        Sink sink(Result to, boolean alone) throws IOException {
            Sink out = new Sink();
            if (to instanceof DOMResult) {
                DOMResult result = (DOMResult) to;
                if (result.getNode() == null) result.setNode(Dom.document());
                Dom.Builder builder = new Dom.Builder(result.getNode(), result.getNextSibling(), null, true, true, false);
                out.to = builder;
                out.lexical = builder;
            } else if (to instanceof SAXResult) {
                out.to = ((SAXResult) to).getHandler();
                out.lexical = ((SAXResult) to).getLexicalHandler();
                if (out.lexical == null && out.to instanceof LexicalHandler) out.lexical = (LexicalHandler) out.to;
            } else if (to instanceof StreamResult) {
                StreamResult result = (StreamResult) to;
                String charset = getOutputProperty(OutputKeys.ENCODING);
                java.io.Writer writer = result.getWriter();
                if (writer == null) {
                    java.io.OutputStream bytes = result.getOutputStream();
                    if (bytes == null && result.getSystemId() != null) {
                        String id = result.getSystemId();
                        out.own = bytes = new java.io.FileOutputStream(id.startsWith("file:") ? new java.io.File(java.net.URI.create(id)) : new java.io.File(id));
                    }
                    if (bytes == null) throw new IOException("No output specified");
                    writer = new java.io.OutputStreamWriter(bytes, charset);
                }
                XmlOut text = new XmlOut(writer, charset, getOutputProperty(OutputKeys.METHOD), "yes".equals(getOutputProperty(OutputKeys.INDENT)) ? amount() : -1);
                text.declares = !"yes".equals(getOutputProperty(OutputKeys.OMIT_XML_DECLARATION));
                text.version = getOutputProperty(OutputKeys.VERSION);
                text.alone = said.getProperty(OutputKeys.STANDALONE, alone ? "no" : null);
                text.publicId = said.getProperty(OutputKeys.DOCTYPE_PUBLIC);
                text.systemId = said.getProperty(OutputKeys.DOCTYPE_SYSTEM);
                String raw = said.getProperty(OutputKeys.CDATA_SECTION_ELEMENTS);
                if (raw != null) text.raw.addAll(java.util.Arrays.asList(raw.trim().split("\\s+")));
                out.to = text;
                out.lexical = text;
            } else {
                throw new IOException("Can't transform to a Result of type " + (to == null ? "null" : to.getClass().getName()));
            }
            return out;
        }

        public void transform(Source from, Result to) throws TransformerException {
            try {
                Node node = from instanceof DOMSource ? ((DOMSource) from).getNode() : null;
                Sink out = sink(to, node != null && (node instanceof Document ? (Document) node : node.getOwnerDocument()) != null);
                try {
                    if (from instanceof DOMSource) {
                        if (node == null) node = Dom.document();
                        out.to.startDocument();
                        new Walk(out).node(node);
                        out.to.endDocument();
                    } else if (from instanceof SAXSource || from instanceof StreamSource) {
                        XMLReader reader = from instanceof SAXSource ? ((SAXSource) from).getXMLReader() : null;
                        InputSource in = SAXSource.sourceToInputSource(from);
                        if (reader == null) reader = new SaxParser(true);
                        reader.setContentHandler(out.to);
                        try {
                            reader.setProperty("http://xml.org/sax/properties/lexical-handler", out.lexical);
                        } catch (SAXException e) {
                            // Then there are no comments.
                        }
                        reader.parse(in);
                    } else {
                        throw new TransformerException("Can't transform a Source of type " + (from == null ? "null" : from.getClass().getName()));
                    }
                } finally {
                    if (out.own != null) out.own.close();
                }
            } catch (IOException | SAXException e) {
                TransformerException told = new TransformerException(e);
                errors.fatalError(told);
                throw told;
            }
        }
    }

    /** Tells what is in a tree. */
    private static final class Walk {
        private final ContentHandler to;
        private final LexicalHandler lexical;
        private final XmlOut out;
        private final org.xml.sax.helpers.NamespaceSupport names = new org.xml.sax.helpers.NamespaceSupport();

        Walk(Sink sink) {
            to = sink.to;
            lexical = sink.lexical;
            out = to instanceof XmlOut ? (XmlOut) to : null;
        }

        private void children(Node node) throws SAXException { for (Node one = node.getFirstChild(); one != null; one = one.getNextSibling()) node(one); }
        private static String none(String text) { return text == null ? "" : text; }

        private void declare(String prefix, String uri, java.util.ArrayList<String> all) throws SAXException {
            if (prefix.equals("xml") || none(names.getURI(prefix)).equals(uri) || !names.declarePrefix(prefix, uri)) return;
            to.startPrefixMapping(prefix, uri);
            all.add(prefix);
        }

        void node(Node node) throws SAXException {
            String value = node.getNodeValue();
            char[] text = value == null ? new char[0] : value.toCharArray();
            switch (node.getNodeType()) {
                case Node.DOCUMENT_NODE: case Node.DOCUMENT_FRAGMENT_NODE: case Node.ENTITY_REFERENCE_NODE: children(node); break;
                case Node.ELEMENT_NODE: element(node); break;
                case Node.TEXT_NODE: to.characters(text, 0, text.length); break;
                case Node.CDATA_SECTION_NODE:
                    if (lexical != null) lexical.startCDATA();
                    to.characters(text, 0, text.length);
                    if (lexical != null) lexical.endCDATA();
                    break;
                case Node.COMMENT_NODE: if (lexical != null) lexical.comment(text, 0, text.length); break;
                case Node.PROCESSING_INSTRUCTION_NODE: to.processingInstruction(node.getNodeName(), value); break;
                case Node.DOCUMENT_TYPE_NODE:
                    // What a document type says is not a part of the document. Only other trees get it.
                    if (lexical != null && out == null) {
                        org.w3c.dom.DocumentType type = (org.w3c.dom.DocumentType) node;
                        lexical.startDTD(type.getName(), type.getPublicId(), type.getSystemId());
                        lexical.endDTD();
                    }
                    break;
            }
        }

        private void element(Node node) throws SAXException {
            java.util.ArrayList<String> declared = new java.util.ArrayList<>();
            NamedNodeMap all = node.getAttributes();
            names.pushContext();
            for (int i = 0; i < all.getLength(); i++) {
                Node one = all.item(i);
                String name = one.getNodeName();
                if (name.equals("xmlns")) declare("", one.getNodeValue(), declared);
                else if (name.startsWith("xmlns:")) declare(name.substring(6), one.getNodeValue(), declared);
            }
            String name = node.getNodeName(), prefix = none(node.getPrefix());
            if (node.getLocalName() != null) declare(prefix, none(node.getNamespaceURI()), declared);
            AttributesImpl attributes = new AttributesImpl();
            for (int i = 0; i < all.getLength(); i++) {
                Node one = all.item(i);
                String full = one.getNodeName();
                if (full.equals("xmlns") || full.startsWith("xmlns:")) continue;
                if (one.getPrefix() != null && one.getNamespaceURI() != null) declare(one.getPrefix(), one.getNamespaceURI(), declared);
                attributes.addAttribute(none(one.getNamespaceURI()), one.getLocalName() == null ? full : one.getLocalName(), full, "CDATA", one.getNodeValue());
            }
            String space = none(node.getNamespaceURI()), local = node.getLocalName() == null ? name : node.getLocalName();
            to.startElement(space, local, name, attributes);
            children(node);
            to.endElement(space, local, name);
            for (int i = declared.size() - 1; i >= 0; i--) to.endPrefixMapping(declared.get(i));
            names.popContext();
        }
    }

    /** Brings what it is told to a result. */
    private static final class Handler extends org.xml.sax.ext.DefaultHandler2 implements TransformerHandler {
        private final Same how;
        private Result result;
        private Sink out;
        private String id;

        Handler(Same how) { this.how = how; }
        public Transformer getTransformer() { return how; }
        public void setSystemId(String id) { this.id = id; }
        public String getSystemId() { return id; }

        public void setResult(Result result) {
            if (result == null) throw new IllegalArgumentException("result is null");
            this.result = result;
        }

        public void startDocument() throws SAXException {
            try {
                out = how.sink(result, false);
            } catch (IOException e) {
                throw new SAXException(e);
            }
            out.to.startDocument();
        }

        public void endDocument() throws SAXException {
            out.to.endDocument();
            try {
                if (out.own != null) out.own.close();
            } catch (IOException e) {
                throw new SAXException(e);
            }
        }

        public void setDocumentLocator(Locator one) {}
        public void startPrefixMapping(String prefix, String uri) throws SAXException { out.to.startPrefixMapping(prefix, uri); }
        public void endPrefixMapping(String prefix) throws SAXException { out.to.endPrefixMapping(prefix); }
        public void startElement(String uri, String local, String name, Attributes all) throws SAXException { out.to.startElement(uri, local, name, all); }
        public void endElement(String uri, String local, String name) throws SAXException { out.to.endElement(uri, local, name); }
        public void characters(char[] text, int start, int count) throws SAXException { out.to.characters(text, start, count); }
        public void ignorableWhitespace(char[] text, int start, int count) throws SAXException { out.to.ignorableWhitespace(text, start, count); }
        public void processingInstruction(String target, String data) throws SAXException { out.to.processingInstruction(target, data); }
        public void comment(char[] text, int start, int count) throws SAXException { if (out.lexical != null) out.lexical.comment(text, start, count); }
        public void startCDATA() throws SAXException { if (out.lexical != null) out.lexical.startCDATA(); }
        public void endCDATA() throws SAXException { if (out.lexical != null) out.lexical.endCDATA(); }
        public void startDTD(String name, String publicId, String systemId) throws SAXException { if (out.lexical != null) out.lexical.startDTD(name, publicId, systemId); }
        public void endDTD() throws SAXException { if (out.lexical != null) out.lexical.endDTD(); }
    }
}
