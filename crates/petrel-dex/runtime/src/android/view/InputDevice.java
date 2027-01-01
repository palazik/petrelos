// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import java.util.Collections;
import java.util.List;

/** The screen, which is the only one there is. */
public final class InputDevice {
    public static final int SOURCE_CLASS_MASK = 255, SOURCE_CLASS_NONE = 0, SOURCE_CLASS_BUTTON = 1,
        SOURCE_CLASS_POINTER = 2, SOURCE_CLASS_TRACKBALL = 4, SOURCE_CLASS_POSITION = 8, SOURCE_CLASS_JOYSTICK = 16,
        SOURCE_UNKNOWN = 0, SOURCE_KEYBOARD = 257, SOURCE_DPAD = 513, SOURCE_GAMEPAD = 1025, SOURCE_TOUCHSCREEN = 4098,
        SOURCE_MOUSE = 8194, SOURCE_STYLUS = 16386, SOURCE_BLUETOOTH_STYLUS = 49154, SOURCE_TRACKBALL = 65540,
        SOURCE_MOUSE_RELATIVE = 131076, SOURCE_TOUCHPAD = 1048584, SOURCE_TOUCH_NAVIGATION = 2097152,
        SOURCE_ROTARY_ENCODER = 4194304, SOURCE_JOYSTICK = 16777232, SOURCE_HDMI = 33554433, SOURCE_SENSOR = 67108864,
        SOURCE_ANY = -256, MOTION_RANGE_X = 0, MOTION_RANGE_Y = 1, MOTION_RANGE_PRESSURE = 2, MOTION_RANGE_SIZE = 3,
        MOTION_RANGE_TOUCH_MAJOR = 4, MOTION_RANGE_TOUCH_MINOR = 5, MOTION_RANGE_TOOL_MAJOR = 6, MOTION_RANGE_TOOL_MINOR = 7,
        MOTION_RANGE_ORIENTATION = 8, KEYBOARD_TYPE_NONE = 0, KEYBOARD_TYPE_NON_ALPHABETIC = 1, KEYBOARD_TYPE_ALPHABETIC = 2;
    private static final InputDevice SCREEN = new InputDevice();

    public static final class MotionRange {
        private final int axis;
        private final float most;

        MotionRange(int axis, float most) {
            this.axis = axis;
            this.most = most;
        }

        public int getAxis() { return axis; }
        public int getSource() { return SOURCE_TOUCHSCREEN; }
        public boolean isFromSource(int source) { return (getSource() & source) == source; }
        public float getMin() { return 0; }
        public float getMax() { return most; }
        public float getRange() { return most; }
        public float getFlat() { return 0; }
        public float getFuzz() { return 0; }
        public float getResolution() { return 0; }
    }

    private InputDevice() {}
    public static InputDevice getDevice(int id) { return id == 1 ? SCREEN : null; }
    public static int[] getDeviceIds() { return new int[] {1}; }
    public int getId() { return 1; }
    public int getVendorId() { return 0; }
    public int getProductId() { return 0; }
    public String getName() { return "screen"; }
    public String getDescriptor() { return "screen"; }
    public int getSources() { return SOURCE_TOUCHSCREEN; }
    public boolean supportsSource(int source) { return (getSources() & source) == source; }
    public int getKeyboardType() { return KEYBOARD_TYPE_NONE; }
    public boolean isVirtual() { return false; }
    public boolean isExternal() { return false; }
    public boolean isEnabled() { return true; }
    public boolean[] hasKeys(int... keys) { return new boolean[keys.length]; }
    public MotionRange getMotionRange(int axis) { return getMotionRange(axis, SOURCE_TOUCHSCREEN); }
    public MotionRange getMotionRange(int axis, int source) { return axis > 1 ? null : new MotionRange(axis, axis == 0 ? petrel.Host.width() : petrel.Host.height()); }
    public List<MotionRange> getMotionRanges() { return java.util.Arrays.asList(getMotionRange(0), getMotionRange(1)); }
}
