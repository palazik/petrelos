// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

public class PrivilegedActionException extends Exception {
    public PrivilegedActionException(Exception cause) {
        super(cause);
    }

    public Exception getException() { return (Exception) getCause(); }
}
