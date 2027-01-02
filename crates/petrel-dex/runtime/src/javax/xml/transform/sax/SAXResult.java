// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform.sax;

import org.xml.sax.ContentHandler;
import org.xml.sax.ext.LexicalHandler;

public class SAXResult implements javax.xml.transform.Result {
    public static final String FEATURE = "http://javax.xml.transform.sax.SAXResult/feature";
    private ContentHandler to;
    private LexicalHandler lexical;
    private String id;

    public SAXResult() {}

    public SAXResult(ContentHandler to) {
        this.to = to;
    }

    public void setHandler(ContentHandler one) { to = one; }
    public ContentHandler getHandler() { return to; }
    public void setLexicalHandler(LexicalHandler one) { lexical = one; }
    public LexicalHandler getLexicalHandler() { return lexical; }
    public void setSystemId(String id) { this.id = id; }
    public String getSystemId() { return id; }
}
