// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform.stream;

import java.io.File;
import java.io.InputStream;
import java.io.Reader;

public class StreamSource implements javax.xml.transform.Source {
    public static final String FEATURE = "http://javax.xml.transform.stream.StreamSource/feature";
    private InputStream in;
    private Reader reader;
    private String publicId, systemId;

    public StreamSource() {}

    public StreamSource(InputStream in) {
        this.in = in;
    }

    public StreamSource(InputStream in, String id) {
        this.in = in;
        systemId = id;
    }

    public StreamSource(Reader reader) {
        this.reader = reader;
    }

    public StreamSource(Reader reader, String id) {
        this.reader = reader;
        systemId = id;
    }

    public StreamSource(String id) {
        systemId = id;
    }

    public StreamSource(File file) {
        setSystemId(file);
    }

    public void setInputStream(InputStream one) { in = one; }
    public InputStream getInputStream() { return in; }
    public void setReader(Reader one) { reader = one; }
    public Reader getReader() { return reader; }
    public void setPublicId(String id) { publicId = id; }
    public String getPublicId() { return publicId; }
    public void setSystemId(String id) { systemId = id; }
    public String getSystemId() { return systemId; }
    public void setSystemId(File file) { systemId = file.toURI().toASCIIString(); }
}
