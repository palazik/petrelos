// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

public class TransformerException extends Exception {
    private SourceLocator where;
    private Throwable inner;

    public TransformerException(String message) {
        this(message, null, null);
    }

    public TransformerException(Throwable inner) {
        this(inner == null ? null : inner.toString(), null, inner);
    }

    public TransformerException(String message, Throwable inner) {
        this(message == null || message.isEmpty() ? inner.toString() : message, null, inner);
    }

    public TransformerException(String message, SourceLocator where) {
        this(message, where, null);
    }

    public TransformerException(String message, SourceLocator where, Throwable inner) {
        super(message);
        this.where = where;
        this.inner = inner;
    }

    public SourceLocator getLocator() { return where; }
    public void setLocator(SourceLocator where) { this.where = where; }
    public Throwable getException() { return inner; }
    public Throwable getCause() { return inner == this ? null : inner; }

    public synchronized Throwable initCause(Throwable cause) {
        if (inner != null) throw new IllegalStateException("Can't overwrite cause");
        if (cause == this) throw new IllegalArgumentException("Self-causation not permitted");
        inner = cause;
        return this;
    }

    public String getMessageAndLocation() { return getMessage() + (getLocationAsString() == null ? "" : getLocationAsString()); }

    public String getLocationAsString() {
        if (where == null) return null;
        return (where.getSystemId() == null ? "" : "; SystemID: " + where.getSystemId()) + (where.getLineNumber() == 0 ? "" : "; Line#: " + where.getLineNumber())
            + (where.getColumnNumber() == 0 ? "" : "; Column#: " + where.getColumnNumber());
    }
}
