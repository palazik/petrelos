// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class DeadObjectException extends RemoteException {
    public DeadObjectException() {}
    public DeadObjectException(String text) { super(text); }
}
