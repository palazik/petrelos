// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.accessibility;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;

public class AccessibilityEvent extends AccessibilityRecord implements Parcelable {
    public static final int MAX_TEXT_LENGTH = 500, TYPE_VIEW_CLICKED = 1, TYPE_VIEW_LONG_CLICKED = 2, TYPE_VIEW_SELECTED = 4,
        TYPE_VIEW_FOCUSED = 8, TYPE_VIEW_TEXT_CHANGED = 16, TYPE_WINDOW_STATE_CHANGED = 32,
        TYPE_NOTIFICATION_STATE_CHANGED = 64, TYPE_VIEW_HOVER_ENTER = 128, TYPE_VIEW_HOVER_EXIT = 256,
        TYPE_TOUCH_EXPLORATION_GESTURE_START = 512, TYPE_TOUCH_EXPLORATION_GESTURE_END = 1024,
        TYPE_WINDOW_CONTENT_CHANGED = 2048, TYPE_VIEW_SCROLLED = 4096, TYPE_VIEW_TEXT_SELECTION_CHANGED = 8192,
        TYPE_ANNOUNCEMENT = 16384, TYPE_VIEW_ACCESSIBILITY_FOCUSED = 32768, TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED = 65536,
        TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY = 131072, TYPE_GESTURE_DETECTION_START = 262144,
        TYPE_GESTURE_DETECTION_END = 524288, TYPE_TOUCH_INTERACTION_START = 1048576, TYPE_TOUCH_INTERACTION_END = 2097152,
        TYPE_WINDOWS_CHANGED = 4194304, TYPE_VIEW_CONTEXT_CLICKED = 8388608, TYPE_ASSIST_READING_CONTEXT = 16777216,
        TYPE_SPEECH_STATE_CHANGE = 33554432, TYPE_VIEW_TARGETED_BY_SCROLL = 67108864, CONTENT_CHANGE_TYPE_UNDEFINED = 0,
        CONTENT_CHANGE_TYPE_SUBTREE = 1, CONTENT_CHANGE_TYPE_TEXT = 2, CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION = 4,
        CONTENT_CHANGE_TYPE_PANE_TITLE = 8, CONTENT_CHANGE_TYPE_PANE_APPEARED = 16,
        CONTENT_CHANGE_TYPE_PANE_DISAPPEARED = 32, CONTENT_CHANGE_TYPE_STATE_DESCRIPTION = 64,
        CONTENT_CHANGE_TYPE_DRAG_STARTED = 128, CONTENT_CHANGE_TYPE_DRAG_DROPPED = 256,
        CONTENT_CHANGE_TYPE_DRAG_CANCELLED = 512, CONTENT_CHANGE_TYPE_CONTENT_INVALID = 1024,
        CONTENT_CHANGE_TYPE_ERROR = 2048, CONTENT_CHANGE_TYPE_ENABLED = 4096, CONTENT_CHANGE_TYPE_CHECKED = 8192,
        CONTENT_CHANGE_TYPE_EXPANDED = 16384, CONTENT_CHANGE_TYPE_SUPPLEMENTAL_DESCRIPTION = 32768,
        CONTENT_CHANGE_TYPE_SORT_DIRECTION = 65536, SPEECH_STATE_SPEAKING_START = 1, SPEECH_STATE_SPEAKING_END = 2,
        SPEECH_STATE_LISTENING_START = 4, SPEECH_STATE_LISTENING_END = 8, WINDOWS_CHANGE_ADDED = 1,
        WINDOWS_CHANGE_REMOVED = 2, WINDOWS_CHANGE_TITLE = 4, WINDOWS_CHANGE_BOUNDS = 8, WINDOWS_CHANGE_LAYER = 16,
        WINDOWS_CHANGE_ACTIVE = 32, WINDOWS_CHANGE_FOCUSED = 64, WINDOWS_CHANGE_ACCESSIBILITY_FOCUSED = 128,
        WINDOWS_CHANGE_PARENT = 256, WINDOWS_CHANGE_CHILDREN = 512, WINDOWS_CHANGE_PIP = 1024, TYPES_ALL_MASK = -1;
    public static final Creator<AccessibilityEvent> CREATOR = new Creator<AccessibilityEvent>() {
        public AccessibilityEvent createFromParcel(Parcel in) { return new AccessibilityEvent(in.readInt()); }
        public AccessibilityEvent[] newArray(int size) { return new AccessibilityEvent[size]; }
    };

    private int eventType;
    public int getEventType() { return eventType; }
    public void setEventType(int value) { eventType = value; }
    private int contentChangeTypes;
    public int getContentChangeTypes() { return contentChangeTypes; }
    public void setContentChangeTypes(int value) { contentChangeTypes = value; }
    private int windowChanges;
    public int getWindowChanges() { return windowChanges; }
    public void setWindowChanges(int value) { windowChanges = value; }
    private int speechStateChangeTypes;
    public int getSpeechStateChangeTypes() { return speechStateChangeTypes; }
    public void setSpeechStateChangeTypes(int value) { speechStateChangeTypes = value; }
    private int movementGranularity;
    public int getMovementGranularity() { return movementGranularity; }
    public void setMovementGranularity(int value) { movementGranularity = value; }
    private int action;
    public int getAction() { return action; }
    public void setAction(int value) { action = value; }
    private long eventTime;
    public long getEventTime() { return eventTime; }
    public void setEventTime(long value) { eventTime = value; }
    private CharSequence packageName;
    public CharSequence getPackageName() { return packageName; }
    public void setPackageName(CharSequence value) { packageName = value; }
    private boolean accessibilityDataSensitive;
    public boolean isAccessibilityDataSensitive() { return accessibilityDataSensitive; }
    public void setAccessibilityDataSensitive(boolean value) { accessibilityDataSensitive = value; }
    private final ArrayList<AccessibilityRecord> records = new ArrayList<>(0);

    public AccessibilityEvent() {}
    public AccessibilityEvent(int type) { eventType = type; }

    public AccessibilityEvent(AccessibilityEvent other) {
        super(other);
        eventType = other.eventType;
        contentChangeTypes = other.contentChangeTypes;
        movementGranularity = other.movementGranularity;
        action = other.action;
        eventTime = other.eventTime;
        packageName = other.packageName;
        records.addAll(other.records);
    }

    public int getRecordCount() { return records.size(); }
    public void appendRecord(AccessibilityRecord record) { records.add(record); }
    public AccessibilityRecord getRecord(int index) { return records.get(index); }
    public static AccessibilityEvent obtain() { return new AccessibilityEvent(); }
    public static AccessibilityEvent obtain(int type) { return new AccessibilityEvent(type); }
    public static AccessibilityEvent obtain(AccessibilityEvent other) { return new AccessibilityEvent(other); }
    public static String eventTypeToString(int type) { return "TYPE_" + type; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(eventType); }
    public String toString() { return "EventType: " + eventType + "; Text: " + getText(); }
}
