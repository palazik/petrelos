// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public class ExceptionInInitializerError extends LinkageError {
    public ExceptionInInitializerError() { initCause(null); }
    public ExceptionInInitializerError(String message) { super(message); initCause(null); }
    public ExceptionInInitializerError(Throwable cause) { super(null, cause); }
    public Throwable getException() { return getCause(); }
}
