// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public class AndroidRuntimeException extends RuntimeException {
    public AndroidRuntimeException() {}
    public AndroidRuntimeException(String text) { super(text); }
    public AndroidRuntimeException(String text, Throwable cause) { super(text, cause); }
    public AndroidRuntimeException(Exception cause) { super(cause); }
}
