// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

import android.content.Context;

public final class CookieSyncManager {
    private static final CookieSyncManager ONLY = new CookieSyncManager();
    private CookieSyncManager() {}
    public static CookieSyncManager createInstance(Context context) { return ONLY; }
    public static CookieSyncManager getInstance() { return ONLY; }
    public void sync() {}
    public void startSync() {}
    public void stopSync() {}
}
