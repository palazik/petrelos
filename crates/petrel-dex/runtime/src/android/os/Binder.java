// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

/** There is nobody on the other side: both ends are in the same app. */
public class Binder implements IBinder {
    private IInterface owner;
    private String name;

    public Binder() {}

    public Binder(String name) {
        this.name = name;
    }

    public void attachInterface(IInterface owner, String name) {
        this.owner = owner;
        this.name = name;
    }

    public String getInterfaceDescriptor() { return name; }
    public boolean pingBinder() { return true; }
    public boolean isBinderAlive() { return true; }
    public IInterface queryLocalInterface(String name) { return name.equals(this.name) ? owner : null; }
    protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException { return false; }
    public void linkToDeath(DeathRecipient who, int flags) {}
    public boolean unlinkToDeath(DeathRecipient who, int flags) { return true; }

    public final boolean transact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        data.setDataPosition(0);
        boolean done = onTransact(code, data, reply, flags);
        if (reply != null) reply.setDataPosition(0);
        return done;
    }

    public static int getCallingPid() { return Process.myPid(); }
    public static int getCallingUid() { return Process.myUid(); }
    public static long clearCallingIdentity() { return 0; }
    public static void restoreCallingIdentity(long token) {}
    public static void flushPendingCommands() {}
}
