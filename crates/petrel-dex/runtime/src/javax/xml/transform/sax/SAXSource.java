// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform.sax;

import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamSource;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;

public class SAXSource implements Source {
    public static final String FEATURE = "http://javax.xml.transform.sax.SAXSource/feature";
    private XMLReader reader;
    private InputSource from;

    public SAXSource() {}

    public SAXSource(InputSource from) {
        this.from = from;
    }

    public SAXSource(XMLReader reader, InputSource from) {
        this.reader = reader;
        this.from = from;
    }

    public void setXMLReader(XMLReader one) { reader = one; }
    public XMLReader getXMLReader() { return reader; }
    public void setInputSource(InputSource one) { from = one; }
    public InputSource getInputSource() { return from; }
    public String getSystemId() { return from == null ? null : from.getSystemId(); }

    public void setSystemId(String id) {
        if (from == null) from = new InputSource(id);
        else from.setSystemId(id);
    }

    public static InputSource sourceToInputSource(Source source) {
        if (source instanceof SAXSource) return ((SAXSource) source).getInputSource();
        if (!(source instanceof StreamSource)) return null;
        StreamSource stream = (StreamSource) source;
        InputSource out = new InputSource(stream.getSystemId());
        out.setByteStream(stream.getInputStream());
        out.setCharacterStream(stream.getReader());
        out.setPublicId(stream.getPublicId());
        return out;
    }
}
