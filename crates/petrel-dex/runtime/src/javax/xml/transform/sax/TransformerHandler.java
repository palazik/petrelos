// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform.sax;

public interface TransformerHandler extends org.xml.sax.ContentHandler, org.xml.sax.ext.LexicalHandler, org.xml.sax.DTDHandler {
    void setResult(javax.xml.transform.Result result) throws IllegalArgumentException;
    void setSystemId(String value);
    String getSystemId();
    javax.xml.transform.Transformer getTransformer();
}
