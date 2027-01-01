// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import android.net.Uri;
import android.os.Handler;
import java.util.Collection;
import java.util.Collections;

public abstract class ContentObserver {
    private final Handler handler;

    public ContentObserver(Handler handler) {
        this.handler = handler;
    }

    public boolean deliverSelfNotifications() { return false; }
    public void onChange(boolean self) {}
    public void onChange(boolean self, Uri uri) { onChange(self); }
    public void onChange(boolean self, Uri uri, int flags) { onChange(self, uri); }
    public void onChange(boolean self, Collection<Uri> uris, int flags) { for (Uri uri : uris) onChange(self, uri, flags); }
    public final void dispatchChange(boolean self) { dispatchChange(self, null); }
    public final void dispatchChange(boolean self, Uri uri) { dispatchChange(self, uri, 0); }
    public final void dispatchChange(boolean self, Uri uri, int flags) { dispatchChange(self, Collections.singletonList(uri), flags); }

    public final void dispatchChange(boolean self, Collection<Uri> uris, int flags) {
        if (handler == null) onChange(self, uris, flags);
        else handler.post(() -> onChange(self, uris, flags));
    }
}
