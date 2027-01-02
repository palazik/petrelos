// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

public class TransformerConfigurationException extends TransformerException {
    public TransformerConfigurationException() {
        super("Configuration Error");
    }

    public TransformerConfigurationException(String message) {
        super(message);
    }

    public TransformerConfigurationException(Throwable inner) {
        super(inner);
    }

    public TransformerConfigurationException(String message, Throwable inner) {
        super(message, inner);
    }

    public TransformerConfigurationException(String message, SourceLocator where) {
        super(message, where);
    }

    public TransformerConfigurationException(String message, SourceLocator where, Throwable inner) {
        super(message, where, inner);
    }
}
