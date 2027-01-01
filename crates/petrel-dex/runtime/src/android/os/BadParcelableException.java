// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class BadParcelableException extends android.util.AndroidRuntimeException {
    public BadParcelableException(String text) { super(text); }
    public BadParcelableException(Exception cause) { super(cause); }
    public BadParcelableException(String text, Throwable cause) { super(text, cause); }
}
