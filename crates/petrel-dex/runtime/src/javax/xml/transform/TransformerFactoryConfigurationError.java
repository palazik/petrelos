// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

public class TransformerFactoryConfigurationError extends Error {
    private final Exception inner;

    public TransformerFactoryConfigurationError() {
        inner = null;
    }

    public TransformerFactoryConfigurationError(String message) {
        super(message);
        inner = null;
    }

    public TransformerFactoryConfigurationError(Exception e) {
        super(e.toString());
        inner = e;
    }

    public TransformerFactoryConfigurationError(Exception e, String message) {
        super(message);
        inner = e;
    }

    public Exception getException() { return inner; }
    public Throwable getCause() { return inner; }
}
