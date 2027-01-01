// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class RemoteException extends android.util.AndroidException {
    public RemoteException() {}
    public RemoteException(String text) { super(text); }
    public RuntimeException rethrowAsRuntimeException() { throw new RuntimeException(this); }
    public RuntimeException rethrowFromSystemServer() { throw new RuntimeException(this); }
}
