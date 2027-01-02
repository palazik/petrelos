// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.accessibility;

import android.graphics.Rect;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.view.View;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What somebody who cannot see the screen would be told about a view. */
public class AccessibilityNodeInfo implements Parcelable {
    public static final int UNDEFINED_CONNECTION_ID = -1, UNDEFINED_SELECTION_INDEX = -1, UNDEFINED_ITEM_ID = 2147483647,
        ROOT_ITEM_ID = 2147483646, LEASHED_ITEM_ID = 2147483645, FLAG_PREFETCH_ANCESTORS = 1, FLAG_PREFETCH_SIBLINGS = 2,
        FLAG_PREFETCH_DESCENDANTS_HYBRID = 4, FLAG_PREFETCH_DESCENDANTS_DEPTH_FIRST = 8,
        FLAG_PREFETCH_DESCENDANTS_BREADTH_FIRST = 16, FLAG_PREFETCH_UNINTERRUPTIBLE = 32, FLAG_PREFETCH_MASK = 63,
        FLAG_PREFETCH_DESCENDANTS_MASK = 28, MAX_NUMBER_OF_PREFETCHED_NODES = 50,
        FLAG_SERVICE_REQUESTS_INCLUDE_NOT_IMPORTANT_VIEWS = 128, FLAG_SERVICE_REQUESTS_REPORT_VIEW_IDS = 256,
        FLAG_SERVICE_IS_ACCESSIBILITY_TOOL = 512, FLAG_REPORT_MASK = 896, ACTION_FOCUS = 1, ACTION_CLEAR_FOCUS = 2,
        ACTION_SELECT = 4, ACTION_CLEAR_SELECTION = 8, ACTION_CLICK = 16, ACTION_LONG_CLICK = 32,
        ACTION_ACCESSIBILITY_FOCUS = 64, ACTION_CLEAR_ACCESSIBILITY_FOCUS = 128, ACTION_NEXT_AT_MOVEMENT_GRANULARITY = 256,
        ACTION_PREVIOUS_AT_MOVEMENT_GRANULARITY = 512, ACTION_NEXT_HTML_ELEMENT = 1024, ACTION_PREVIOUS_HTML_ELEMENT = 2048,
        ACTION_SCROLL_FORWARD = 4096, ACTION_SCROLL_BACKWARD = 8192, ACTION_COPY = 16384, ACTION_PASTE = 32768,
        ACTION_CUT = 65536, ACTION_SET_SELECTION = 131072, ACTION_EXPAND = 262144, ACTION_COLLAPSE = 524288,
        ACTION_DISMISS = 1048576, ACTION_SET_TEXT = 2097152, LAST_LEGACY_STANDARD_ACTION = 2097152,
        EXPANDED_STATE_UNDEFINED = 0, EXPANDED_STATE_COLLAPSED = 1, EXPANDED_STATE_PARTIAL = 2, EXPANDED_STATE_FULL = 3,
        FOCUS_INPUT = 1, FOCUS_ACCESSIBILITY = 2, MOVEMENT_GRANULARITY_CHARACTER = 1, MOVEMENT_GRANULARITY_WORD = 2,
        MOVEMENT_GRANULARITY_LINE = 4, MOVEMENT_GRANULARITY_PARAGRAPH = 8, MOVEMENT_GRANULARITY_PAGE = 16,
        EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_MAX_LENGTH = 20000, CHECKED_STATE_FALSE = 0, CHECKED_STATE_TRUE = 1,
        CHECKED_STATE_PARTIAL = 2;
    public static final String ACTION_ARGUMENT_MOVEMENT_GRANULARITY_INT = "ACTION_ARGUMENT_MOVEMENT_GRANULARITY_INT",
        ACTION_ARGUMENT_HTML_ELEMENT_STRING = "ACTION_ARGUMENT_HTML_ELEMENT_STRING",
        ACTION_ARGUMENT_SELECTION_PARCELABLE = "android.view.accessibility.action.ARGUMENT_SELECTION_PARCELABLE",
        ACTION_ARGUMENT_EXTEND_SELECTION_BOOLEAN = "ACTION_ARGUMENT_EXTEND_SELECTION_BOOLEAN",
        ACTION_ARGUMENT_SELECTION_START_INT = "ACTION_ARGUMENT_SELECTION_START_INT",
        ACTION_ARGUMENT_SELECTION_END_INT = "ACTION_ARGUMENT_SELECTION_END_INT",
        ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE = "ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE",
        ACTION_ARGUMENT_ROW_INT = "android.view.accessibility.action.ARGUMENT_ROW_INT",
        ACTION_ARGUMENT_COLUMN_INT = "android.view.accessibility.action.ARGUMENT_COLUMN_INT",
        ACTION_ARGUMENT_PROGRESS_VALUE = "android.view.accessibility.action.ARGUMENT_PROGRESS_VALUE",
        ACTION_ARGUMENT_MOVE_WINDOW_X = "ACTION_ARGUMENT_MOVE_WINDOW_X",
        ACTION_ARGUMENT_MOVE_WINDOW_Y = "ACTION_ARGUMENT_MOVE_WINDOW_Y",
        ACTION_ARGUMENT_ACCESSIBLE_CLICKABLE_SPAN = "android.view.accessibility.action.ACTION_ARGUMENT_ACCESSIBLE_CLICKABLE_SPAN",
        ACTION_ARGUMENT_PRESS_AND_HOLD_DURATION_MILLIS_INT = "android.view.accessibility.action.ARGUMENT_PRESS_AND_HOLD_DURATION_MILLIS_INT",
        ACTION_ARGUMENT_DIRECTION_INT = "android.view.accessibility.action.ARGUMENT_DIRECTION_INT",
        ACTION_ARGUMENT_SCROLL_AMOUNT_FLOAT = "android.view.accessibility.action.ARGUMENT_SCROLL_AMOUNT_FLOAT",
        EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY = "android.view.accessibility.extra.DATA_TEXT_CHARACTER_LOCATION_KEY",
        EXTRA_DATA_TEXT_CHARACTER_LOCATION_IN_WINDOW_KEY = "android.view.accessibility.extra.DATA_TEXT_CHARACTER_LOCATION_IN_WINDOW_KEY",
        EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX = "android.view.accessibility.extra.DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX",
        EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH = "android.view.accessibility.extra.DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH",
        EXTRA_DATA_RENDERING_INFO_KEY = "android.view.accessibility.extra.DATA_RENDERING_INFO_KEY",
        EXTRA_DATA_REQUESTED_KEY = "android.view.accessibility.AccessibilityNodeInfo.extra_data_requested";
    public static final Creator<AccessibilityNodeInfo> CREATOR = new Creator<AccessibilityNodeInfo>() {
        public AccessibilityNodeInfo createFromParcel(Parcel in) { return new AccessibilityNodeInfo(); }
        public AccessibilityNodeInfo[] newArray(int size) { return new AccessibilityNodeInfo[size]; }
    };

    public static final class AccessibilityAction implements Parcelable {
        public static final AccessibilityAction
            ACTION_FOCUS = new AccessibilityAction(1, null),
            ACTION_CLEAR_FOCUS = new AccessibilityAction(2, null),
            ACTION_SELECT = new AccessibilityAction(4, null),
            ACTION_CLEAR_SELECTION = new AccessibilityAction(8, null),
            ACTION_CLICK = new AccessibilityAction(16, null),
            ACTION_LONG_CLICK = new AccessibilityAction(32, null),
            ACTION_ACCESSIBILITY_FOCUS = new AccessibilityAction(64, null),
            ACTION_CLEAR_ACCESSIBILITY_FOCUS = new AccessibilityAction(128, null),
            ACTION_NEXT_AT_MOVEMENT_GRANULARITY = new AccessibilityAction(256, null),
            ACTION_PREVIOUS_AT_MOVEMENT_GRANULARITY = new AccessibilityAction(512, null),
            ACTION_NEXT_HTML_ELEMENT = new AccessibilityAction(1024, null),
            ACTION_PREVIOUS_HTML_ELEMENT = new AccessibilityAction(2048, null),
            ACTION_SCROLL_FORWARD = new AccessibilityAction(4096, null),
            ACTION_SCROLL_BACKWARD = new AccessibilityAction(8192, null),
            ACTION_COPY = new AccessibilityAction(16384, null),
            ACTION_PASTE = new AccessibilityAction(32768, null),
            ACTION_CUT = new AccessibilityAction(65536, null),
            ACTION_SET_SELECTION = new AccessibilityAction(131072, null),
            ACTION_EXPAND = new AccessibilityAction(262144, null),
            ACTION_COLLAPSE = new AccessibilityAction(524288, null),
            ACTION_DISMISS = new AccessibilityAction(1048576, null),
            ACTION_SET_TEXT = new AccessibilityAction(2097152, null),
            ACTION_SHOW_ON_SCREEN = new AccessibilityAction(16908342, null),
            ACTION_SCROLL_TO_POSITION = new AccessibilityAction(16908343, null),
            ACTION_SCROLL_IN_DIRECTION = new AccessibilityAction(16908382, null),
            ACTION_SCROLL_UP = new AccessibilityAction(16908344, null),
            ACTION_SCROLL_LEFT = new AccessibilityAction(16908345, null),
            ACTION_SCROLL_DOWN = new AccessibilityAction(16908346, null),
            ACTION_SCROLL_RIGHT = new AccessibilityAction(16908347, null),
            ACTION_PAGE_UP = new AccessibilityAction(16908358, null),
            ACTION_PAGE_DOWN = new AccessibilityAction(16908359, null),
            ACTION_PAGE_LEFT = new AccessibilityAction(16908360, null),
            ACTION_PAGE_RIGHT = new AccessibilityAction(16908361, null),
            ACTION_CONTEXT_CLICK = new AccessibilityAction(16908348, null),
            ACTION_SET_PROGRESS = new AccessibilityAction(16908349, null),
            ACTION_MOVE_WINDOW = new AccessibilityAction(16908354, null),
            ACTION_SHOW_TOOLTIP = new AccessibilityAction(16908356, null),
            ACTION_HIDE_TOOLTIP = new AccessibilityAction(16908357, null),
            ACTION_PRESS_AND_HOLD = new AccessibilityAction(16908362, null),
            ACTION_IME_ENTER = new AccessibilityAction(16908372, null),
            ACTION_DRAG_START = new AccessibilityAction(16908373, null),
            ACTION_DRAG_DROP = new AccessibilityAction(16908374, null),
            ACTION_DRAG_CANCEL = new AccessibilityAction(16908375, null),
            ACTION_SHOW_TEXT_SUGGESTIONS = new AccessibilityAction(16908376, null),
            ACTION_SET_EXTENDED_SELECTION = new AccessibilityAction(16908383, null);
        public static final Creator<AccessibilityAction> CREATOR = new Creator<AccessibilityAction>() {
            public AccessibilityAction createFromParcel(Parcel in) { return new AccessibilityAction(in.readInt(), null); }
            public AccessibilityAction[] newArray(int size) { return new AccessibilityAction[size]; }
        };

        private final int id;
        private final CharSequence label;
        public AccessibilityAction(int id, CharSequence label) { this.id = id; this.label = label; }
        public int getId() { return id; }
        public CharSequence getLabel() { return label; }
        public int hashCode() { return id; }
        public boolean equals(Object other) { return other instanceof AccessibilityAction && ((AccessibilityAction) other).id == id; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeInt(id); }
        public String toString() { return "AccessibilityAction: " + id + " - " + label; }
    }

    public static final class RangeInfo {
        public static final int RANGE_TYPE_INT = 0, RANGE_TYPE_FLOAT = 1, RANGE_TYPE_PERCENT = 2,
            RANGE_TYPE_INDETERMINATE = 3;
        private final int type;
        private final float min, max, current;
        public RangeInfo(int type, float min, float max, float current) { this.type = type; this.min = min; this.max = max; this.current = current; }
        public static RangeInfo obtain(int type, float min, float max, float current) { return new RangeInfo(type, min, max, current); }
        public int getType() { return type; }
        public float getMin() { return min; }
        public float getMax() { return max; }
        public float getCurrent() { return current; }
    }

    public static final class CollectionInfo {
        public static final int SELECTION_MODE_NONE = 0, SELECTION_MODE_SINGLE = 1, SELECTION_MODE_MULTIPLE = 2,
            UNDEFINED = -1;
        private final int rows, columns, mode;
        private final boolean tree;
        public CollectionInfo(int rows, int columns, boolean tree) { this(rows, columns, tree, 0); }
        public CollectionInfo(int rows, int columns, boolean tree, int mode) { this.rows = rows; this.columns = columns; this.tree = tree; this.mode = mode; }
        public static CollectionInfo obtain(int rows, int columns, boolean tree) { return new CollectionInfo(rows, columns, tree, 0); }
        public static CollectionInfo obtain(int rows, int columns, boolean tree, int mode) { return new CollectionInfo(rows, columns, tree, mode); }
        public int getRowCount() { return rows; }
        public int getColumnCount() { return columns; }
        public boolean isHierarchical() { return tree; }
        public int getSelectionMode() { return mode; }
    }

    public static final class CollectionItemInfo {
        private int row, rows = 1, column, columns = 1;
        private boolean heading, selected;
        private String rowTitle, columnTitle;
        private CollectionItemInfo() {}
        public CollectionItemInfo(int row, int rows, int column, int columns, boolean heading) { this(row, rows, column, columns, heading, false); }
        public CollectionItemInfo(int row, int rows, int column, int columns, boolean heading, boolean selected) { this.row = row; this.rows = rows; this.column = column; this.columns = columns; this.heading = heading; this.selected = selected; }
        public static CollectionItemInfo obtain(int row, int rows, int column, int columns, boolean heading) { return new CollectionItemInfo(row, rows, column, columns, heading, false); }
        public static CollectionItemInfo obtain(int row, int rows, int column, int columns, boolean heading, boolean selected) { return new CollectionItemInfo(row, rows, column, columns, heading, selected); }
        public int getRowIndex() { return row; }
        public int getRowSpan() { return rows; }
        public int getColumnIndex() { return column; }
        public int getColumnSpan() { return columns; }
        public boolean isHeading() { return heading; }
        public boolean isSelected() { return selected; }
        public String getRowTitle() { return rowTitle; }
        public String getColumnTitle() { return columnTitle; }

        public static final class Builder {
            private final CollectionItemInfo made = new CollectionItemInfo();
            public Builder setRowIndex(int value) { made.row = value; return this; }
            public Builder setRowSpan(int value) { made.rows = value; return this; }
            public Builder setColumnIndex(int value) { made.column = value; return this; }
            public Builder setColumnSpan(int value) { made.columns = value; return this; }
            public Builder setHeading(boolean value) { made.heading = value; return this; }
            public Builder setSelected(boolean value) { made.selected = value; return this; }
            public Builder setRowTitle(String value) { made.rowTitle = value; return this; }
            public Builder setColumnTitle(String value) { made.columnTitle = value; return this; }
            public CollectionItemInfo build() { return made; }
        }
    }

    public static final class ExtraRenderingInfo {
        private ExtraRenderingInfo() {}
        public android.util.Size getLayoutSize() { return null; }
        public float getTextSizeInPx() { return -1; }
        public int getTextSizeUnit() { return -1; }
    }

    public static final class TouchDelegateInfo {
        private final Map<android.graphics.Region, View> all;
        public TouchDelegateInfo(Map<android.graphics.Region, View> all) { this.all = all; }
        public int getRegionCount() { return all.size(); }
        public android.graphics.Region getRegionAt(int index) { return new ArrayList<>(all.keySet()).get(index); }
        public AccessibilityNodeInfo getTargetForRegion(android.graphics.Region region) { return null; }
    }

    private boolean checkable;
    public boolean isCheckable() { return checkable; }
    public void setCheckable(boolean value) { checkable = value; }
    private int checked;
    public boolean isChecked() { return checked == CHECKED_STATE_TRUE; }
    public void setChecked(boolean value) { checked = value ? CHECKED_STATE_TRUE : CHECKED_STATE_FALSE; }
    public int getChecked() { return checked; }

    public void setChecked(int state) {
        if (state < CHECKED_STATE_FALSE || state > CHECKED_STATE_PARTIAL) throw new IllegalArgumentException("Unknown checked state: " + state);
        checked = state;
    }
    private boolean focusable;
    public boolean isFocusable() { return focusable; }
    public void setFocusable(boolean value) { focusable = value; }
    private boolean focused;
    public boolean isFocused() { return focused; }
    public void setFocused(boolean value) { focused = value; }
    private boolean visibleToUser;
    public boolean isVisibleToUser() { return visibleToUser; }
    public void setVisibleToUser(boolean value) { visibleToUser = value; }
    private boolean accessibilityFocused;
    public boolean isAccessibilityFocused() { return accessibilityFocused; }
    public void setAccessibilityFocused(boolean value) { accessibilityFocused = value; }
    private boolean selected;
    public boolean isSelected() { return selected; }
    public void setSelected(boolean value) { selected = value; }
    private boolean clickable;
    public boolean isClickable() { return clickable; }
    public void setClickable(boolean value) { clickable = value; }
    private boolean longClickable;
    public boolean isLongClickable() { return longClickable; }
    public void setLongClickable(boolean value) { longClickable = value; }
    private boolean enabled;
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean value) { enabled = value; }
    private boolean password;
    public boolean isPassword() { return password; }
    public void setPassword(boolean value) { password = value; }
    private boolean scrollable;
    public boolean isScrollable() { return scrollable; }
    public void setScrollable(boolean value) { scrollable = value; }
    private boolean granularScrollingSupported;
    public boolean isGranularScrollingSupported() { return granularScrollingSupported; }
    public void setGranularScrollingSupported(boolean value) { granularScrollingSupported = value; }
    private boolean textSelectable;
    public boolean isTextSelectable() { return textSelectable; }
    public void setTextSelectable(boolean value) { textSelectable = value; }
    private boolean requestInitialAccessibilityFocus;
    public boolean hasRequestInitialAccessibilityFocus() { return requestInitialAccessibilityFocus; }
    public void setRequestInitialAccessibilityFocus(boolean value) { requestInitialAccessibilityFocus = value; }
    private boolean editable;
    public boolean isEditable() { return editable; }
    public void setEditable(boolean value) { editable = value; }
    private boolean accessibilityDataSensitive;
    public boolean isAccessibilityDataSensitive() { return accessibilityDataSensitive; }
    public void setAccessibilityDataSensitive(boolean value) { accessibilityDataSensitive = value; }
    private boolean contentInvalid;
    public boolean isContentInvalid() { return contentInvalid; }
    public void setContentInvalid(boolean value) { contentInvalid = value; }
    private boolean contextClickable;
    public boolean isContextClickable() { return contextClickable; }
    public void setContextClickable(boolean value) { contextClickable = value; }
    private boolean multiLine;
    public boolean isMultiLine() { return multiLine; }
    public void setMultiLine(boolean value) { multiLine = value; }
    private boolean canOpenPopup;
    public boolean canOpenPopup() { return canOpenPopup; }
    public void setCanOpenPopup(boolean value) { canOpenPopup = value; }
    private boolean dismissable;
    public boolean isDismissable() { return dismissable; }
    public void setDismissable(boolean value) { dismissable = value; }
    private boolean importantForAccessibility;
    public boolean isImportantForAccessibility() { return importantForAccessibility; }
    public void setImportantForAccessibility(boolean value) { importantForAccessibility = value; }
    private boolean screenReaderFocusable;
    public boolean isScreenReaderFocusable() { return screenReaderFocusable; }
    public void setScreenReaderFocusable(boolean value) { screenReaderFocusable = value; }
    private boolean showingHintText;
    public boolean isShowingHintText() { return showingHintText; }
    public void setShowingHintText(boolean value) { showingHintText = value; }
    private boolean heading;
    public boolean isHeading() { return heading; }
    public void setHeading(boolean value) { heading = value; }
    private boolean textEntryKey;
    public boolean isTextEntryKey() { return textEntryKey; }
    public void setTextEntryKey(boolean value) { textEntryKey = value; }
    private boolean fieldRequired;
    public boolean isFieldRequired() { return fieldRequired; }
    public void setFieldRequired(boolean value) { fieldRequired = value; }
    private int maxTextLength;
    public int getMaxTextLength() { return maxTextLength; }
    public void setMaxTextLength(int value) { maxTextLength = value; }
    private int movementGranularities;
    public int getMovementGranularities() { return movementGranularities; }
    public void setMovementGranularities(int value) { movementGranularities = value; }
    private int expandedState;
    public int getExpandedState() { return expandedState; }
    public void setExpandedState(int value) { expandedState = value; }
    private int drawingOrder;
    public int getDrawingOrder() { return drawingOrder; }
    public void setDrawingOrder(int value) { drawingOrder = value; }
    private int liveRegion;
    public int getLiveRegion() { return liveRegion; }
    public void setLiveRegion(int value) { liveRegion = value; }
    private int inputType;
    public int getInputType() { return inputType; }
    public void setInputType(int value) { inputType = value; }
    private CharSequence packageName;
    public CharSequence getPackageName() { return packageName; }
    public void setPackageName(CharSequence value) { packageName = value; }
    private CharSequence className;
    public CharSequence getClassName() { return className; }
    public void setClassName(CharSequence value) { className = value; }
    private CharSequence text;
    public CharSequence getText() { return text; }
    public void setText(CharSequence value) { text = value; }
    private CharSequence hintText;
    public CharSequence getHintText() { return hintText; }
    public void setHintText(CharSequence value) { hintText = value; }
    private CharSequence error;
    public CharSequence getError() { return error; }
    public void setError(CharSequence value) { error = value; }
    private CharSequence stateDescription;
    public CharSequence getStateDescription() { return stateDescription; }
    public void setStateDescription(CharSequence value) { stateDescription = value; }
    private CharSequence contentDescription;
    public CharSequence getContentDescription() { return contentDescription; }
    public void setContentDescription(CharSequence value) { contentDescription = value; }
    private CharSequence supplementalDescription;
    public CharSequence getSupplementalDescription() { return supplementalDescription; }
    public void setSupplementalDescription(CharSequence value) { supplementalDescription = value; }
    private CharSequence tooltipText;
    public CharSequence getTooltipText() { return tooltipText; }
    public void setTooltipText(CharSequence value) { tooltipText = value; }
    private CharSequence paneTitle;
    public CharSequence getPaneTitle() { return paneTitle; }
    public void setPaneTitle(CharSequence value) { paneTitle = value; }
    private CharSequence containerTitle;
    public CharSequence getContainerTitle() { return containerTitle; }
    public void setContainerTitle(CharSequence value) { containerTitle = value; }
    private String uniqueId;
    public String getUniqueId() { return uniqueId; }
    public void setUniqueId(String value) { uniqueId = value; }
    private String viewIdResourceName;
    public String getViewIdResourceName() { return viewIdResourceName; }
    public void setViewIdResourceName(String value) { viewIdResourceName = value; }
    private CollectionInfo collectionInfo;
    public CollectionInfo getCollectionInfo() { return collectionInfo; }
    public void setCollectionInfo(CollectionInfo value) { collectionInfo = value; }
    private CollectionItemInfo collectionItemInfo;
    public CollectionItemInfo getCollectionItemInfo() { return collectionItemInfo; }
    public void setCollectionItemInfo(CollectionItemInfo value) { collectionItemInfo = value; }
    private RangeInfo rangeInfo;
    public RangeInfo getRangeInfo() { return rangeInfo; }
    public void setRangeInfo(RangeInfo value) { rangeInfo = value; }
    private ExtraRenderingInfo extraRenderingInfo;
    public ExtraRenderingInfo getExtraRenderingInfo() { return extraRenderingInfo; }
    public void setExtraRenderingInfo(ExtraRenderingInfo value) { extraRenderingInfo = value; }
    private TouchDelegateInfo touchDelegateInfo;
    public TouchDelegateInfo getTouchDelegateInfo() { return touchDelegateInfo; }
    public void setTouchDelegateInfo(TouchDelegateInfo value) { touchDelegateInfo = value; }
    private List<String> availableExtraData;
    public List<String> getAvailableExtraData() { return availableExtraData; }
    public void setAvailableExtraData(List<String> value) { availableExtraData = value; }
    private java.time.Duration minDurationBetweenContentChanges;
    public java.time.Duration getMinDurationBetweenContentChanges() { return minDurationBetweenContentChanges; }
    public void setMinDurationBetweenContentChanges(java.time.Duration value) { minDurationBetweenContentChanges = value; }
    private final Rect inParent = new Rect(), onScreen = new Rect(), inWindow = new Rect();
    private final ArrayList<AccessibilityAction> actions = new ArrayList<>(4);
    private final ArrayList<View> children = new ArrayList<>(0);
    private View source, parent;
    private Bundle extras;
    private int from = -1, to = -1;

    public AccessibilityNodeInfo() {}
    public AccessibilityNodeInfo(View source) { this.source = source; }
    public AccessibilityNodeInfo(View source, int id) { this.source = source; }

    public AccessibilityNodeInfo(AccessibilityNodeInfo other) {
        checkable = other.checkable;
        checked = other.checked;
        focusable = other.focusable;
        focused = other.focused;
        visibleToUser = other.visibleToUser;
        accessibilityFocused = other.accessibilityFocused;
        selected = other.selected;
        clickable = other.clickable;
        longClickable = other.longClickable;
        enabled = other.enabled;
        password = other.password;
        scrollable = other.scrollable;
        granularScrollingSupported = other.granularScrollingSupported;
        textSelectable = other.textSelectable;
        requestInitialAccessibilityFocus = other.requestInitialAccessibilityFocus;
        editable = other.editable;
        accessibilityDataSensitive = other.accessibilityDataSensitive;
        contentInvalid = other.contentInvalid;
        contextClickable = other.contextClickable;
        multiLine = other.multiLine;
        canOpenPopup = other.canOpenPopup;
        dismissable = other.dismissable;
        importantForAccessibility = other.importantForAccessibility;
        screenReaderFocusable = other.screenReaderFocusable;
        showingHintText = other.showingHintText;
        heading = other.heading;
        textEntryKey = other.textEntryKey;
        fieldRequired = other.fieldRequired;
        maxTextLength = other.maxTextLength;
        movementGranularities = other.movementGranularities;
        expandedState = other.expandedState;
        drawingOrder = other.drawingOrder;
        liveRegion = other.liveRegion;
        inputType = other.inputType;
        packageName = other.packageName;
        className = other.className;
        text = other.text;
        hintText = other.hintText;
        error = other.error;
        stateDescription = other.stateDescription;
        contentDescription = other.contentDescription;
        supplementalDescription = other.supplementalDescription;
        tooltipText = other.tooltipText;
        paneTitle = other.paneTitle;
        containerTitle = other.containerTitle;
        uniqueId = other.uniqueId;
        viewIdResourceName = other.viewIdResourceName;
        collectionInfo = other.collectionInfo;
        collectionItemInfo = other.collectionItemInfo;
        rangeInfo = other.rangeInfo;
        extraRenderingInfo = other.extraRenderingInfo;
        touchDelegateInfo = other.touchDelegateInfo;
        availableExtraData = other.availableExtraData;
        minDurationBetweenContentChanges = other.minDurationBetweenContentChanges;
        inParent.set(other.inParent);
        onScreen.set(other.onScreen);
        inWindow.set(other.inWindow);
        actions.addAll(other.actions);
        children.addAll(other.children);
        source = other.source;
        parent = other.parent;
        extras = other.extras == null ? null : new Bundle(other.extras);
        from = other.from;
        to = other.to;
    }

    public static AccessibilityNodeInfo obtain() { return new AccessibilityNodeInfo(); }
    public static AccessibilityNodeInfo obtain(View source) { return new AccessibilityNodeInfo(source); }
    public static AccessibilityNodeInfo obtain(View source, int id) { return new AccessibilityNodeInfo(source, id); }
    public static AccessibilityNodeInfo obtain(AccessibilityNodeInfo other) { return new AccessibilityNodeInfo(other); }
    public void recycle() {}
    public void setSource(View source) { this.source = source; }
    public void setSource(View source, int id) { this.source = source; }
    public void setParent(View parent) { this.parent = parent; }
    public void setParent(View parent, int id) { this.parent = parent; }
    private static AccessibilityNodeInfo of(View view) { return view == null ? null : view.createAccessibilityNodeInfo(); }
    public AccessibilityNodeInfo getParent() { return of(parent); }
    public AccessibilityNodeInfo getParent(int strategy) { return getParent(); }
    public int getChildCount() { return children.size(); }
    public AccessibilityNodeInfo getChild(int index) { return of(children.get(index)); }
    public AccessibilityNodeInfo getChild(int index, int strategy) { return getChild(index); }
    public void addChild(View child) { children.add(child); }
    public void addChild(View child, int id) { if (!children.contains(child)) children.add(child); }
    public boolean removeChild(View child) { return children.remove(child); }
    public boolean removeChild(View child, int id) { return children.remove(child); }
    public List<AccessibilityAction> getActionList() { return actions; }
    public void addAction(AccessibilityAction action) { actions.remove(action); actions.add(action); }
    public void addAction(int action) { for (int bit = 1; bit > 0 && bit <= action; bit <<= 1) if ((action & bit) != 0) addAction(new AccessibilityAction(bit, null)); }
    public void removeAction(int action) { actions.removeIf(one -> one.getId() == action); }
    public boolean removeAction(AccessibilityAction action) { return actions.remove(action); }

    public int getActions() {
        int all = 0;
        for (AccessibilityAction one : actions) if (one.getId() <= ACTION_SET_TEXT) all |= one.getId();
        return all;
    }

    public boolean performAction(int action) { return performAction(action, null); }
    public boolean performAction(int action, Bundle arguments) { return source != null && source.performAccessibilityAction(action, arguments); }
    public AccessibilityNodeInfo findFocus(int focus) { return null; }
    public AccessibilityNodeInfo focusSearch(int direction) { return null; }
    public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByText(String text) { return Collections.emptyList(); }
    public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByViewId(String id) { return Collections.emptyList(); }
    public AccessibilityWindowInfo getWindow() { return null; }
    public int getWindowId() { return 0; }
    public boolean refresh() { return source != null; }
    public boolean refreshWithExtraData(String key, Bundle arguments) { return false; }
    public void setTraversalBefore(View view) {}
    public void setTraversalBefore(View view, int id) {}
    public AccessibilityNodeInfo getTraversalBefore() { return null; }
    public void setTraversalAfter(View view) {}
    public void setTraversalAfter(View view, int id) {}
    public AccessibilityNodeInfo getTraversalAfter() { return null; }
    public void setLabelFor(View view) {}
    public void setLabelFor(View view, int id) {}
    public AccessibilityNodeInfo getLabelFor() { return null; }
    public void setLabeledBy(View view) {}
    public void setLabeledBy(View view, int id) {}
    public AccessibilityNodeInfo getLabeledBy() { return null; }
    public void setQueryFromAppProcessEnabled(View view, boolean on) {}
    public void getBoundsInParent(Rect out) { out.set(inParent); }
    public void setBoundsInParent(Rect area) { inParent.set(area); }
    public void getBoundsInScreen(Rect out) { out.set(onScreen); }
    public void setBoundsInScreen(Rect area) { onScreen.set(area); }
    public void getBoundsInWindow(Rect out) { out.set(inWindow); }
    public void setBoundsInWindow(Rect area) { inWindow.set(area); }
    public void setTextSelection(int start, int end) { from = start; to = end; }
    public int getTextSelectionStart() { return from; }
    public int getTextSelectionEnd() { return to; }
    public Bundle getExtras() { if (extras == null) extras = new Bundle(); return extras; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) {}
}
