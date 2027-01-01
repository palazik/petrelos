// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class OperationCanceledException extends RuntimeException {
    public OperationCanceledException() { super("The operation has been canceled."); }
    public OperationCanceledException(String text) { super(text); }
}
