// SPDX-License-Identifier: GPL-3.0-or-later
package android.accessibilityservice;

/** What a service for people who cannot see or touch the screen well wants to hear. None runs here, so the system says nothing about one. */
public class AccessibilityServiceInfo implements android.os.Parcelable {
    public static final android.os.Parcelable.Creator<AccessibilityServiceInfo> CREATOR = new android.os.Parcelable.Creator<AccessibilityServiceInfo>() {
        public AccessibilityServiceInfo createFromParcel(android.os.Parcel in) { return (AccessibilityServiceInfo) in.readValue(null); }
        public AccessibilityServiceInfo[] newArray(int size) { return new AccessibilityServiceInfo[size]; }
    };
    public static final int CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT = 1, CAPABILITY_CAN_REQUEST_TOUCH_EXPLORATION = 2,
        CAPABILITY_CAN_REQUEST_ENHANCED_WEB_ACCESSIBILITY = 4, CAPABILITY_CAN_REQUEST_FILTER_KEY_EVENTS = 8,
        CAPABILITY_CAN_CONTROL_MAGNIFICATION = 16, CAPABILITY_CAN_PERFORM_GESTURES = 32,
        CAPABILITY_CAN_REQUEST_FINGERPRINT_GESTURES = 64, CAPABILITY_CAN_TAKE_SCREENSHOT = 128, FEEDBACK_SPOKEN = 1,
        FEEDBACK_HAPTIC = 2, FEEDBACK_AUDIBLE = 4, FEEDBACK_VISUAL = 8, FEEDBACK_GENERIC = 16, FEEDBACK_BRAILLE = 32,
        FEEDBACK_ALL_MASK = -1, DEFAULT = 1, FLAG_INCLUDE_NOT_IMPORTANT_VIEWS = 2, FLAG_REQUEST_TOUCH_EXPLORATION_MODE = 4,
        FLAG_REQUEST_ENHANCED_WEB_ACCESSIBILITY = 8, FLAG_REPORT_VIEW_IDS = 16, FLAG_REQUEST_FILTER_KEY_EVENTS = 32,
        FLAG_RETRIEVE_INTERACTIVE_WINDOWS = 64, FLAG_ENABLE_ACCESSIBILITY_VOLUME = 128,
        FLAG_REQUEST_ACCESSIBILITY_BUTTON = 256, FLAG_REQUEST_FINGERPRINT_GESTURES = 512,
        FLAG_REQUEST_SHORTCUT_WARNING_DIALOG_SPOKEN_FEEDBACK = 1024, FLAG_SERVICE_HANDLES_DOUBLE_TAP = 2048,
        FLAG_REQUEST_MULTI_FINGER_GESTURES = 4096, FLAG_REQUEST_2_FINGER_PASSTHROUGH = 8192, FLAG_SEND_MOTION_EVENTS = 16384,
        FLAG_INPUT_METHOD_EDITOR = 32768, FLAG_FORCE_DIRECT_BOOT_AWARE = 65536;
    public int eventTypes, feedbackType, flags;
    public String[] packageNames;
    public long notificationTimeout;
    private int quiet, active, sources;

    public AccessibilityServiceInfo() {}
    public String getId() { return ""; }
    public int getCapabilities() { return 0; }
    public android.content.pm.ResolveInfo getResolveInfo() { return null; }
    public String getSettingsActivityName() { return null; }
    public String getTileServiceName() { return null; }
    public boolean getCanRetrieveWindowContent() { return false; }
    public String getDescription() { return null; }
    public String loadDescription(android.content.pm.PackageManager from) { return null; }
    public CharSequence loadSummary(android.content.pm.PackageManager from) { return null; }
    public boolean isAccessibilityTool() { return false; }
    public int getMotionEventSources() { return sources; }
    public void setMotionEventSources(int sources) { this.sources = sources; }
    public int getNonInteractiveUiTimeoutMillis() { return quiet; }
    public void setNonInteractiveUiTimeoutMillis(int millis) { quiet = millis; }
    public int getInteractiveUiTimeoutMillis() { return active; }
    public void setInteractiveUiTimeoutMillis(int millis) { active = millis; }
    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel out, int flags) { out.writeValue(this); }

    public static String feedbackTypeToString(int types) {
        StringBuilder out = new StringBuilder("[");
        String[] names = "SPOKEN HAPTIC AUDIBLE VISUAL GENERIC BRAILLE".split(" ");
        for (int i = 0; i < names.length; i++) if ((types & 1 << i) != 0) out.append(out.length() > 1 ? ", " : "").append("FEEDBACK_").append(names[i]);
        return out.append("]").toString();
    }

    private static String name(int one, String[] names) {
        int at = Integer.numberOfTrailingZeros(one);
        return Integer.bitCount(one) == 1 && at < names.length ? names[at] : null;
    }

    public static String flagToString(int flag) {
        return name(flag, ("DEFAULT FLAG_INCLUDE_NOT_IMPORTANT_VIEWS FLAG_REQUEST_TOUCH_EXPLORATION_MODE FLAG_REQUEST_ENHANCED_WEB_ACCESSIBILITY FLAG_REPORT_VIEW_IDS "
            + "FLAG_REQUEST_FILTER_KEY_EVENTS FLAG_RETRIEVE_INTERACTIVE_WINDOWS FLAG_ENABLE_ACCESSIBILITY_VOLUME FLAG_REQUEST_ACCESSIBILITY_BUTTON FLAG_REQUEST_FINGERPRINT_GESTURES "
            + "FLAG_REQUEST_SHORTCUT_WARNING_DIALOG_SPOKEN_FEEDBACK FLAG_SERVICE_HANDLES_DOUBLE_TAP FLAG_REQUEST_MULTI_FINGER_GESTURES FLAG_REQUEST_2_FINGER_PASSTHROUGH "
            + "FLAG_SEND_MOTION_EVENTS FLAG_INPUT_METHOD_EDITOR FLAG_FORCE_DIRECT_BOOT_AWARE").split(" "));
    }

    public static String capabilityToString(int ability) {
        String out = name(ability, ("RETRIEVE_WINDOW_CONTENT REQUEST_TOUCH_EXPLORATION REQUEST_ENHANCED_WEB_ACCESSIBILITY REQUEST_FILTER_KEY_EVENTS CONTROL_MAGNIFICATION PERFORM_GESTURES "
            + "REQUEST_FINGERPRINT_GESTURES TAKE_SCREENSHOT").split(" "));
        return out == null ? "UNKNOWN" : "CAPABILITY_CAN_" + out;
    }
}
