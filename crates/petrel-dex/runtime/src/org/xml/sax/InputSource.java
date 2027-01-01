// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax;

import java.io.InputStream;
import java.io.Reader;

public class InputSource {
    private String publicId, systemId, encoding;
    private InputStream bytes;
    private Reader letters;

    public InputSource() {}

    public InputSource(String systemId) {
        this.systemId = systemId;
    }

    public InputSource(InputStream byteStream) {
        bytes = byteStream;
    }

    public InputSource(Reader characterStream) {
        letters = characterStream;
    }

    public void setPublicId(String id) { publicId = id; }
    public String getPublicId() { return publicId; }
    public void setSystemId(String id) { systemId = id; }
    public String getSystemId() { return systemId; }
    public void setByteStream(InputStream in) { bytes = in; }
    public InputStream getByteStream() { return bytes; }
    public void setEncoding(String name) { encoding = name; }
    public String getEncoding() { return encoding; }
    public void setCharacterStream(Reader in) { letters = in; }
    public Reader getCharacterStream() { return letters; }
}
