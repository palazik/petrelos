// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform.stream;

import java.io.File;
import java.io.OutputStream;
import java.io.Writer;

public class StreamResult implements javax.xml.transform.Result {
    public static final String FEATURE = "http://javax.xml.transform.stream.StreamResult/feature";
    private OutputStream out;
    private Writer writer;
    private String id;

    public StreamResult() {}

    public StreamResult(OutputStream out) {
        this.out = out;
    }

    public StreamResult(Writer writer) {
        this.writer = writer;
    }

    public StreamResult(String id) {
        this.id = id;
    }

    public StreamResult(File file) {
        setSystemId(file);
    }

    public void setOutputStream(OutputStream one) { out = one; }
    public OutputStream getOutputStream() { return out; }
    public void setWriter(Writer one) { writer = one; }
    public Writer getWriter() { return writer; }
    public void setSystemId(String id) { this.id = id; }
    public void setSystemId(File file) { id = file.toURI().toASCIIString(); }
    public String getSystemId() { return id; }
}
