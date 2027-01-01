// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Matrix;
import android.os.Parcel;

/** Fingers on the screen: what happened, and where each of them is. */
public final class MotionEvent extends InputEvent {
    public static final int INVALID_POINTER_ID = -1, ACTION_MASK = 255, ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MOVE = 2,
        ACTION_CANCEL = 3, ACTION_OUTSIDE = 4, ACTION_POINTER_DOWN = 5, ACTION_POINTER_UP = 6, ACTION_HOVER_MOVE = 7,
        ACTION_SCROLL = 8, ACTION_HOVER_ENTER = 9, ACTION_HOVER_EXIT = 10, ACTION_BUTTON_PRESS = 11,
        ACTION_BUTTON_RELEASE = 12, ACTION_POINTER_INDEX_MASK = 65280, ACTION_POINTER_INDEX_SHIFT = 8,
        ACTION_POINTER_1_DOWN = 5, ACTION_POINTER_2_DOWN = 261, ACTION_POINTER_3_DOWN = 517, ACTION_POINTER_1_UP = 6,
        ACTION_POINTER_2_UP = 262, ACTION_POINTER_3_UP = 518, ACTION_POINTER_ID_MASK = 65280, ACTION_POINTER_ID_SHIFT = 8,
        FLAG_WINDOW_IS_OBSCURED = 1, FLAG_WINDOW_IS_PARTIALLY_OBSCURED = 2, FLAG_HOVER_EXIT_PENDING = 4,
        FLAG_IS_GENERATED_GESTURE = 8, FLAG_CANCELED = 32, FLAG_NO_FOCUS_CHANGE = 64, FLAG_IS_ACCESSIBILITY_EVENT = 2048,
        FLAG_INJECTED_FROM_ACCESSIBILITY_TOOL = 4096, FLAG_TAINTED = -2147483648,
        FLAG_TARGET_ACCESSIBILITY_FOCUS = 1073741824, FLAG_SUPPORTS_ORIENTATION = 128,
        FLAG_SUPPORTS_DIRECTIONAL_ORIENTATION = 256, EDGE_TOP = 1, EDGE_BOTTOM = 2, EDGE_LEFT = 4, EDGE_RIGHT = 8,
        AXIS_X = 0, AXIS_Y = 1, AXIS_PRESSURE = 2, AXIS_SIZE = 3, AXIS_TOUCH_MAJOR = 4, AXIS_TOUCH_MINOR = 5,
        AXIS_TOOL_MAJOR = 6, AXIS_TOOL_MINOR = 7, AXIS_ORIENTATION = 8, AXIS_VSCROLL = 9, AXIS_HSCROLL = 10, AXIS_Z = 11,
        AXIS_RX = 12, AXIS_RY = 13, AXIS_RZ = 14, AXIS_HAT_X = 15, AXIS_HAT_Y = 16, AXIS_LTRIGGER = 17, AXIS_RTRIGGER = 18,
        AXIS_THROTTLE = 19, AXIS_RUDDER = 20, AXIS_WHEEL = 21, AXIS_GAS = 22, AXIS_BRAKE = 23, AXIS_DISTANCE = 24,
        AXIS_TILT = 25, AXIS_SCROLL = 26, AXIS_RELATIVE_X = 27, AXIS_RELATIVE_Y = 28, AXIS_GENERIC_1 = 32,
        AXIS_GENERIC_2 = 33, AXIS_GENERIC_3 = 34, AXIS_GENERIC_4 = 35, AXIS_GENERIC_5 = 36, AXIS_GENERIC_6 = 37,
        AXIS_GENERIC_7 = 38, AXIS_GENERIC_8 = 39, AXIS_GENERIC_9 = 40, AXIS_GENERIC_10 = 41, AXIS_GENERIC_11 = 42,
        AXIS_GENERIC_12 = 43, AXIS_GENERIC_13 = 44, AXIS_GENERIC_14 = 45, AXIS_GENERIC_15 = 46, AXIS_GENERIC_16 = 47,
        AXIS_GESTURE_X_OFFSET = 48, AXIS_GESTURE_Y_OFFSET = 49, AXIS_GESTURE_SCROLL_X_DISTANCE = 50,
        AXIS_GESTURE_SCROLL_Y_DISTANCE = 51, AXIS_GESTURE_PINCH_SCALE_FACTOR = 52, AXIS_GESTURE_SWIPE_FINGER_COUNT = 53,
        BUTTON_PRIMARY = 1, BUTTON_SECONDARY = 2, BUTTON_TERTIARY = 4, BUTTON_BACK = 8, BUTTON_FORWARD = 16,
        BUTTON_STYLUS_PRIMARY = 32, BUTTON_STYLUS_SECONDARY = 64, CLASSIFICATION_NONE = 0,
        CLASSIFICATION_AMBIGUOUS_GESTURE = 1, CLASSIFICATION_DEEP_PRESS = 2, CLASSIFICATION_TWO_FINGER_SWIPE = 3,
        CLASSIFICATION_MULTI_FINGER_SWIPE = 4, CLASSIFICATION_PINCH = 5, TOOL_TYPE_UNKNOWN = 0, TOOL_TYPE_FINGER = 1,
        TOOL_TYPE_STYLUS = 2, TOOL_TYPE_MOUSE = 3, TOOL_TYPE_ERASER = 4, TOOL_TYPE_PALM = 5;
    public static final Creator<MotionEvent> CREATOR = new Creator<MotionEvent>() {
        public MotionEvent createFromParcel(Parcel in) { return obtain(0, 0, 0, 0, 0, 0); }
        public MotionEvent[] newArray(int size) { return new MotionEvent[size]; }
    };

    public static final class PointerCoords {
        public float x, y, pressure = 1, size, touchMajor, touchMinor, toolMajor, toolMinor, orientation;

        public PointerCoords() {}
        public PointerCoords(PointerCoords other) { copyFrom(other); }

        public void copyFrom(PointerCoords other) {
            x = other.x;
            y = other.y;
            pressure = other.pressure;
            size = other.size;
        }

        public void clear() { x = y = size = touchMajor = touchMinor = toolMajor = toolMinor = orientation = 0; pressure = 1; }
        public float getAxisValue(int axis) { return axis == AXIS_X ? x : axis == AXIS_Y ? y : axis == AXIS_PRESSURE ? pressure : 0; }
        public void setAxisValue(int axis, float value) { if (axis == AXIS_X) x = value; else if (axis == AXIS_Y) y = value; else if (axis == AXIS_PRESSURE) pressure = value; }
    }

    public static final class PointerProperties {
        public int id = INVALID_POINTER_ID, toolType = TOOL_TYPE_FINGER;

        public PointerProperties() {}
        public PointerProperties(PointerProperties other) { copyFrom(other); }

        public void copyFrom(PointerProperties other) {
            id = other.id;
            toolType = other.toolType;
        }

        public void clear() { id = INVALID_POINTER_ID; }
    }

    private static MotionEvent spare;

    private int action, count, source = InputDevice.SOURCE_TOUCHSCREEN, meta, buttons, flags, edges, button;
    private long down, time;
    private int[] ids = new int[1];
    /** The places, and by how much all of them are moved. */
    private float[] xs = new float[1], ys = new float[1];
    private float dx, dy, pressure = 1;
    private MotionEvent next;

    private MotionEvent() {}

    private static MotionEvent make(int count) {
        MotionEvent out;
        synchronized (MotionEvent.class) {
            out = spare;
            if (out == null) out = new MotionEvent();
            else spare = out.next;
        }
        out.next = null;
        out.count = count;
        out.dx = out.dy = out.rawX = out.rawY = 0;
        out.pressure = 1;
        out.meta = out.buttons = out.flags = out.edges = out.button = 0;
        out.source = InputDevice.SOURCE_TOUCHSCREEN;
        if (out.ids.length < count) {
            out.ids = new int[count];
            out.xs = new float[count];
            out.ys = new float[count];
        }
        return out;
    }

    public static MotionEvent obtain(long down, long time, int action, float x, float y, int meta) {
        MotionEvent out = make(1);
        out.down = down;
        out.time = time;
        out.action = action;
        out.ids[0] = 0;
        out.xs[0] = x;
        out.ys[0] = y;
        out.meta = meta;
        return out;
    }

    public static MotionEvent obtain(long down, long time, int action, float x, float y, float pressure, float size, int meta, float precisionX, float precisionY, int device, int edges) {
        MotionEvent out = obtain(down, time, action, x, y, meta);
        out.pressure = pressure;
        return out;
    }

    public static MotionEvent obtain(long down, long time, int action, int count, float x, float y, float pressure, float size, int meta, float precisionX, float precisionY, int device, int edges) {
        return obtain(down, time, action, x, y, meta);
    }

    public static MotionEvent obtain(long down, long time, int action, int count, PointerProperties[] who, PointerCoords[] where, int meta, int buttons,
            float precisionX, float precisionY, int device, int edges, int source, int flags) {
        MotionEvent out = make(count);
        out.down = down;
        out.time = time;
        out.action = action;
        for (int i = 0; i < count; i++) {
            out.ids[i] = who[i].id;
            out.xs[i] = where[i].x;
            out.ys[i] = where[i].y;
        }
        out.meta = meta;
        out.buttons = buttons;
        out.source = source;
        return out;
    }

    public static MotionEvent obtain(MotionEvent other) {
        MotionEvent out = make(other.count);
        out.down = other.down;
        out.time = other.time;
        out.action = other.action;
        System.arraycopy(other.ids, 0, out.ids, 0, other.count);
        System.arraycopy(other.xs, 0, out.xs, 0, other.count);
        System.arraycopy(other.ys, 0, out.ys, 0, other.count);
        out.dx = other.dx;
        out.rawX = other.rawX;
        out.rawY = other.rawY;
        out.dy = other.dy;
        out.pressure = other.pressure;
        out.meta = other.meta;
        out.buttons = other.buttons;
        out.source = other.source;
        return out;
    }

    public static MotionEvent obtainNoHistory(MotionEvent other) { return obtain(other); }

    public void recycle() {
        synchronized (MotionEvent.class) {
            if (next != null || spare == this) return;
            next = spare;
            spare = this;
        }
    }

    public int getDeviceId() { return 1; }
    public int getSource() { return source; }
    public void setSource(int source) { this.source = source; }
    public int getAction() { return action; }
    public void setAction(int action) { this.action = action; }
    public int getActionMasked() { return action & ACTION_MASK; }
    public int getActionIndex() { return (action & ACTION_POINTER_INDEX_MASK) >> ACTION_POINTER_INDEX_SHIFT; }
    public int getFlags() { return flags; }
    public int getClassification() { return CLASSIFICATION_NONE; }
    public long getDownTime() { return down; }
    public long getEventTime() { return time; }
    public long getEventTimeNanos() { return time * 1000000; }
    public float getX() { return xs[0] + dx; }
    public float getY() { return ys[0] + dy; }
    public float getX(int index) { return xs[check(index)] + dx; }
    public float getY(int index) { return ys[check(index)] + dy; }
    public float getRawX() { return rawX + xs[0]; }
    public float getRawY() { return rawY + ys[0]; }
    public float getRawX(int index) { return rawX + xs[check(index)]; }
    public float getRawY(int index) { return rawY + ys[check(index)]; }
    /** Where the window is. The places themselves are only changed by a matrix. */
    private float rawX, rawY;

    public static MotionEvent petrel(long down, long time, int action, int count, int[] ids, float[] xs, float[] ys, float windowX, float windowY) {
        MotionEvent out = make(count);
        out.down = down;
        out.time = time;
        out.action = action;
        for (int i = 0; i < count; i++) {
            out.ids[i] = ids[i];
            out.xs[i] = xs[i];
            out.ys[i] = ys[i];
        }
        out.dx = -windowX;
        out.dy = -windowY;
        out.rawX = out.rawY = 0;
        return out;
    }

    private int check(int index) {
        if (index < 0 || index >= count) throw new IllegalArgumentException("pointerIndex out of range");
        return index;
    }

    public float getPressure() { return pressure; }
    public float getPressure(int index) { return pressure; }
    public float getSize() { return 0.05f; }
    public float getSize(int index) { return 0.05f; }
    public float getTouchMajor() { return 20; }
    public float getTouchMajor(int index) { return 20; }
    public float getTouchMinor() { return 20; }
    public float getTouchMinor(int index) { return 20; }
    public float getToolMajor() { return 20; }
    public float getToolMajor(int index) { return 20; }
    public float getToolMinor() { return 20; }
    public float getToolMinor(int index) { return 20; }
    public float getOrientation() { return 0; }
    public float getOrientation(int index) { return 0; }
    public float getAxisValue(int axis) { return getAxisValue(axis, 0); }
    public float getAxisValue(int axis, int index) { return axis == AXIS_X ? getX(index) : axis == AXIS_Y ? getY(index) : axis == AXIS_PRESSURE ? pressure : 0; }
    public int getPointerCount() { return count; }
    public int getPointerId(int index) { return ids[check(index)]; }
    public int getToolType(int index) { return TOOL_TYPE_FINGER; }

    public int findPointerIndex(int id) {
        for (int i = 0; i < count; i++) if (ids[i] == id) return i;
        return -1;
    }

    public void getPointerCoords(int index, PointerCoords out) {
        out.clear();
        out.x = getX(index);
        out.y = getY(index);
        out.pressure = pressure;
    }

    public void getPointerProperties(int index, PointerProperties out) { out.id = getPointerId(index); out.toolType = TOOL_TYPE_FINGER; }
    public int getHistorySize() { return 0; }
    public long getHistoricalEventTime(int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public float getHistoricalX(int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public float getHistoricalY(int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public float getHistoricalX(int index, int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public float getHistoricalY(int index, int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public float getHistoricalPressure(int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public float getHistoricalPressure(int index, int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public float getHistoricalSize(int index, int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public float getHistoricalAxisValue(int axis, int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public float getHistoricalAxisValue(int axis, int index, int at) { throw new IllegalArgumentException("historyPos out of range"); }
    public int getMetaState() { return meta; }
    public int getButtonState() { return buttons; }
    public int getActionButton() { return button; }
    public boolean isButtonPressed(int button) { return button != 0 && (buttons & button) == button; }
    public int getEdgeFlags() { return edges; }
    public void setEdgeFlags(int flags) { edges = flags; }
    public float getXPrecision() { return 1; }
    public float getYPrecision() { return 1; }

    public void offsetLocation(float x, float y) {
        dx += x;
        dy += y;
    }

    public void setLocation(float x, float y) {
        dx = x - xs[0];
        dy = y - ys[0];
    }

    public void transform(Matrix matrix) {
        float[] points = new float[2 * count];
        for (int i = 0; i < count; i++) {
            points[2 * i] = xs[i] + dx;
            points[2 * i + 1] = ys[i] + dy;
        }
        matrix.mapPoints(points);
        // The place on the screen stays that of the first finger.
        rawX += xs[0] - points[0];
        rawY += ys[0] - points[1];
        for (int i = 0; i < count; i++) {
            xs[i] = points[2 * i];
            ys[i] = points[2 * i + 1];
        }
        dx = dy = 0;
    }

    public static String actionToString(int action) {
        String[] names = {"ACTION_DOWN", "ACTION_UP", "ACTION_MOVE", "ACTION_CANCEL", "ACTION_OUTSIDE", "ACTION_POINTER_DOWN", "ACTION_POINTER_UP"};
        int which = action & ACTION_MASK;
        return which >= names.length ? Integer.toString(action) : which < 5 ? names[which] : names[which] + "(" + (action >> ACTION_POINTER_INDEX_SHIFT) + ")";
    }

    public static String axisToString(int axis) { return axis == AXIS_X ? "AXIS_X" : axis == AXIS_Y ? "AXIS_Y" : Integer.toString(axis); }
    public static int axisFromString(String name) { return name.equals("AXIS_X") ? AXIS_X : name.equals("AXIS_Y") ? AXIS_Y : -1; }
    public String toString() { return "MotionEvent { action=" + actionToString(action) + ", x[0]=" + getX() + ", y[0]=" + getY() + ", pointerCount=" + count + ", eventTime=" + time + " }"; }
}
