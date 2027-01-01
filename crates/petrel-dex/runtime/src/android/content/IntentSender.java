// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.Bundle;
import android.os.Handler;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.UserHandle;
import android.util.AndroidException;

/** An intent that somebody else may send. */
public class IntentSender implements Parcelable {
    public static final Parcelable.Creator<IntentSender> CREATOR = new Parcelable.Creator<IntentSender>() {
        public IntentSender createFromParcel(Parcel in) { return (IntentSender) in.readValue(null); }
        public IntentSender[] newArray(int size) { return new IntentSender[size]; }
    };

    public static class SendIntentException extends AndroidException {
        public SendIntentException() {}

        public SendIntentException(String name) {
            super(name);
        }

        public SendIntentException(Exception cause) {
            super(cause);
        }
    }

    public interface OnFinished {
        void onSendFinished(IntentSender sender, Intent intent, int code, String data, Bundle extras);
    }

    private final android.app.PendingIntent target;

    public IntentSender(android.app.PendingIntent petrelTarget) {
        target = petrelTarget;
    }

    public android.app.PendingIntent petrelTarget() { return target; }

    public void sendIntent(Context context, int code, Intent intent, OnFinished finished, Handler handler) throws SendIntentException {
        sendIntent(context, code, intent, finished, handler, null);
    }

    public void sendIntent(Context context, int code, Intent intent, OnFinished finished, Handler handler, String permission) throws SendIntentException {
        try {
            target.send(context, code, intent, finished == null ? null : (pending, sent, result, data, extras) -> finished.onSendFinished(this, sent, result, data, extras),
                handler, permission);
        } catch (android.app.PendingIntent.CanceledException e) {
            throw new SendIntentException(e);
        }
    }

    public String getTargetPackage() { return target.getCreatorPackage(); }
    public String getCreatorPackage() { return target.getCreatorPackage(); }
    public int getCreatorUid() { return target.getCreatorUid(); }
    public UserHandle getCreatorUserHandle() { return target.getCreatorUserHandle(); }
    public boolean equals(Object other) { return other instanceof IntentSender && ((IntentSender) other).target.equals(target); }
    public int hashCode() { return target.hashCode(); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public static void writeIntentSenderOrNullToParcel(IntentSender sender, Parcel out) { out.writeValue(sender); }
    public static IntentSender readIntentSenderOrNullFromParcel(Parcel in) { return (IntentSender) in.readValue(null); }
}
