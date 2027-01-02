// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

public interface ErrorListener {
    void warning(TransformerException transformerException) throws TransformerException;
    void error(TransformerException transformerException) throws TransformerException;
    void fatalError(TransformerException transformerException) throws TransformerException;
}
