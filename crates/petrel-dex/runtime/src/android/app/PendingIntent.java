// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.UserHandle;
import android.util.AndroidException;
import java.util.ArrayList;

public final class PendingIntent implements Parcelable {
    public static final int FLAG_ONE_SHOT = 1 << 30, FLAG_NO_CREATE = 1 << 29, FLAG_CANCEL_CURRENT = 1 << 28, FLAG_UPDATE_CURRENT = 1 << 27, FLAG_IMMUTABLE = 1 << 26,
        FLAG_MUTABLE = 1 << 25, FLAG_ALLOW_UNSAFE_IMPLICIT_INTENT = 1 << 24;
    private static final int ACTIVITY = 0, BROADCAST = 1, SERVICE = 2, RESULT = 3;
    public static final Parcelable.Creator<PendingIntent> CREATOR = new Parcelable.Creator<PendingIntent>() {
        public PendingIntent createFromParcel(Parcel in) { return (PendingIntent) in.readValue(null); }
        public PendingIntent[] newArray(int size) { return new PendingIntent[size]; }
    };

    public static class CanceledException extends AndroidException {
        public CanceledException() {}

        public CanceledException(String name) {
            super(name);
        }

        public CanceledException(Exception cause) {
            super(cause);
        }
    }

    public interface OnFinished {
        void onSendFinished(PendingIntent pending, Intent intent, int code, String data, Bundle extras);
    }

    /** What is there so far. One that is asked for twice is the same. */
    private static final ArrayList<PendingIntent> ALL = new ArrayList<>();

    private final int kind, request, flags;
    private Intent[] intents;
    private Activity activity;
    private boolean canceled;

    private PendingIntent(int kind, int request, Intent[] intents, int flags, Activity activity) {
        this.kind = kind;
        this.request = request;
        this.intents = intents;
        this.flags = flags;
        this.activity = activity;
    }

    private Intent last() { return intents[intents.length - 1]; }

    private static PendingIntent get(int kind, int request, Intent[] intents, int flags, Activity activity) {
        if (intents.length == 0) throw new IllegalArgumentException("No intents");
        Intent[] own = new Intent[intents.length];
        for (int i = 0; i < own.length; i++) own[i] = new Intent(intents[i]);
        synchronized (ALL) {
            PendingIntent found = null;
            for (PendingIntent one : ALL) {
                if (one.kind == kind && one.request == request && one.activity == activity && one.last().filterEquals(own[own.length - 1])) found = one;
            }
            if (found != null && (flags & FLAG_CANCEL_CURRENT) == 0) {
                if ((flags & FLAG_UPDATE_CURRENT) != 0) found.intents = own;
                return found;
            }
            if ((flags & FLAG_NO_CREATE) != 0) return null;
            if (found != null) found.cancel();
            PendingIntent out = new PendingIntent(kind, request, own, flags, activity);
            ALL.add(out);
            return out;
        }
    }

    public static PendingIntent getActivity(Context context, int request, Intent intent, int flags) { return get(ACTIVITY, request, new Intent[] {intent}, flags, null); }
    public static PendingIntent getActivity(Context context, int request, Intent intent, int flags, Bundle options) { return getActivity(context, request, intent, flags); }
    public static PendingIntent getActivities(Context context, int request, Intent[] intents, int flags) { return get(ACTIVITY, request, intents, flags, null); }
    public static PendingIntent getActivities(Context context, int request, Intent[] intents, int flags, Bundle options) { return getActivities(context, request, intents, flags); }
    public static PendingIntent getBroadcast(Context context, int request, Intent intent, int flags) { return get(BROADCAST, request, new Intent[] {intent}, flags, null); }
    public static PendingIntent getService(Context context, int request, Intent intent, int flags) { return get(SERVICE, request, new Intent[] {intent}, flags, null); }
    public static PendingIntent getForegroundService(Context context, int request, Intent intent, int flags) { return getService(context, request, intent, flags); }
    static PendingIntent petrelResult(Activity activity, int request, Intent intent, int flags) { return get(RESULT, request, new Intent[] {intent}, flags, activity); }

    public IntentSender getIntentSender() { return new IntentSender(this); }

    public void cancel() {
        canceled = true;
        synchronized (ALL) {
            ALL.remove(this);
        }
    }

    public void send() throws CanceledException { send(null, 0, null, null, null); }
    public void send(int code) throws CanceledException { send(null, code, null, null, null); }
    public void send(Context context, int code, Intent intent) throws CanceledException { send(context, code, intent, null, null); }
    public void send(Bundle options) throws CanceledException { send(); }
    public void send(int code, OnFinished finished, Handler handler) throws CanceledException { send(null, code, null, finished, handler); }
    public void send(Context context, int code, Intent intent, OnFinished finished, Handler handler) throws CanceledException { send(context, code, intent, finished, handler, null); }
    public void send(Context context, int code, Intent intent, OnFinished finished, Handler handler, String permission) throws CanceledException { send(context, code, intent, finished, handler, permission, null); }

    /** The intent as it goes out. */
    private Intent filled(Intent more) throws CanceledException {
        if (canceled) throw new CanceledException();
        if ((flags & FLAG_ONE_SHOT) != 0) cancel();
        Intent out = new Intent(last());
        if (more != null && (flags & FLAG_IMMUTABLE) == 0) out.fillIn(more, 0);
        return out;
    }

    public void send(Context context, int code, Intent more, OnFinished finished, Handler handler, String permission, Bundle options) throws CanceledException {
        Intent sent = filled(more);
        Context app = petrel.AppContext.app();
        switch (kind) {
            case ACTIVITY:
                for (int i = 0; i < intents.length - 1; i++) app.startActivity(intents[i]);
                app.startActivity(sent);
                break;
            case BROADCAST:
                app.sendOrderedBroadcast(sent, null);
                break;
            case SERVICE: app.startService(sent); break;
            case RESULT: petrel.Activities.answer(activity, null, request, code, sent); break;
        }
        if (finished != null) (handler != null ? handler : new Handler(Looper.getMainLooper())).post(() -> finished.onSendFinished(this, sent, code, null, null));
    }

    /** Starts it for a result, if it is an activity. */
    void petrelStart(Activity from, int request, Intent more, Bundle options) throws IntentSender.SendIntentException {
        try {
            if (kind == ACTIVITY) petrel.Activities.startActivity(from, filled(more), request, options);
            else send(from, 0, more);
        } catch (CanceledException e) {
            throw new IntentSender.SendIntentException(e);
        }
    }

    public String getTargetPackage() { return getCreatorPackage(); }
    public String getCreatorPackage() { return petrel.Manifest.get().pack; }
    public int getCreatorUid() { return android.os.Process.myUid(); }
    public UserHandle getCreatorUserHandle() { return UserHandle.getUserHandleForUid(getCreatorUid()); }
    public boolean isActivity() { return kind == ACTIVITY; }
    public boolean isBroadcast() { return kind == BROADCAST; }
    public boolean isService() { return kind == SERVICE; }
    public boolean isForegroundService() { return false; }
    public boolean isImmutable() { return (flags & FLAG_IMMUTABLE) != 0; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public static void writePendingIntentOrNullToParcel(PendingIntent sender, Parcel out) { out.writeValue(sender); }
    public static PendingIntent readPendingIntentOrNullFromParcel(Parcel in) { return (PendingIntent) in.readValue(null); }
}
