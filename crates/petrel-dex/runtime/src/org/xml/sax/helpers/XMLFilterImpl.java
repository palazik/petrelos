// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.helpers;

import java.io.IOException;
import org.xml.sax.*;

public class XMLFilterImpl implements XMLFilter, EntityResolver, DTDHandler, ContentHandler, ErrorHandler {
    private XMLReader parent;
    private EntityResolver resolver;
    private DTDHandler types;
    private ContentHandler to;
    private ErrorHandler errors;

    public XMLFilterImpl() {}

    public XMLFilterImpl(XMLReader parent) {
        this.parent = parent;
    }

    public void setParent(XMLReader one) { parent = one; }
    public XMLReader getParent() { return parent; }

    private XMLReader parent(String name) throws SAXNotRecognizedException {
        if (parent == null) throw new SAXNotRecognizedException(name);
        return parent;
    }

    public void setFeature(String name, boolean on) throws SAXNotRecognizedException, SAXNotSupportedException { parent(name).setFeature(name, on); }
    public boolean getFeature(String name) throws SAXNotRecognizedException, SAXNotSupportedException { return parent(name).getFeature(name); }
    public void setProperty(String name, Object value) throws SAXNotRecognizedException, SAXNotSupportedException { parent(name).setProperty(name, value); }
    public Object getProperty(String name) throws SAXNotRecognizedException, SAXNotSupportedException { return parent(name).getProperty(name); }
    public void setEntityResolver(EntityResolver one) { resolver = one; }
    public EntityResolver getEntityResolver() { return resolver; }
    public void setDTDHandler(DTDHandler one) { types = one; }
    public DTDHandler getDTDHandler() { return types; }
    public void setContentHandler(ContentHandler one) { to = one; }
    public ContentHandler getContentHandler() { return to; }
    public void setErrorHandler(ErrorHandler one) { errors = one; }
    public ErrorHandler getErrorHandler() { return errors; }

    public void parse(InputSource from) throws SAXException, IOException {
        if (parent == null) throw new NullPointerException("No parent for filter");
        parent.setEntityResolver(this);
        parent.setDTDHandler(this);
        parent.setContentHandler(this);
        parent.setErrorHandler(this);
        parent.parse(from);
    }

    public void parse(String id) throws SAXException, IOException { parse(new InputSource(id)); }
    public InputSource resolveEntity(String publicId, String systemId) throws SAXException, IOException { return resolver == null ? null : resolver.resolveEntity(publicId, systemId); }
    public void notationDecl(String name, String publicId, String systemId) throws SAXException { if (types != null) types.notationDecl(name, publicId, systemId); }
    public void unparsedEntityDecl(String name, String publicId, String systemId, String notation) throws SAXException { if (types != null) types.unparsedEntityDecl(name, publicId, systemId, notation); }
    public void setDocumentLocator(Locator locator) { if (to != null) to.setDocumentLocator(locator); }
    public void startDocument() throws SAXException { if (to != null) to.startDocument(); }
    public void endDocument() throws SAXException { if (to != null) to.endDocument(); }
    public void startPrefixMapping(String prefix, String uri) throws SAXException { if (to != null) to.startPrefixMapping(prefix, uri); }
    public void endPrefixMapping(String prefix) throws SAXException { if (to != null) to.endPrefixMapping(prefix); }
    public void startElement(String uri, String local, String name, Attributes all) throws SAXException { if (to != null) to.startElement(uri, local, name, all); }
    public void endElement(String uri, String local, String name) throws SAXException { if (to != null) to.endElement(uri, local, name); }
    public void characters(char[] text, int start, int count) throws SAXException { if (to != null) to.characters(text, start, count); }
    public void ignorableWhitespace(char[] text, int start, int count) throws SAXException { if (to != null) to.ignorableWhitespace(text, start, count); }
    public void processingInstruction(String target, String data) throws SAXException { if (to != null) to.processingInstruction(target, data); }
    public void skippedEntity(String name) throws SAXException { if (to != null) to.skippedEntity(name); }
    public void warning(SAXParseException e) throws SAXException { if (errors != null) errors.warning(e); }
    public void error(SAXParseException e) throws SAXException { if (errors != null) errors.error(e); }
    public void fatalError(SAXParseException e) throws SAXException { if (errors != null) errors.fatalError(e); }
}
