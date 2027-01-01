// SPDX-License-Identifier: GPL-3.0-or-later
package android.media.browse;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaDescription;
import android.media.session.MediaSession;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.List;

/** Other apps do not run beside this one, so there is nobody to connect to. */
public final class MediaBrowser {
    public static final String EXTRA_PAGE = "android.media.browse.extra.PAGE", EXTRA_PAGE_SIZE = "android.media.browse.extra.PAGE_SIZE";

    public static class MediaItem implements Parcelable {
        public static final int FLAG_BROWSABLE = 1, FLAG_PLAYABLE = 2;
        public static final Parcelable.Creator<MediaItem> CREATOR = new Parcelable.Creator<MediaItem>() {
            public MediaItem createFromParcel(Parcel in) { return (MediaItem) in.readValue(null); }
            public MediaItem[] newArray(int size) { return new MediaItem[size]; }
        };
        private final MediaDescription description;
        private final int flags;

        public MediaItem(MediaDescription description, int flags) {
            if (description == null) throw new IllegalArgumentException("description cannot be null");
            this.description = description;
            this.flags = flags;
        }

        public int getFlags() { return flags; }
        public boolean isBrowsable() { return (flags & FLAG_BROWSABLE) != 0; }
        public boolean isPlayable() { return (flags & FLAG_PLAYABLE) != 0; }
        public MediaDescription getDescription() { return description; }
        public String getMediaId() { return description.getMediaId(); }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    }

    public static class ConnectionCallback {
        public void onConnected() {}
        public void onConnectionSuspended() {}
        public void onConnectionFailed() {}
    }

    public static abstract class SubscriptionCallback {
        public void onChildrenLoaded(String parent, List<MediaItem> children) {}
        public void onChildrenLoaded(String parent, List<MediaItem> children, Bundle options) {}
        public void onError(String parent) {}
        public void onError(String parent, Bundle options) {}
    }

    public static abstract class ItemCallback {
        public void onItemLoaded(MediaItem item) {}
        public void onError(String id) {}
    }

    private final ComponentName service;
    private final ConnectionCallback callback;
    private final Handler handler = new Handler();

    public MediaBrowser(Context context, ComponentName service, ConnectionCallback callback, Bundle hints) {
        if (context == null || service == null || callback == null) throw new IllegalArgumentException("context, service component and connection callback must not be null");
        this.service = service;
        this.callback = callback;
    }

    public void connect() { handler.post(callback::onConnectionFailed); }
    public void disconnect() { handler.removeCallbacksAndMessages(null); }
    public boolean isConnected() { return false; }
    private static IllegalStateException not() { return new IllegalStateException("not connected"); }
    public ComponentName getServiceComponent() { throw not(); }
    public String getRoot() { throw not(); }
    public Bundle getExtras() { throw not(); }
    public MediaSession.Token getSessionToken() { throw not(); }
    public void subscribe(String parent, SubscriptionCallback callback) {}
    public void subscribe(String parent, Bundle options, SubscriptionCallback callback) {}
    public void unsubscribe(String parent) {}
    public void unsubscribe(String parent, SubscriptionCallback callback) {}
    public void getItem(String id, ItemCallback callback) { handler.post(() -> callback.onError(id)); }
}
