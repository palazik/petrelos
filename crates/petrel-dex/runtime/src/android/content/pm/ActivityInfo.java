// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

public class ActivityInfo extends ComponentInfo implements Parcelable {
    public static final int LAUNCH_MULTIPLE = 0, LAUNCH_SINGLE_TOP = 1, LAUNCH_SINGLE_TASK = 2,
        LAUNCH_SINGLE_INSTANCE = 3, LAUNCH_SINGLE_INSTANCE_PER_TASK = 4, DOCUMENT_LAUNCH_NONE = 0,
        DOCUMENT_LAUNCH_INTO_EXISTING = 1, DOCUMENT_LAUNCH_ALWAYS = 2, DOCUMENT_LAUNCH_NEVER = 3, PERSIST_ROOT_ONLY = 0,
        PERSIST_NEVER = 1, PERSIST_ACROSS_REBOOTS = 2, COLOR_MODE_DEFAULT = 0, COLOR_MODE_WIDE_COLOR_GAMUT = 1,
        COLOR_MODE_HDR = 2, COLOR_MODE_HDR10 = 3, COLOR_MODE_A8 = 4, FLAG_MULTIPROCESS = 1,
        FLAG_FINISH_ON_TASK_LAUNCH = 2, FLAG_CLEAR_TASK_ON_LAUNCH = 4, FLAG_ALWAYS_RETAIN_TASK_STATE = 8,
        FLAG_STATE_NOT_NEEDED = 16, FLAG_EXCLUDE_FROM_RECENTS = 32, FLAG_ALLOW_TASK_REPARENTING = 64,
        FLAG_NO_HISTORY = 128, FLAG_FINISH_ON_CLOSE_SYSTEM_DIALOGS = 256, FLAG_HARDWARE_ACCELERATED = 512,
        FLAG_IMMERSIVE = 2048, FLAG_RELINQUISH_TASK_IDENTITY = 4096, FLAG_AUTO_REMOVE_FROM_RECENTS = 8192,
        FLAG_RESUME_WHILE_PAUSING = 16384, FLAG_ENABLE_VR_MODE = 32768, FLAG_ALWAYS_FOCUSABLE = 262144,
        FLAG_PREFER_MINIMAL_POST_PROCESSING = 33554432, FLAG_SINGLE_USER = 1073741824, SCREEN_ORIENTATION_UNSET = -2,
        SCREEN_ORIENTATION_UNSPECIFIED = -1, SCREEN_ORIENTATION_LANDSCAPE = 0, SCREEN_ORIENTATION_PORTRAIT = 1,
        SCREEN_ORIENTATION_USER = 2, SCREEN_ORIENTATION_BEHIND = 3, SCREEN_ORIENTATION_SENSOR = 4,
        SCREEN_ORIENTATION_NOSENSOR = 5, SCREEN_ORIENTATION_SENSOR_LANDSCAPE = 6, SCREEN_ORIENTATION_SENSOR_PORTRAIT = 7,
        SCREEN_ORIENTATION_REVERSE_LANDSCAPE = 8, SCREEN_ORIENTATION_REVERSE_PORTRAIT = 9,
        SCREEN_ORIENTATION_FULL_SENSOR = 10, SCREEN_ORIENTATION_USER_LANDSCAPE = 11,
        SCREEN_ORIENTATION_USER_PORTRAIT = 12, SCREEN_ORIENTATION_FULL_USER = 13, SCREEN_ORIENTATION_LOCKED = 14,
        CONFIG_MCC = 1, CONFIG_MNC = 2, CONFIG_LOCALE = 4, CONFIG_TOUCHSCREEN = 8, CONFIG_KEYBOARD = 16,
        CONFIG_KEYBOARD_HIDDEN = 32, CONFIG_NAVIGATION = 64, CONFIG_ORIENTATION = 128, CONFIG_SCREEN_LAYOUT = 256,
        CONFIG_UI_MODE = 512, CONFIG_SCREEN_SIZE = 1024, CONFIG_SMALLEST_SCREEN_SIZE = 2048, CONFIG_DENSITY = 4096,
        CONFIG_LAYOUT_DIRECTION = 8192, CONFIG_COLOR_MODE = 16384, CONFIG_GRAMMATICAL_GENDER = 32768,
        CONFIG_FONT_SCALE = 1073741824, CONFIG_FONT_WEIGHT_ADJUSTMENT = 268435456;
    public static final Parcelable.Creator<ActivityInfo> CREATOR = new Parcelable.Creator<ActivityInfo>() {
        public ActivityInfo createFromParcel(Parcel in) { return (ActivityInfo) in.readValue(null); }
        public ActivityInfo[] newArray(int size) { return new ActivityInfo[size]; }
    };

    /** How large a window in a free form is. */
    public static final class WindowLayout {
        public final int width, height, gravity, minWidth, minHeight;
        public final float widthFraction, heightFraction;

        public WindowLayout(int width, float widthFraction, int height, float heightFraction, int gravity, int minWidth, int minHeight) {
            this.width = width;
            this.widthFraction = widthFraction;
            this.height = height;
            this.heightFraction = heightFraction;
            this.gravity = gravity;
            this.minWidth = minWidth;
            this.minHeight = minHeight;
        }
    }

    public int theme, launchMode, documentLaunchMode, persistableMode, maxRecents, flags, screenOrientation = SCREEN_ORIENTATION_UNSPECIFIED, configChanges,
        softInputMode, uiOptions, colorMode;
    public String permission, taskAffinity, targetActivity, parentActivityName;
    public WindowLayout windowLayout;

    public ActivityInfo() {}

    public ActivityInfo(ActivityInfo other) {
        super(other);
        theme = other.theme;
        launchMode = other.launchMode;
        documentLaunchMode = other.documentLaunchMode;
        persistableMode = other.persistableMode;
        maxRecents = other.maxRecents;
        flags = other.flags;
        screenOrientation = other.screenOrientation;
        configChanges = other.configChanges;
        softInputMode = other.softInputMode;
        uiOptions = other.uiOptions;
        colorMode = other.colorMode;
        permission = other.permission;
        taskAffinity = other.taskAffinity;
        targetActivity = other.targetActivity;
        parentActivityName = other.parentActivityName;
        windowLayout = other.windowLayout;
    }

    public final int getThemeResource() { return theme != 0 || applicationInfo == null ? theme : applicationInfo.theme; }
    public void dump(android.util.Printer printer, String prefix) { printer.println(prefix + this); }
    public int describeContents() { return 0; }
    public String toString() { return "ActivityInfo{" + name + "}"; }
}
