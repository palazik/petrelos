// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.accessibility;

import android.os.Parcelable;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

public class AccessibilityRecord {
    private boolean checked;
    public boolean isChecked() { return checked; }
    public void setChecked(boolean value) { checked = value; }
    private boolean enabled;
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean value) { enabled = value; }
    private boolean password;
    public boolean isPassword() { return password; }
    public void setPassword(boolean value) { password = value; }
    private boolean fullScreen;
    public boolean isFullScreen() { return fullScreen; }
    public void setFullScreen(boolean value) { fullScreen = value; }
    private boolean scrollable;
    public boolean isScrollable() { return scrollable; }
    public void setScrollable(boolean value) { scrollable = value; }
    private boolean importantForAccessibility;
    public boolean isImportantForAccessibility() { return importantForAccessibility; }
    public void setImportantForAccessibility(boolean value) { importantForAccessibility = value; }
    private int itemCount;
    public int getItemCount() { return itemCount; }
    public void setItemCount(int value) { itemCount = value; }
    private int currentItemIndex;
    public int getCurrentItemIndex() { return currentItemIndex; }
    public void setCurrentItemIndex(int value) { currentItemIndex = value; }
    private int fromIndex;
    public int getFromIndex() { return fromIndex; }
    public void setFromIndex(int value) { fromIndex = value; }
    private int toIndex;
    public int getToIndex() { return toIndex; }
    public void setToIndex(int value) { toIndex = value; }
    private int scrollX;
    public int getScrollX() { return scrollX; }
    public void setScrollX(int value) { scrollX = value; }
    private int scrollY;
    public int getScrollY() { return scrollY; }
    public void setScrollY(int value) { scrollY = value; }
    private int scrollDeltaX;
    public int getScrollDeltaX() { return scrollDeltaX; }
    public void setScrollDeltaX(int value) { scrollDeltaX = value; }
    private int scrollDeltaY;
    public int getScrollDeltaY() { return scrollDeltaY; }
    public void setScrollDeltaY(int value) { scrollDeltaY = value; }
    private int maxScrollX;
    public int getMaxScrollX() { return maxScrollX; }
    public void setMaxScrollX(int value) { maxScrollX = value; }
    private int maxScrollY;
    public int getMaxScrollY() { return maxScrollY; }
    public void setMaxScrollY(int value) { maxScrollY = value; }
    private int addedCount;
    public int getAddedCount() { return addedCount; }
    public void setAddedCount(int value) { addedCount = value; }
    private int removedCount;
    public int getRemovedCount() { return removedCount; }
    public void setRemovedCount(int value) { removedCount = value; }
    private int displayId;
    public int getDisplayId() { return displayId; }
    public void setDisplayId(int value) { displayId = value; }
    private CharSequence className;
    public CharSequence getClassName() { return className; }
    public void setClassName(CharSequence value) { className = value; }
    private CharSequence beforeText;
    public CharSequence getBeforeText() { return beforeText; }
    public void setBeforeText(CharSequence value) { beforeText = value; }
    private CharSequence contentDescription;
    public CharSequence getContentDescription() { return contentDescription; }
    public void setContentDescription(CharSequence value) { contentDescription = value; }
    private Parcelable parcelableData;
    public Parcelable getParcelableData() { return parcelableData; }
    public void setParcelableData(Parcelable value) { parcelableData = value; }
    private final ArrayList<CharSequence> texts = new ArrayList<>(1);
    private View source;

    public AccessibilityRecord() {}
    public AccessibilityRecord(AccessibilityRecord other) { take(other); }

    void take(AccessibilityRecord other) {
        checked = other.checked;
        enabled = other.enabled;
        password = other.password;
        fullScreen = other.fullScreen;
        scrollable = other.scrollable;
        importantForAccessibility = other.importantForAccessibility;
        itemCount = other.itemCount;
        currentItemIndex = other.currentItemIndex;
        fromIndex = other.fromIndex;
        toIndex = other.toIndex;
        scrollX = other.scrollX;
        scrollY = other.scrollY;
        scrollDeltaX = other.scrollDeltaX;
        scrollDeltaY = other.scrollDeltaY;
        maxScrollX = other.maxScrollX;
        maxScrollY = other.maxScrollY;
        addedCount = other.addedCount;
        removedCount = other.removedCount;
        displayId = other.displayId;
        className = other.className;
        beforeText = other.beforeText;
        contentDescription = other.contentDescription;
        parcelableData = other.parcelableData;
        source = other.source;
        texts.clear();
        texts.addAll(other.texts);
    }

    public void setSource(View view) { source = view; }
    public void setSource(View view, int id) { source = view; }
    public AccessibilityNodeInfo getSource() { return source == null ? null : source.createAccessibilityNodeInfo(); }
    public AccessibilityNodeInfo getSource(int strategy) { return getSource(); }
    public int getWindowId() { return 0; }
    public List<CharSequence> getText() { return texts; }
    public static AccessibilityRecord obtain() { return new AccessibilityRecord(); }
    public static AccessibilityRecord obtain(AccessibilityRecord other) { return new AccessibilityRecord(other); }
    public void recycle() {}
}
