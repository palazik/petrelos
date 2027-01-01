// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public interface IBinder {
    interface DeathRecipient {
        void binderDied();
    }

    int FIRST_CALL_TRANSACTION = 1, LAST_CALL_TRANSACTION = 0xffffff, FLAG_ONEWAY = 1;

    String getInterfaceDescriptor() throws RemoteException;
    boolean pingBinder();
    boolean isBinderAlive();
    IInterface queryLocalInterface(String name);
    boolean transact(int code, Parcel data, Parcel reply, int flags) throws RemoteException;
    void linkToDeath(DeathRecipient who, int flags) throws RemoteException;
    boolean unlinkToDeath(DeathRecipient who, int flags);
}
