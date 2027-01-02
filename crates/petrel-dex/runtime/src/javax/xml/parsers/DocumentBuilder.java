// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.parsers;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import org.w3c.dom.DOMImplementation;
import org.w3c.dom.Document;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public abstract class DocumentBuilder {
    protected DocumentBuilder() {}
    public void reset() { throw new UnsupportedOperationException(); }
    public abstract Document parse(InputSource from) throws SAXException, IOException;

    public Document parse(InputStream in) throws SAXException, IOException {
        if (in == null) throw new IllegalArgumentException("InputStream cannot be null");
        return parse(new InputSource(in));
    }

    public Document parse(InputStream in, String id) throws SAXException, IOException {
        if (in == null) throw new IllegalArgumentException("InputStream cannot be null");
        InputSource from = new InputSource(in);
        from.setSystemId(id);
        return parse(from);
    }

    public Document parse(String uri) throws SAXException, IOException {
        if (uri == null) throw new IllegalArgumentException("URI cannot be null");
        return parse(new InputSource(uri));
    }

    public Document parse(File file) throws SAXException, IOException {
        if (file == null) throw new IllegalArgumentException("File cannot be null");
        try (InputStream in = new java.io.FileInputStream(file)) {
            return parse(in, file.toURI().toASCIIString());
        }
    }

    public abstract boolean isNamespaceAware();
    public abstract boolean isValidating();
    public boolean isXIncludeAware() { return false; }
    public abstract void setEntityResolver(EntityResolver one);
    public abstract void setErrorHandler(ErrorHandler one);
    public abstract Document newDocument();
    public abstract DOMImplementation getDOMImplementation();
}
