// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public final class Messenger implements Parcelable {
    public static final Parcelable.Creator<Messenger> CREATOR = new Parcelable.Creator<Messenger>() {
        public Messenger createFromParcel(Parcel in) { return new Messenger(in.readStrongBinder()); }
        public Messenger[] newArray(int size) { return new Messenger[size]; }
    };

    /** What a messenger is when it is handed on as a binder. */
    private static final class End extends Binder {
        final Handler target;

        End(Handler target) {
            this.target = target;
        }
    }

    private final End end;

    public Messenger(Handler target) {
        end = new End(target);
    }

    public Messenger(IBinder binder) {
        end = (End) binder;
    }

    public void send(Message message) { end.target.sendMessage(Message.obtain(end.target, message.what, message.arg1, message.arg2, message.obj).petrelWith(message)); }
    public IBinder getBinder() { return end; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeStrongBinder(end); }
    public boolean equals(Object other) { return other instanceof Messenger && ((Messenger) other).end == end; }
    public int hashCode() { return end.hashCode(); }
}
