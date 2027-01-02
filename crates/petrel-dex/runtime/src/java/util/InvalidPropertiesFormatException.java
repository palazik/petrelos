// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class InvalidPropertiesFormatException extends java.io.IOException {
    public InvalidPropertiesFormatException(Throwable cause) { super(cause == null ? null : cause.toString()); initCause(cause); }
    public InvalidPropertiesFormatException(String message) { super(message); }
}
