// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.content.Intent;
import android.content.IntentSender;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Keeps the shortcuts of the app while it runs. The home screen does not show them yet. */
public class ShortcutManager {
    public static final int FLAG_MATCH_MANIFEST = 1, FLAG_MATCH_DYNAMIC = 2, FLAG_MATCH_PINNED = 4, FLAG_MATCH_CACHED = 8;
    private static final ShortcutManager ONE = new ShortcutManager();
    private final LinkedHashMap<String, ShortcutInfo> all = new LinkedHashMap<>();

    ShortcutManager() {}

    public static ShortcutManager petrelGet() { return ONE; }

    public synchronized boolean setDynamicShortcuts(List<ShortcutInfo> list) {
        all.clear();
        return addDynamicShortcuts(list);
    }

    public synchronized boolean addDynamicShortcuts(List<ShortcutInfo> list) {
        for (ShortcutInfo one : list) all.put(one.getId(), one);
        return true;
    }

    public synchronized void pushDynamicShortcut(ShortcutInfo one) { all.put(one.getId(), one); }
    public synchronized List<ShortcutInfo> getDynamicShortcuts() { return new ArrayList<>(all.values()); }
    public List<ShortcutInfo> getManifestShortcuts() { return new ArrayList<>(); }
    public List<ShortcutInfo> getPinnedShortcuts() { return new ArrayList<>(); }
    public List<ShortcutInfo> getShortcuts(int flags) { return (flags & FLAG_MATCH_DYNAMIC) != 0 ? getDynamicShortcuts() : new ArrayList<>(); }
    public synchronized void removeDynamicShortcuts(List<String> ids) { all.keySet().removeAll(ids); }
    public synchronized void removeAllDynamicShortcuts() { all.clear(); }
    public void removeLongLivedShortcuts(List<String> ids) { removeDynamicShortcuts(ids); }

    public synchronized boolean updateShortcuts(List<ShortcutInfo> list) {
        for (ShortcutInfo one : list) if (all.containsKey(one.getId())) all.put(one.getId(), one);
        return true;
    }

    public void disableShortcuts(List<String> ids) { removeDynamicShortcuts(ids); }
    public void disableShortcuts(List<String> ids, CharSequence message) { removeDynamicShortcuts(ids); }
    public void enableShortcuts(List<String> ids) {}
    public int getMaxShortcutCountPerActivity() { return 15; }
    public boolean isRateLimitingActive() { return false; }
    public int getIconMaxWidth() { return Math.round(48 * petrel.Host.density()); }
    public int getIconMaxHeight() { return getIconMaxWidth(); }
    public void reportShortcutUsed(String id) {}
    public boolean isRequestPinShortcutSupported() { return false; }
    public boolean requestPinShortcut(ShortcutInfo one, IntentSender done) { return false; }

    public Intent createShortcutResultIntent(ShortcutInfo one) {
        return new Intent().putExtra(Intent.EXTRA_SHORTCUT_NAME, one.getShortLabel()).putExtra(Intent.EXTRA_SHORTCUT_INTENT, one.getIntent());
    }
}
