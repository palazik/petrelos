// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class TransactionTooLargeException extends RemoteException {
    public TransactionTooLargeException() {}
    public TransactionTooLargeException(String text) { super(text); }
}
