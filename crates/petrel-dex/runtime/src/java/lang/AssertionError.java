// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public class AssertionError extends Error {
    public AssertionError() {}

    public AssertionError(String message, Throwable cause) {
        super(message, cause);
    }

    public AssertionError(Object message) {
        super(String.valueOf(message));
    }

    public AssertionError(boolean message) { super(String.valueOf(message)); }
    public AssertionError(char message) { super(String.valueOf(message)); }
    public AssertionError(int message) { super(String.valueOf(message)); }
    public AssertionError(long message) { super(String.valueOf(message)); }
    public AssertionError(double message) { super(String.valueOf(message)); }
}
