// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public class AndroidException extends Exception {
    public AndroidException() {}
    public AndroidException(String text) { super(text); }
    public AndroidException(String text, Throwable cause) { super(text, cause); }
    public AndroidException(Exception cause) { super(cause); }
}
