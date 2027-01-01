// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.accessibility;

import android.graphics.Rect;

public final class AccessibilityWindowInfo {
    public static final int TYPE_APPLICATION = 1, TYPE_INPUT_METHOD = 2, TYPE_SYSTEM = 3, TYPE_ACCESSIBILITY_OVERLAY = 4,
        TYPE_SPLIT_SCREEN_DIVIDER = 5, TYPE_MAGNIFICATION_OVERLAY = 6, TYPE_WINDOW_CONTROL = 7;
    public AccessibilityWindowInfo() {}
    public AccessibilityWindowInfo(AccessibilityWindowInfo other) {}
    public static AccessibilityWindowInfo obtain() { return new AccessibilityWindowInfo(); }
    public static AccessibilityWindowInfo obtain(AccessibilityWindowInfo other) { return new AccessibilityWindowInfo(); }
    public void recycle() {}
    public CharSequence getTitle() { return null; }
    public int getType() { return TYPE_APPLICATION; }
    public int getLayer() { return 0; }
    public int getId() { return 0; }
    public int getDisplayId() { return 0; }
    public AccessibilityNodeInfo getRoot() { return null; }
    public AccessibilityNodeInfo getAnchor() { return null; }
    public AccessibilityWindowInfo getParent() { return null; }
    public AccessibilityWindowInfo getChild(int index) { return null; }
    public int getChildCount() { return 0; }
    public void getBoundsInScreen(Rect out) { out.set(0, 0, petrel.Host.width(), petrel.Host.height()); }
    public boolean isActive() { return true; }
    public boolean isFocused() { return true; }
    public boolean isAccessibilityFocused() { return false; }
    public boolean isInPictureInPictureMode() { return false; }
}
