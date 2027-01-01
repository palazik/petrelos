// SPDX-License-Identifier: GPL-3.0-or-later
package android.database;

import android.net.Uri;

public class ContentObservable extends Observable<ContentObserver> {
    public void registerObserver(ContentObserver observer) { super.registerObserver(observer); }
    public void dispatchChange(boolean self) { dispatchChange(self, null); }

    public void dispatchChange(boolean self, Uri uri) {
        synchronized (mObservers) {
            for (ContentObserver one : mObservers) if (!self || one.deliverSelfNotifications()) one.dispatchChange(self, uri);
        }
    }

    public void notifyChange(boolean self) {
        synchronized (mObservers) {
            for (ContentObserver one : mObservers) one.onChange(self, null);
        }
    }
}
