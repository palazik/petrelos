// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;

public interface ViewParent {
    void requestLayout();
    boolean isLayoutRequested();
    void requestTransparentRegion(View child);
    void invalidateChild(View child, Rect area);
    ViewParent invalidateChildInParent(int[] location, Rect area);
    ViewParent getParent();
    void requestChildFocus(View child, View focused);
    void recomputeViewAttributes(View child);
    void clearChildFocus(View child);
    boolean getChildVisibleRect(View child, Rect area, android.graphics.Point offset);
    View focusSearch(View from, int direction);
    void bringChildToFront(View child);
    void focusableViewAvailable(View view);
    boolean showContextMenuForChild(View view);
    void createContextMenu(ContextMenu menu);
    ActionMode startActionModeForChild(View view, ActionMode.Callback callback);
    void childDrawableStateChanged(View child);
    void requestDisallowInterceptTouchEvent(boolean disallow);
    boolean requestChildRectangleOnScreen(View child, Rect area, boolean immediate);
    boolean requestSendAccessibilityEvent(View child, AccessibilityEvent event);
    void childHasTransientStateChanged(View child, boolean has);
    void requestFitSystemWindows();
    ViewParent getParentForAccessibility();
    void notifySubtreeAccessibilityStateChanged(View child, View source, int type);
    boolean canResolveLayoutDirection();
    boolean isLayoutDirectionResolved();
    int getLayoutDirection();
    boolean canResolveTextDirection();
    boolean isTextDirectionResolved();
    int getTextDirection();
    boolean canResolveTextAlignment();
    boolean isTextAlignmentResolved();
    int getTextAlignment();
    boolean onStartNestedScroll(View child, View target, int axes);
    void onNestedScrollAccepted(View child, View target, int axes);
    void onStopNestedScroll(View target);
    void onNestedScroll(View target, int dx, int dy, int restX, int restY);
    void onNestedPreScroll(View target, int dx, int dy, int[] used);
    boolean onNestedFling(View target, float vx, float vy, boolean used);
    boolean onNestedPreFling(View target, float vx, float vy);
    boolean onNestedPrePerformAccessibilityAction(View target, int action, Bundle arguments);
    default boolean showContextMenuForChild(View view, float x, float y) { return false; }
    default ActionMode startActionModeForChild(View view, ActionMode.Callback callback, int type) { return null; }
    default void onDescendantInvalidated(View child, View target) {}
    default View keyboardNavigationClusterSearch(View from, int direction) { return null; }
}
