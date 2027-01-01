// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.ComponentName;
import android.content.Intent;

public interface Menu {
    public static final int USER_MASK = 65535, USER_SHIFT = 0, CATEGORY_MASK = -65536, CATEGORY_SHIFT = 16,
        SUPPORTED_MODIFIERS_MASK = 69647, NONE = 0, FIRST = 1, CATEGORY_CONTAINER = 65536, CATEGORY_SYSTEM = 131072,
        CATEGORY_SECONDARY = 196608, CATEGORY_ALTERNATIVE = 262144, FLAG_APPEND_TO_GROUP = 1, FLAG_PERFORM_NO_CLOSE = 1,
        FLAG_ALWAYS_PERFORM_CLOSE = 2;
    MenuItem add(CharSequence title);
    MenuItem add(int title);
    MenuItem add(int group, int id, int order, CharSequence title);
    MenuItem add(int group, int id, int order, int title);
    SubMenu addSubMenu(CharSequence title);
    SubMenu addSubMenu(int title);
    SubMenu addSubMenu(int group, int id, int order, CharSequence title);
    SubMenu addSubMenu(int group, int id, int order, int title);
    int addIntentOptions(int group, int id, int order, ComponentName caller, Intent[] specifics, Intent intent, int flags, MenuItem[] out);
    void removeItem(int id);
    void removeGroup(int group);
    void clear();
    void setGroupCheckable(int group, boolean checkable, boolean exclusive);
    void setGroupVisible(int group, boolean visible);
    void setGroupEnabled(int group, boolean enabled);
    boolean hasVisibleItems();
    MenuItem findItem(int id);
    int size();
    MenuItem getItem(int index);
    void close();
    boolean performShortcut(int code, KeyEvent event, int flags);
    boolean isShortcutKey(int code, KeyEvent event);
    boolean performIdentifierAction(int id, int flags);
    void setQwertyMode(boolean on);
    default void setGroupDividerEnabled(boolean on) {}
}
