// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.ProviderInfo;
import java.util.HashMap;

/** Finds the content providers of the app itself. */
public final class Resolver extends ContentResolver {
    private static final HashMap<String, ContentProvider> RUNNING = new HashMap<>();
    private static Resolver one;

    private Resolver(Context context) {
        super(context);
    }

    public static synchronized Resolver get() {
        if (one == null) one = new Resolver(AppContext.app());
        return one;
    }

    protected ContentProvider petrelProvider(String authority) {
        if (Documents.AUTHORITY.equals(authority)) return Documents.get();
        ProviderInfo info = authority == null ? null : Manifest.get().provider(authority);
        return info == null || !Manifest.get().enabled(info) ? null : start(info);
    }

    /** Makes a provider, if it is not there yet. */
    static ContentProvider start(ProviderInfo info) {
        synchronized (RUNNING) {
            ContentProvider known = RUNNING.get(info.name);
            if (known != null) return known;
            try {
                known = AppContext.factory().instantiateProvider(ClassLoader.getSystemClassLoader(), info.name);
            } catch (ReflectiveOperationException | ClassCastException e) {
                throw new RuntimeException("Unable to get provider " + info.name + ": " + e, e);
            }
            RUNNING.put(info.name, known);
            known.attachInfo(AppContext.app(), info);
            return known;
        }
    }
}
