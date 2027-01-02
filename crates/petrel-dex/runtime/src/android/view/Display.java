// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Point;
import android.graphics.Rect;
import android.util.DisplayMetrics;

public final class Display {
    public static final int DEFAULT_DISPLAY = 0, INVALID_DISPLAY = -1, INVALID_DISPLAY_WIDTH = -1,
        INVALID_DISPLAY_HEIGHT = -1, DEFAULT_DISPLAY_GROUP = 0, INVALID_DISPLAY_GROUP = -1,
        FLAG_SUPPORTS_PROTECTED_BUFFERS = 1, FLAG_SECURE = 2, FLAG_PRIVATE = 4, FLAG_PRESENTATION = 8, FLAG_ROUND = 16,
        FLAG_CAN_SHOW_WITH_INSECURE_KEYGUARD = 32, FLAG_SHOULD_SHOW_SYSTEM_DECORATIONS = 64, FLAG_TRUSTED = 128,
        FLAG_OWN_DISPLAY_GROUP = 256, FLAG_ALWAYS_UNLOCKED = 512, FLAG_TOUCH_FEEDBACK_DISABLED = 1024, FLAG_OWN_FOCUS = 2048,
        FLAG_STEAL_TOP_FOCUS_DISABLED = 4096, FLAG_REAR = 8192, FLAG_ROTATES_WITH_CONTENT = 16384,
        FLAG_ALLOWS_CONTENT_MODE_SWITCH = 32768, FLAG_SCALING_DISABLED = 1073741824, TYPE_UNKNOWN = 0, TYPE_INTERNAL = 1,
        TYPE_EXTERNAL = 2, TYPE_WIFI = 3, TYPE_OVERLAY = 4, TYPE_VIRTUAL = 5, TYPE_MAX = 5, STATE_UNKNOWN = 0, STATE_OFF = 1,
        STATE_ON = 2, STATE_DOZE = 3, STATE_DOZE_SUSPEND = 4, STATE_VR = 5, STATE_ON_SUSPEND = 6, STATE_REASON_UNKNOWN = 0,
        STATE_REASON_DEFAULT_POLICY = 1, STATE_REASON_DRAW_WAKE_LOCK = 2, STATE_REASON_OFFLOAD = 3, STATE_REASON_TILT = 4,
        STATE_REASON_DREAM_MANAGER = 5, STATE_REASON_KEY = 6, STATE_REASON_MOTION = 7, COLOR_MODE_INVALID = -1,
        COLOR_MODE_DEFAULT = 0, COLOR_MODE_BT601_625 = 1, COLOR_MODE_BT601_625_UNADJUSTED = 2, COLOR_MODE_BT601_525 = 3,
        COLOR_MODE_BT601_525_UNADJUSTED = 4, COLOR_MODE_BT709 = 5, COLOR_MODE_DCI_P3 = 6, COLOR_MODE_SRGB = 7,
        COLOR_MODE_ADOBE_RGB = 8, COLOR_MODE_DISPLAY_P3 = 9, REMOVE_MODE_MOVE_CONTENT_TO_PRIMARY = 0,
        REMOVE_MODE_DESTROY_CONTENT = 1, DISPLAY_MODE_ID_FOR_FRAME_RATE_OVERRIDE = 255, FRAME_RATE_CATEGORY_NORMAL = 0,
        FRAME_RATE_CATEGORY_HIGH = 1;

    public static final class Mode {
        public int getModeId() { return 1; }
        public int getPhysicalWidth() { return petrel.Host.width(); }
        public int getPhysicalHeight() { return petrel.Host.height(); }
        public float getRefreshRate() { return 120; }
        public float[] getAlternativeRefreshRates() { return new float[0]; }
    }

    public Display() {}
    public int getDisplayId() { return DEFAULT_DISPLAY; }
    public boolean isValid() { return true; }
    public int getFlags() { return 0; }
    public int getType() { return 1; }
    public String getName() { return "PetrelOS"; }
    public int getState() { return STATE_ON; }
    public int getWidth() { return petrel.Host.width(); }
    public int getHeight() { return petrel.Host.height(); }
    public int getRotation() { return petrel.Host.width() > petrel.Host.height() ? Surface.ROTATION_90 : Surface.ROTATION_0; }
    public int getOrientation() { return getRotation(); }
    public int getPixelFormat() { return android.graphics.PixelFormat.RGBA_8888; }
    public float getRefreshRate() { return 120; }
    public float[] getSupportedRefreshRates() { return new float[] {120}; }
    public Mode getMode() { return new Mode(); }
    public Mode[] getSupportedModes() { return new Mode[] {new Mode()}; }
    public long getAppVsyncOffsetNanos() { return 0; }
    public long getPresentationDeadlineNanos() { return 8333333; }
    public boolean isHdr() { return false; }
    public boolean isWideColorGamut() { return false; }
    public DisplayCutout getCutout() { return null; }
    /** How round the corners of the screen are is not for apps to know yet. */
    public RoundedCorner getRoundedCorner(int position) { return null; }
    public void getSize(Point out) { out.set(getWidth(), getHeight()); }
    public void getRealSize(Point out) { getSize(out); }
    public void getCurrentSizeRange(Point least, Point most) { getSize(least); getSize(most); }
    public void getRectSize(Rect out) { out.set(0, 0, getWidth(), getHeight()); }
    public void getMetrics(DisplayMetrics out) { out.setToDefaults(); }
    public void getRealMetrics(DisplayMetrics out) { out.setToDefaults(); }
}
