// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;

public interface WindowManager extends ViewManager {
    Display getDefaultDisplay();
    void removeViewImmediate(View view);
    default WindowMetrics getCurrentWindowMetrics() { return getMaximumWindowMetrics(); }
    default WindowMetrics getMaximumWindowMetrics() { return new WindowMetrics(new Rect(0, 0, petrel.Host.width(), petrel.Host.height()), new WindowInsets(0, 0, 0, 0, false)); }

    class BadTokenException extends RuntimeException {
        public BadTokenException() {}
        public BadTokenException(String text) { super(text); }
    }

    class InvalidDisplayException extends RuntimeException {
        public InvalidDisplayException() {}
        public InvalidDisplayException(String text) { super(text); }
    }

    class LayoutParams extends ViewGroup.LayoutParams implements Parcelable {
        public static final int FIRST_APPLICATION_WINDOW = 1, TYPE_BASE_APPLICATION = 1, TYPE_APPLICATION = 2,
            TYPE_APPLICATION_STARTING = 3, TYPE_DRAWN_APPLICATION = 4, LAST_APPLICATION_WINDOW = 99, FIRST_SUB_WINDOW = 1000,
            TYPE_APPLICATION_PANEL = 1000, TYPE_APPLICATION_MEDIA = 1001, TYPE_APPLICATION_SUB_PANEL = 1002,
            TYPE_APPLICATION_ATTACHED_DIALOG = 1003, TYPE_APPLICATION_MEDIA_OVERLAY = 1004,
            TYPE_APPLICATION_ABOVE_SUB_PANEL = 1005, LAST_SUB_WINDOW = 1999, FIRST_SYSTEM_WINDOW = 2000,
            TYPE_STATUS_BAR = 2000, TYPE_SEARCH_BAR = 2001, TYPE_PHONE = 2002, TYPE_SYSTEM_ALERT = 2003,
            TYPE_KEYGUARD = 2004, TYPE_TOAST = 2005, TYPE_SYSTEM_OVERLAY = 2006, TYPE_PRIORITY_PHONE = 2007,
            TYPE_SYSTEM_DIALOG = 2008, TYPE_KEYGUARD_DIALOG = 2009, TYPE_SYSTEM_ERROR = 2010, TYPE_INPUT_METHOD = 2011,
            TYPE_INPUT_METHOD_DIALOG = 2012, TYPE_WALLPAPER = 2013, TYPE_STATUS_BAR_PANEL = 2014,
            TYPE_SECURE_SYSTEM_OVERLAY = 2015, TYPE_DRAG = 2016, TYPE_STATUS_BAR_SUB_PANEL = 2017, TYPE_POINTER = 2018,
            TYPE_NAVIGATION_BAR = 2019, TYPE_VOLUME_OVERLAY = 2020, TYPE_BOOT_PROGRESS = 2021, TYPE_INPUT_CONSUMER = 2022,
            TYPE_NAVIGATION_BAR_PANEL = 2024, TYPE_DISPLAY_OVERLAY = 2026, TYPE_MAGNIFICATION_OVERLAY = 2027,
            TYPE_PRIVATE_PRESENTATION = 2030, TYPE_VOICE_INTERACTION = 2031, TYPE_ACCESSIBILITY_OVERLAY = 2032,
            TYPE_VOICE_INTERACTION_STARTING = 2033, TYPE_DOCK_DIVIDER = 2034, TYPE_QS_DIALOG = 2035, TYPE_SCREENSHOT = 2036,
            TYPE_PRESENTATION = 2037, TYPE_APPLICATION_OVERLAY = 2038, TYPE_ACCESSIBILITY_MAGNIFICATION_OVERLAY = 2039,
            TYPE_NOTIFICATION_SHADE = 2040, TYPE_STATUS_BAR_ADDITIONAL = 2041, LAST_SYSTEM_WINDOW = 2999,
            INVALID_WINDOW_TYPE = -1, MEMORY_TYPE_NORMAL = 0, MEMORY_TYPE_HARDWARE = 1, MEMORY_TYPE_GPU = 2,
            MEMORY_TYPE_PUSH_BUFFERS = 3, FLAG_ALLOW_LOCK_WHILE_SCREEN_ON = 1, FLAG_DIM_BEHIND = 2, FLAG_BLUR_BEHIND = 4,
            FLAG_NOT_FOCUSABLE = 8, FLAG_NOT_TOUCHABLE = 16, FLAG_NOT_TOUCH_MODAL = 32, FLAG_TOUCHABLE_WHEN_WAKING = 64,
            FLAG_KEEP_SCREEN_ON = 128, FLAG_LAYOUT_IN_SCREEN = 256, FLAG_LAYOUT_NO_LIMITS = 512, FLAG_FULLSCREEN = 1024,
            FLAG_FORCE_NOT_FULLSCREEN = 2048, FLAG_DITHER = 4096, FLAG_SECURE = 8192, FLAG_SCALED = 16384,
            FLAG_IGNORE_CHEEK_PRESSES = 32768, FLAG_LAYOUT_INSET_DECOR = 65536, FLAG_ALT_FOCUSABLE_IM = 131072,
            FLAG_WATCH_OUTSIDE_TOUCH = 262144, FLAG_SHOW_WHEN_LOCKED = 524288, FLAG_SHOW_WALLPAPER = 1048576,
            FLAG_TURN_SCREEN_ON = 2097152, FLAG_DISMISS_KEYGUARD = 4194304, FLAG_SPLIT_TOUCH = 8388608,
            FLAG_HARDWARE_ACCELERATED = 16777216, FLAG_LAYOUT_IN_OVERSCAN = 33554432, FLAG_TRANSLUCENT_STATUS = 67108864,
            FLAG_TRANSLUCENT_NAVIGATION = 134217728, FLAG_LOCAL_FOCUS_MODE = 268435456, FLAG_SLIPPERY = 536870912,
            FLAG_LAYOUT_ATTACHED_IN_DECOR = 1073741824, FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS = -2147483648,
            PRIVATE_FLAG_FORCE_HARDWARE_ACCELERATED = 2, PRIVATE_FLAG_WANTS_OFFSET_NOTIFICATIONS = 4,
            PRIVATE_FLAG_SYSTEM_APPLICATION_OVERLAY = 8, SYSTEM_FLAG_SHOW_FOR_ALL_USERS = 16,
            PRIVATE_FLAG_UNRESTRICTED_GESTURE_EXCLUSION = 32, PRIVATE_FLAG_NO_MOVE_ANIMATION = 64,
            PRIVATE_FLAG_APP_PROGRESS_GENERATION_ALLOWED = 128, PRIVATE_FLAG_SYSTEM_ERROR = 256,
            PRIVATE_FLAG_OPTIMIZE_MEASURE = 512, PRIVATE_FLAG_DISABLE_WALLPAPER_TOUCH_EVENTS = 1024,
            PRIVATE_FLAG_EDGE_TO_EDGE_ENFORCED = 2048, PRIVATE_FLAG_LAYOUT_SIZE_EXTENDED_BY_CUTOUT = 4096,
            PRIVATE_FLAG_FORCE_DECOR_VIEW_VISIBILITY = 8192, PRIVATE_FLAG_LAYOUT_CHILD_WINDOW_IN_PARENT_FRAME = 16384,
            PRIVATE_FLAG_FORCE_DRAW_BAR_BACKGROUNDS = 32768, PRIVATE_FLAG_SUSTAINED_PERFORMANCE_MODE = 65536,
            PRIVATE_FLAG_IMMERSIVE_CONFIRMATION_WINDOW = 131072,
            PRIVATE_FLAG_OVERRIDE_LAYOUT_IN_DISPLAY_CUTOUT_MODE = 262144,
            SYSTEM_FLAG_HIDE_NON_SYSTEM_OVERLAY_WINDOWS = 524288, PRIVATE_FLAG_IS_ROUNDED_CORNERS_OVERLAY = 1048576,
            PRIVATE_FLAG_EXCLUDE_FROM_SCREEN_MAGNIFICATION = 2097152, PRIVATE_FLAG_NOT_MAGNIFIABLE = 4194304,
            PRIVATE_FLAG_ALLOW_ACTION_KEY_EVENTS = 8388608, PRIVATE_FLAG_COLOR_SPACE_AGNOSTIC = 16777216,
            PRIVATE_FLAG_CONSUME_IME_INSETS = 33554432, PRIVATE_FLAG_OPT_OUT_EDGE_TO_EDGE = 67108864,
            PRIVATE_FLAG_INPUT_METHOD_WINDOW = 134217728, PRIVATE_FLAG_FIT_INSETS_CONTROLLED = 268435456,
            PRIVATE_FLAG_TRUSTED_OVERLAY = 536870912, PRIVATE_FLAG_INSET_PARENT_FRAME_BY_IME = 1073741824,
            PRIVATE_FLAG_INTERCEPT_GLOBAL_DRAG_AND_DROP = -2147483648, SOFT_INPUT_MASK_STATE = 15,
            SOFT_INPUT_STATE_UNSPECIFIED = 0, SOFT_INPUT_STATE_UNCHANGED = 1, SOFT_INPUT_STATE_HIDDEN = 2,
            SOFT_INPUT_STATE_ALWAYS_HIDDEN = 3, SOFT_INPUT_STATE_VISIBLE = 4, SOFT_INPUT_STATE_ALWAYS_VISIBLE = 5,
            SOFT_INPUT_MASK_ADJUST = 240, SOFT_INPUT_ADJUST_UNSPECIFIED = 0, SOFT_INPUT_ADJUST_RESIZE = 16,
            SOFT_INPUT_ADJUST_PAN = 32, SOFT_INPUT_ADJUST_NOTHING = 48, SOFT_INPUT_IS_FORWARD_NAVIGATION = 256,
            ROTATION_ANIMATION_UNSPECIFIED = -1, ROTATION_ANIMATION_ROTATE = 0, ROTATION_ANIMATION_CROSSFADE = 1,
            ROTATION_ANIMATION_JUMPCUT = 2, ROTATION_ANIMATION_SEAMLESS = 3, DISPLAY_FLAG_DISABLE_HDR_CONVERSION = 1,
            LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT = 0, LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES = 1,
            LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER = 2, LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS = 3,
            INPUT_FEATURE_NO_INPUT_CHANNEL = 1, INPUT_FEATURE_DISABLE_USER_ACTIVITY = 2, INPUT_FEATURE_SPY = 4,
            INPUT_FEATURE_SENSITIVE_FOR_PRIVACY = 8, INPUT_FEATURE_DISPLAY_TOPOLOGY_AWARE = 16,
            INPUT_FEATURE_CAPTURE_KEYBOARD = 32, LAYOUT_CHANGED = 1, TYPE_CHANGED = 2, FLAGS_CHANGED = 4, FORMAT_CHANGED = 8,
            ANIMATION_CHANGED = 16, DIM_AMOUNT_CHANGED = 32, TITLE_CHANGED = 64, ALPHA_CHANGED = 128,
            MEMORY_TYPE_CHANGED = 256, SOFT_INPUT_MODE_CHANGED = 512, SCREEN_ORIENTATION_CHANGED = 1024,
            SCREEN_BRIGHTNESS_CHANGED = 2048, ROTATION_ANIMATION_CHANGED = 4096, BUTTON_BRIGHTNESS_CHANGED = 8192,
            SYSTEM_UI_VISIBILITY_CHANGED = 16384, SYSTEM_UI_LISTENER_CHANGED = 32768, INPUT_FEATURES_CHANGED = 65536,
            PRIVATE_FLAGS_CHANGED = 131072, USER_ACTIVITY_TIMEOUT_CHANGED = 262144, TRANSLUCENT_FLAGS_CHANGED = 524288,
            SURFACE_INSETS_CHANGED = 1048576, PREFERRED_REFRESH_RATE_CHANGED = 2097152, DISPLAY_FLAGS_CHANGED = 4194304,
            PREFERRED_DISPLAY_MODE_ID = 8388608, ACCESSIBILITY_ANCHOR_CHANGED = 16777216,
            ACCESSIBILITY_TITLE_CHANGED = 33554432, COLOR_MODE_CHANGED = 67108864, INSET_FLAGS_CHANGED = 134217728,
            MINIMAL_POST_PROCESSING_PREFERENCE_CHANGED = 268435456, BLUR_BEHIND_RADIUS_CHANGED = 536870912,
            PREFERRED_MIN_DISPLAY_REFRESH_RATE = 1073741824, PREFERRED_MAX_DISPLAY_REFRESH_RATE = -2147483648;
        public static final float BRIGHTNESS_OVERRIDE_NONE = -1, BRIGHTNESS_OVERRIDE_OFF = 0, BRIGHTNESS_OVERRIDE_FULL = 1;
        public static final Creator<LayoutParams> CREATOR = new Creator<LayoutParams>() {
            public LayoutParams createFromParcel(Parcel in) { return new LayoutParams(); }
            public LayoutParams[] newArray(int size) { return new LayoutParams[size]; }
        };

        public int x, y, type = TYPE_APPLICATION, flags, softInputMode, gravity, format = PixelFormat.OPAQUE, windowAnimations, screenOrientation = -1, rotationAnimation,
            systemUiVisibility, preferredDisplayModeId, layoutInDisplayCutoutMode, memoryType;
        public float horizontalMargin, verticalMargin, horizontalWeight, verticalWeight, alpha = 1, dimAmount = 1, screenBrightness = -1, buttonBrightness = -1, preferredRefreshRate;
        public IBinder token;
        public String packageName;
        private CharSequence title = "";

        public LayoutParams() { super(MATCH_PARENT, MATCH_PARENT); }
        public LayoutParams(int type) { this(); this.type = type; }
        public LayoutParams(int type, int flags) { this(type); this.flags = flags; }
        public LayoutParams(int type, int flags, int format) { this(type, flags); this.format = format; }

        public LayoutParams(int width, int height, int type, int flags, int format) {
            super(width, height);
            this.type = type;
            this.flags = flags;
            this.format = format;
        }

        public LayoutParams(int width, int height, int x, int y, int type, int flags, int format) {
            this(width, height, type, flags, format);
            this.x = x;
            this.y = y;
        }

        public final void setTitle(CharSequence title) { this.title = title == null ? "" : title; }
        public final CharSequence getTitle() { return title; }
        public static boolean mayUseInputMethod(int flags) { return (flags & FLAG_NOT_FOCUSABLE) == 0 == ((flags & FLAG_ALT_FOCUSABLE_IM) == 0); }
        public void setColorMode(int mode) {}
        public int getColorMode() { return 0; }
        public void setFitInsetsTypes(int types) {}
        public void setFitInsetsSides(int sides) {}
        public void setBlurBehindRadius(int radius) {}

        public final int copyFrom(LayoutParams from) {
            int changed = from.width != width || from.height != height || from.x != x || from.y != y || from.gravity != gravity ? LAYOUT_CHANGED : 0;
            if (from.flags != flags) changed |= FLAGS_CHANGED;
            width = from.width;
            height = from.height;
            x = from.x;
            y = from.y;
            type = from.type;
            flags = from.flags;
            softInputMode = from.softInputMode;
            gravity = from.gravity;
            format = from.format;
            windowAnimations = from.windowAnimations;
            screenOrientation = from.screenOrientation;
            systemUiVisibility = from.systemUiVisibility;
            horizontalMargin = from.horizontalMargin;
            verticalMargin = from.verticalMargin;
            alpha = from.alpha;
            dimAmount = from.dimAmount;
            screenBrightness = from.screenBrightness;
            token = from.token;
            title = from.title;
            return changed;
        }

        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) {}
    }
}
