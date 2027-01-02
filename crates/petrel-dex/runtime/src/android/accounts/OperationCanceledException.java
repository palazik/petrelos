// SPDX-License-Identifier: GPL-3.0-or-later
package android.accounts;

public class OperationCanceledException extends AccountsException {
    public OperationCanceledException() {}
    public OperationCanceledException(String why) { super(why); }
    public OperationCanceledException(String why, Throwable from) { super(why, from); }
    public OperationCanceledException(Throwable from) { super(from); }
}
