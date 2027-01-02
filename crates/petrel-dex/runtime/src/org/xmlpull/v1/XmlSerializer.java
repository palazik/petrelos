// SPDX-License-Identifier: GPL-3.0-or-later
package org.xmlpull.v1;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;

public interface XmlSerializer {
    void setFeature(String name, boolean on);
    void setProperty(String name, Object value);
    void setOutput(OutputStream out, String charset) throws IOException;
    void setOutput(Writer out) throws IOException;
    boolean getFeature(String name);
    Object getProperty(String name);
    String getPrefix(String space, boolean make);
    String getNamespace();
    void startDocument(String charset, Boolean alone) throws IOException;
    void endDocument() throws IOException;
    void setPrefix(String prefix, String space) throws IOException;
    int getDepth();
    String getName();
    XmlSerializer startTag(String space, String name) throws IOException;
    XmlSerializer attribute(String space, String name, String value) throws IOException;
    XmlSerializer endTag(String space, String name) throws IOException;
    XmlSerializer text(String text) throws IOException;
    XmlSerializer text(char[] text, int start, int count) throws IOException;
    void entityRef(String name) throws IOException;
    void processingInstruction(String text) throws IOException;
    void docdecl(String text) throws IOException;
    void cdsect(String text) throws IOException;
    void comment(String text) throws IOException;
    void ignorableWhitespace(String text) throws IOException;
    void flush() throws IOException;
}
