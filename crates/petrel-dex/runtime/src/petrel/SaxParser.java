// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.io.InputStream;
import org.xml.sax.ContentHandler;
import org.xml.sax.DTDHandler;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Reads XML for those who want to be told. */
public final class SaxParser extends javax.xml.parsers.SAXParser implements XMLReader {
    private final boolean spaces;
    private ContentHandler to;
    private ErrorHandler errors;
    private DTDHandler types;
    private EntityResolver entities;

    public SaxParser(boolean spaces) { this.spaces = spaces; }
    public XMLReader getXMLReader() { return this; }
    public boolean isNamespaceAware() { return spaces; }
    public boolean isValidating() { return false; }
    public boolean getFeature(String name) { return name.endsWith("/namespaces") && spaces; }
    public void setFeature(String name, boolean on) {}
    public Object getProperty(String name) { return null; }
    public void setProperty(String name, Object value) {}
    public void setEntityResolver(EntityResolver one) { entities = one; }
    public EntityResolver getEntityResolver() { return entities; }
    public void setDTDHandler(DTDHandler one) { types = one; }
    public DTDHandler getDTDHandler() { return types; }
    public void setContentHandler(ContentHandler one) { to = one; }
    public ContentHandler getContentHandler() { return to; }
    public void setErrorHandler(ErrorHandler one) { errors = one; }
    public ErrorHandler getErrorHandler() { return errors; }
    public void parse(String uri) throws IOException, SAXException { parse(new InputSource(uri)); }

    public void parse(InputSource from) throws IOException, SAXException {
        XmlPullParser parser = new TextXml();
        InputStream own = null;
        try {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
            if (from.getCharacterStream() != null) parser.setInput(from.getCharacterStream());
            else if (from.getByteStream() != null) parser.setInput(from.getByteStream(), from.getEncoding());
            else parser.setInput(own = new java.net.URL(from.getSystemId()).openStream(), from.getEncoding());
            Sax.run(parser, to == null ? new org.xml.sax.helpers.DefaultHandler() : to);
        } catch (XmlPullParserException e) {
            SAXParseException out = new SAXParseException(e.getMessage(), null, null, parser.getLineNumber(), parser.getColumnNumber(), e);
            if (errors != null) errors.fatalError(out);
            throw out;
        } finally {
            if (own != null) own.close();
        }
    }
}
