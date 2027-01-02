// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.parsers;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;

public abstract class SAXParser {
    protected SAXParser() {}
    public void reset() {}
    public abstract XMLReader getXMLReader() throws SAXException;
    public abstract boolean isNamespaceAware();
    public abstract boolean isValidating();
    public void parse(InputStream in, DefaultHandler to) throws SAXException, IOException { parse(new InputSource(in), to); }
    public boolean isXIncludeAware() { return false; }
    public abstract Object getProperty(String name) throws org.xml.sax.SAXNotRecognizedException, org.xml.sax.SAXNotSupportedException;
    public abstract void setProperty(String name, Object value) throws org.xml.sax.SAXNotRecognizedException, org.xml.sax.SAXNotSupportedException;

    public void parse(InputStream in, DefaultHandler to, String id) throws SAXException, IOException {
        InputSource from = new InputSource(in);
        from.setSystemId(id);
        parse(from, to);
    }

    public void parse(String uri, DefaultHandler to) throws SAXException, IOException { parse(new InputSource(uri), to); }

    public void parse(File file, DefaultHandler to) throws SAXException, IOException {
        try (InputStream in = new FileInputStream(file)) {
            parse(new InputSource(in), to);
        }
    }

    public void parse(InputSource in, DefaultHandler to) throws SAXException, IOException {
        XMLReader reader = getXMLReader();
        reader.setContentHandler(to);
        reader.setErrorHandler(to);
        reader.setEntityResolver(to);
        reader.setDTDHandler(to);
        reader.parse(in);
    }
}
