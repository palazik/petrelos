// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class ResultReceiver implements Parcelable {
    public static final Parcelable.Creator<ResultReceiver> CREATOR = new Parcelable.Creator<ResultReceiver>() {
        public ResultReceiver createFromParcel(Parcel in) { return in.readParcelable(null); }
        public ResultReceiver[] newArray(int size) { return new ResultReceiver[size]; }
    };

    private final Handler handler;

    public ResultReceiver(Handler handler) {
        this.handler = handler;
    }

    protected void onReceiveResult(int code, Bundle data) {}
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeParcelable(this, flags); }

    public void send(int code, Bundle data) {
        if (handler == null) onReceiveResult(code, data);
        else handler.post(() -> onReceiveResult(code, data));
    }
}
