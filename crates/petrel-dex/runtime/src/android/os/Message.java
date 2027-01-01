// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public final class Message implements Parcelable {
    public static final Parcelable.Creator<Message> CREATOR = new Parcelable.Creator<Message>() {
        public Message createFromParcel(Parcel in) { return in.readParcelable(null); }
        public Message[] newArray(int size) { return new Message[size]; }
    };

    public int what, arg1, arg2, sendingUid = -1;
    public Object obj;
    public Messenger replyTo;

    Handler target;
    Runnable callback;
    Bundle data;
    long when;

    public static Message obtain() { return new Message(); }

    public static Message obtain(Message other) {
        Message out = new Message();
        out.copyFrom(other);
        out.target = other.target;
        out.callback = other.callback;
        return out;
    }

    public static Message obtain(Handler target) { return obtain(target, 0); }
    public static Message obtain(Handler target, int what) { return obtain(target, what, 0, 0, null); }
    public static Message obtain(Handler target, int what, Object obj) { return obtain(target, what, 0, 0, obj); }
    public static Message obtain(Handler target, int what, int arg1, int arg2) { return obtain(target, what, arg1, arg2, null); }

    public static Message obtain(Handler target, Runnable callback) {
        Message out = obtain(target, 0);
        out.callback = callback;
        return out;
    }

    public static Message obtain(Handler target, int what, int arg1, int arg2, Object obj) {
        Message out = new Message();
        out.target = target;
        out.what = what;
        out.arg1 = arg1;
        out.arg2 = arg2;
        out.obj = obj;
        return out;
    }

    public void copyFrom(Message other) {
        what = other.what;
        arg1 = other.arg1;
        arg2 = other.arg2;
        obj = other.obj;
        replyTo = other.replyTo;
        data = other.data == null ? null : new Bundle(other.data);
    }

    public void recycle() {}
    public long getWhen() { return when; }

    Message petrelWith(Message other) {
        data = other.data;
        replyTo = other.replyTo;
        return this;
    }

    public void setTarget(Handler target) { this.target = target; }
    public Handler getTarget() { return target; }
    public Runnable getCallback() { return callback; }
    public void setData(Bundle data) { this.data = data; }
    public Bundle peekData() { return data; }
    public void setAsynchronous(boolean on) {}
    public boolean isAsynchronous() { return false; }
    public void sendToTarget() { target.sendMessage(this); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeParcelable(this, flags); }

    public Bundle getData() {
        if (data == null) data = new Bundle();
        return data;
    }

    public String toString() { return "{ when=" + when + " what=" + what + " target=" + target + " }"; }
}
