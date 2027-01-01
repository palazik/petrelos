// SPDX-License-Identifier: GPL-3.0-or-later
package android.service.media;

import android.app.Service;
import android.content.Intent;
import android.media.browse.MediaBrowser;
import android.media.session.MediaSession;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import java.util.List;

/** Nobody browses an app from outside here, but the app may start its service itself. */
public abstract class MediaBrowserService extends Service {
    public static final String SERVICE_INTERFACE = "android.media.browse.MediaBrowserService";

    public class Result<T> {
        private final Object key;
        private boolean detached, sent;

        Result(Object key) {
            this.key = key;
        }

        public void sendResult(T result) {
            if (sent) throw new IllegalStateException("sendResult() called twice for: " + key);
            sent = true;
        }

        public void detach() {
            if (detached || sent) throw new IllegalStateException("detach() called when it was already detached or sent for: " + key);
            detached = true;
        }
    }

    public static final class BrowserRoot {
        public static final String EXTRA_RECENT = "android.service.media.extra.RECENT", EXTRA_OFFLINE = "android.service.media.extra.OFFLINE", EXTRA_SUGGESTED = "android.service.media.extra.SUGGESTED";
        private final String id;
        private final Bundle extras;

        public BrowserRoot(String id, Bundle extras) {
            if (id == null) throw new IllegalArgumentException("The root id in BrowserRoot cannot be null. Use null for BrowserRoot instead.");
            this.id = id;
            this.extras = extras;
        }

        public String getRootId() { return id; }
        public Bundle getExtras() { return extras; }
    }

    private final Binder door = new Binder();
    private MediaSession.Token token;

    public IBinder onBind(Intent intent) { return SERVICE_INTERFACE.equals(intent.getAction()) ? door : null; }
    public abstract BrowserRoot onGetRoot(String client, int uid, Bundle hints);
    public abstract void onLoadChildren(String parent, Result<List<MediaBrowser.MediaItem>> result);
    public void onLoadChildren(String parent, Result<List<MediaBrowser.MediaItem>> result, Bundle options) { onLoadChildren(parent, result); }
    public void onLoadItem(String id, Result<MediaBrowser.MediaItem> result) { result.sendResult(null); }

    public void setSessionToken(MediaSession.Token token) {
        if (token == null) throw new IllegalArgumentException("Session token may not be null.");
        if (this.token != null) throw new IllegalStateException("The session token has already been set.");
        this.token = token;
    }

    public MediaSession.Token getSessionToken() { return token; }
    public final Bundle getBrowserRootHints() { throw new IllegalStateException("This should be called inside of onGetRoot or onLoadChildren or onLoadItem methods"); }
    public void notifyChildrenChanged(String parent) {}
    public void notifyChildrenChanged(String parent, Bundle options) {}
}
