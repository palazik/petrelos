// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.os.Parcel;
import java.util.HashSet;

public class KeyEvent extends InputEvent {
    public static final int KEYCODE_UNKNOWN = 0, KEYCODE_SOFT_LEFT = 1, KEYCODE_SOFT_RIGHT = 2, KEYCODE_HOME = 3,
        KEYCODE_BACK = 4, KEYCODE_CALL = 5, KEYCODE_ENDCALL = 6, KEYCODE_0 = 7, KEYCODE_1 = 8, KEYCODE_2 = 9, KEYCODE_3 = 10,
        KEYCODE_4 = 11, KEYCODE_5 = 12, KEYCODE_6 = 13, KEYCODE_7 = 14, KEYCODE_8 = 15, KEYCODE_9 = 16, KEYCODE_STAR = 17,
        KEYCODE_POUND = 18, KEYCODE_DPAD_UP = 19, KEYCODE_DPAD_DOWN = 20, KEYCODE_DPAD_LEFT = 21, KEYCODE_DPAD_RIGHT = 22,
        KEYCODE_DPAD_CENTER = 23, KEYCODE_VOLUME_UP = 24, KEYCODE_VOLUME_DOWN = 25, KEYCODE_POWER = 26, KEYCODE_CAMERA = 27,
        KEYCODE_CLEAR = 28, KEYCODE_A = 29, KEYCODE_B = 30, KEYCODE_C = 31, KEYCODE_D = 32, KEYCODE_E = 33, KEYCODE_F = 34,
        KEYCODE_G = 35, KEYCODE_H = 36, KEYCODE_I = 37, KEYCODE_J = 38, KEYCODE_K = 39, KEYCODE_L = 40, KEYCODE_M = 41,
        KEYCODE_N = 42, KEYCODE_O = 43, KEYCODE_P = 44, KEYCODE_Q = 45, KEYCODE_R = 46, KEYCODE_S = 47, KEYCODE_T = 48,
        KEYCODE_U = 49, KEYCODE_V = 50, KEYCODE_W = 51, KEYCODE_X = 52, KEYCODE_Y = 53, KEYCODE_Z = 54, KEYCODE_COMMA = 55,
        KEYCODE_PERIOD = 56, KEYCODE_ALT_LEFT = 57, KEYCODE_ALT_RIGHT = 58, KEYCODE_SHIFT_LEFT = 59,
        KEYCODE_SHIFT_RIGHT = 60, KEYCODE_TAB = 61, KEYCODE_SPACE = 62, KEYCODE_SYM = 63, KEYCODE_EXPLORER = 64,
        KEYCODE_ENVELOPE = 65, KEYCODE_ENTER = 66, KEYCODE_DEL = 67, KEYCODE_GRAVE = 68, KEYCODE_MINUS = 69,
        KEYCODE_EQUALS = 70, KEYCODE_LEFT_BRACKET = 71, KEYCODE_RIGHT_BRACKET = 72, KEYCODE_BACKSLASH = 73,
        KEYCODE_SEMICOLON = 74, KEYCODE_APOSTROPHE = 75, KEYCODE_SLASH = 76, KEYCODE_AT = 77, KEYCODE_NUM = 78,
        KEYCODE_HEADSETHOOK = 79, KEYCODE_FOCUS = 80, KEYCODE_PLUS = 81, KEYCODE_MENU = 82, KEYCODE_NOTIFICATION = 83,
        KEYCODE_SEARCH = 84, KEYCODE_MEDIA_PLAY_PAUSE = 85, KEYCODE_MEDIA_STOP = 86, KEYCODE_MEDIA_NEXT = 87,
        KEYCODE_MEDIA_PREVIOUS = 88, KEYCODE_MEDIA_REWIND = 89, KEYCODE_MEDIA_FAST_FORWARD = 90, KEYCODE_MUTE = 91,
        KEYCODE_PAGE_UP = 92, KEYCODE_PAGE_DOWN = 93, KEYCODE_PICTSYMBOLS = 94, KEYCODE_SWITCH_CHARSET = 95,
        KEYCODE_BUTTON_A = 96, KEYCODE_BUTTON_B = 97, KEYCODE_BUTTON_C = 98, KEYCODE_BUTTON_X = 99, KEYCODE_BUTTON_Y = 100,
        KEYCODE_BUTTON_Z = 101, KEYCODE_BUTTON_L1 = 102, KEYCODE_BUTTON_R1 = 103, KEYCODE_BUTTON_L2 = 104,
        KEYCODE_BUTTON_R2 = 105, KEYCODE_BUTTON_THUMBL = 106, KEYCODE_BUTTON_THUMBR = 107, KEYCODE_BUTTON_START = 108,
        KEYCODE_BUTTON_SELECT = 109, KEYCODE_BUTTON_MODE = 110, KEYCODE_ESCAPE = 111, KEYCODE_FORWARD_DEL = 112,
        KEYCODE_CTRL_LEFT = 113, KEYCODE_CTRL_RIGHT = 114, KEYCODE_CAPS_LOCK = 115, KEYCODE_SCROLL_LOCK = 116,
        KEYCODE_META_LEFT = 117, KEYCODE_META_RIGHT = 118, KEYCODE_FUNCTION = 119, KEYCODE_SYSRQ = 120, KEYCODE_BREAK = 121,
        KEYCODE_MOVE_HOME = 122, KEYCODE_MOVE_END = 123, KEYCODE_INSERT = 124, KEYCODE_FORWARD = 125,
        KEYCODE_MEDIA_PLAY = 126, KEYCODE_MEDIA_PAUSE = 127, KEYCODE_MEDIA_CLOSE = 128, KEYCODE_MEDIA_EJECT = 129,
        KEYCODE_MEDIA_RECORD = 130, KEYCODE_F1 = 131, KEYCODE_F2 = 132, KEYCODE_F3 = 133, KEYCODE_F4 = 134, KEYCODE_F5 = 135,
        KEYCODE_F6 = 136, KEYCODE_F7 = 137, KEYCODE_F8 = 138, KEYCODE_F9 = 139, KEYCODE_F10 = 140, KEYCODE_F11 = 141,
        KEYCODE_F12 = 142, KEYCODE_NUM_LOCK = 143, KEYCODE_NUMPAD_0 = 144, KEYCODE_NUMPAD_1 = 145, KEYCODE_NUMPAD_2 = 146,
        KEYCODE_NUMPAD_3 = 147, KEYCODE_NUMPAD_4 = 148, KEYCODE_NUMPAD_5 = 149, KEYCODE_NUMPAD_6 = 150,
        KEYCODE_NUMPAD_7 = 151, KEYCODE_NUMPAD_8 = 152, KEYCODE_NUMPAD_9 = 153, KEYCODE_NUMPAD_DIVIDE = 154,
        KEYCODE_NUMPAD_MULTIPLY = 155, KEYCODE_NUMPAD_SUBTRACT = 156, KEYCODE_NUMPAD_ADD = 157, KEYCODE_NUMPAD_DOT = 158,
        KEYCODE_NUMPAD_COMMA = 159, KEYCODE_NUMPAD_ENTER = 160, KEYCODE_NUMPAD_EQUALS = 161, KEYCODE_NUMPAD_LEFT_PAREN = 162,
        KEYCODE_NUMPAD_RIGHT_PAREN = 163, KEYCODE_VOLUME_MUTE = 164, KEYCODE_INFO = 165, KEYCODE_CHANNEL_UP = 166,
        KEYCODE_CHANNEL_DOWN = 167, KEYCODE_ZOOM_IN = 168, KEYCODE_ZOOM_OUT = 169, KEYCODE_TV = 170, KEYCODE_WINDOW = 171,
        KEYCODE_GUIDE = 172, KEYCODE_DVR = 173, KEYCODE_BOOKMARK = 174, KEYCODE_CAPTIONS = 175, KEYCODE_SETTINGS = 176,
        KEYCODE_TV_POWER = 177, KEYCODE_TV_INPUT = 178, KEYCODE_STB_POWER = 179, KEYCODE_STB_INPUT = 180,
        KEYCODE_AVR_POWER = 181, KEYCODE_AVR_INPUT = 182, KEYCODE_PROG_RED = 183, KEYCODE_PROG_GREEN = 184,
        KEYCODE_PROG_YELLOW = 185, KEYCODE_PROG_BLUE = 186, KEYCODE_APP_SWITCH = 187, KEYCODE_BUTTON_1 = 188,
        KEYCODE_BUTTON_2 = 189, KEYCODE_BUTTON_3 = 190, KEYCODE_BUTTON_4 = 191, KEYCODE_BUTTON_5 = 192,
        KEYCODE_BUTTON_6 = 193, KEYCODE_BUTTON_7 = 194, KEYCODE_BUTTON_8 = 195, KEYCODE_BUTTON_9 = 196,
        KEYCODE_BUTTON_10 = 197, KEYCODE_BUTTON_11 = 198, KEYCODE_BUTTON_12 = 199, KEYCODE_BUTTON_13 = 200,
        KEYCODE_BUTTON_14 = 201, KEYCODE_BUTTON_15 = 202, KEYCODE_BUTTON_16 = 203, KEYCODE_LANGUAGE_SWITCH = 204,
        KEYCODE_MANNER_MODE = 205, KEYCODE_3D_MODE = 206, KEYCODE_CONTACTS = 207, KEYCODE_CALENDAR = 208,
        KEYCODE_MUSIC = 209, KEYCODE_CALCULATOR = 210, KEYCODE_ZENKAKU_HANKAKU = 211, KEYCODE_EISU = 212,
        KEYCODE_MUHENKAN = 213, KEYCODE_HENKAN = 214, KEYCODE_KATAKANA_HIRAGANA = 215, KEYCODE_YEN = 216, KEYCODE_RO = 217,
        KEYCODE_KANA = 218, KEYCODE_ASSIST = 219, KEYCODE_BRIGHTNESS_DOWN = 220, KEYCODE_BRIGHTNESS_UP = 221,
        KEYCODE_MEDIA_AUDIO_TRACK = 222, KEYCODE_SLEEP = 223, KEYCODE_WAKEUP = 224, KEYCODE_PAIRING = 225,
        KEYCODE_MEDIA_TOP_MENU = 226, KEYCODE_11 = 227, KEYCODE_12 = 228, KEYCODE_LAST_CHANNEL = 229,
        KEYCODE_TV_DATA_SERVICE = 230, KEYCODE_VOICE_ASSIST = 231, KEYCODE_TV_RADIO_SERVICE = 232, KEYCODE_TV_TELETEXT = 233,
        KEYCODE_TV_NUMBER_ENTRY = 234, KEYCODE_TV_TERRESTRIAL_ANALOG = 235, KEYCODE_TV_TERRESTRIAL_DIGITAL = 236,
        KEYCODE_TV_SATELLITE = 237, KEYCODE_TV_SATELLITE_BS = 238, KEYCODE_TV_SATELLITE_CS = 239,
        KEYCODE_TV_SATELLITE_SERVICE = 240, KEYCODE_TV_NETWORK = 241, KEYCODE_TV_ANTENNA_CABLE = 242,
        KEYCODE_TV_INPUT_HDMI_1 = 243, KEYCODE_TV_INPUT_HDMI_2 = 244, KEYCODE_TV_INPUT_HDMI_3 = 245,
        KEYCODE_TV_INPUT_HDMI_4 = 246, KEYCODE_TV_INPUT_COMPOSITE_1 = 247, KEYCODE_TV_INPUT_COMPOSITE_2 = 248,
        KEYCODE_TV_INPUT_COMPONENT_1 = 249, KEYCODE_TV_INPUT_COMPONENT_2 = 250, KEYCODE_TV_INPUT_VGA_1 = 251,
        KEYCODE_TV_AUDIO_DESCRIPTION = 252, KEYCODE_TV_AUDIO_DESCRIPTION_MIX_UP = 253,
        KEYCODE_TV_AUDIO_DESCRIPTION_MIX_DOWN = 254, KEYCODE_TV_ZOOM_MODE = 255, KEYCODE_TV_CONTENTS_MENU = 256,
        KEYCODE_TV_MEDIA_CONTEXT_MENU = 257, KEYCODE_TV_TIMER_PROGRAMMING = 258, KEYCODE_HELP = 259,
        KEYCODE_NAVIGATE_PREVIOUS = 260, KEYCODE_NAVIGATE_NEXT = 261, KEYCODE_NAVIGATE_IN = 262, KEYCODE_NAVIGATE_OUT = 263,
        KEYCODE_STEM_PRIMARY = 264, KEYCODE_STEM_1 = 265, KEYCODE_STEM_2 = 266, KEYCODE_STEM_3 = 267,
        KEYCODE_DPAD_UP_LEFT = 268, KEYCODE_DPAD_DOWN_LEFT = 269, KEYCODE_DPAD_UP_RIGHT = 270, KEYCODE_DPAD_DOWN_RIGHT = 271,
        KEYCODE_MEDIA_SKIP_FORWARD = 272, KEYCODE_MEDIA_SKIP_BACKWARD = 273, KEYCODE_MEDIA_STEP_FORWARD = 274,
        KEYCODE_MEDIA_STEP_BACKWARD = 275, KEYCODE_SOFT_SLEEP = 276, KEYCODE_CUT = 277, KEYCODE_COPY = 278,
        KEYCODE_PASTE = 279, KEYCODE_SYSTEM_NAVIGATION_UP = 280, KEYCODE_SYSTEM_NAVIGATION_DOWN = 281,
        KEYCODE_SYSTEM_NAVIGATION_LEFT = 282, KEYCODE_SYSTEM_NAVIGATION_RIGHT = 283, KEYCODE_ALL_APPS = 284,
        KEYCODE_REFRESH = 285, KEYCODE_THUMBS_UP = 286, KEYCODE_THUMBS_DOWN = 287, KEYCODE_PROFILE_SWITCH = 288,
        KEYCODE_VIDEO_APP_1 = 289, KEYCODE_VIDEO_APP_2 = 290, KEYCODE_VIDEO_APP_3 = 291, KEYCODE_VIDEO_APP_4 = 292,
        KEYCODE_VIDEO_APP_5 = 293, KEYCODE_VIDEO_APP_6 = 294, KEYCODE_VIDEO_APP_7 = 295, KEYCODE_VIDEO_APP_8 = 296,
        KEYCODE_FEATURED_APP_1 = 297, KEYCODE_FEATURED_APP_2 = 298, KEYCODE_FEATURED_APP_3 = 299,
        KEYCODE_FEATURED_APP_4 = 300, KEYCODE_DEMO_APP_1 = 301, KEYCODE_DEMO_APP_2 = 302, KEYCODE_DEMO_APP_3 = 303,
        KEYCODE_DEMO_APP_4 = 304, KEYCODE_KEYBOARD_BACKLIGHT_DOWN = 305, KEYCODE_KEYBOARD_BACKLIGHT_UP = 306,
        KEYCODE_KEYBOARD_BACKLIGHT_TOGGLE = 307, KEYCODE_STYLUS_BUTTON_PRIMARY = 308, KEYCODE_STYLUS_BUTTON_SECONDARY = 309,
        KEYCODE_STYLUS_BUTTON_TERTIARY = 310, KEYCODE_STYLUS_BUTTON_TAIL = 311, KEYCODE_RECENT_APPS = 312,
        KEYCODE_MACRO_1 = 313, KEYCODE_MACRO_2 = 314, KEYCODE_MACRO_3 = 315, KEYCODE_MACRO_4 = 316,
        KEYCODE_EMOJI_PICKER = 317, KEYCODE_SCREENSHOT = 318, KEYCODE_DICTATE = 319, KEYCODE_NEW = 320, KEYCODE_CLOSE = 321,
        KEYCODE_DO_NOT_DISTURB = 322, KEYCODE_PRINT = 323, KEYCODE_LOCK = 324, KEYCODE_FULLSCREEN = 325, KEYCODE_F13 = 326,
        KEYCODE_F14 = 327, KEYCODE_F15 = 328, KEYCODE_F16 = 329, KEYCODE_F17 = 330, KEYCODE_F18 = 331, KEYCODE_F19 = 332,
        KEYCODE_F20 = 333, KEYCODE_F21 = 334, KEYCODE_F22 = 335, KEYCODE_F23 = 336, KEYCODE_F24 = 337, LAST_KEYCODE = 337,
        MAX_KEYCODE = 84, ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MULTIPLE = 2, META_CAP_LOCKED = 256, META_ALT_LOCKED = 512,
        META_SYM_LOCKED = 1024, META_SELECTING = 2048, META_ALT_ON = 2, META_ALT_LEFT_ON = 16, META_ALT_RIGHT_ON = 32,
        META_SHIFT_ON = 1, META_SHIFT_LEFT_ON = 64, META_SHIFT_RIGHT_ON = 128, META_SYM_ON = 4, META_FUNCTION_ON = 8,
        META_CTRL_ON = 4096, META_CTRL_LEFT_ON = 8192, META_CTRL_RIGHT_ON = 16384, META_META_ON = 65536,
        META_META_LEFT_ON = 131072, META_META_RIGHT_ON = 262144, META_CAPS_LOCK_ON = 1048576, META_NUM_LOCK_ON = 2097152,
        META_SCROLL_LOCK_ON = 4194304, META_SHIFT_MASK = 193, META_ALT_MASK = 50, META_CTRL_MASK = 28672,
        META_META_MASK = 458752, FLAG_WOKE_HERE = 1, FLAG_SOFT_KEYBOARD = 2, FLAG_KEEP_TOUCH_MODE = 4, FLAG_FROM_SYSTEM = 8,
        FLAG_EDITOR_ACTION = 16, FLAG_CANCELED = 32, FLAG_VIRTUAL_HARD_KEY = 64, FLAG_LONG_PRESS = 128,
        FLAG_CANCELED_LONG_PRESS = 256, FLAG_TRACKING = 512, FLAG_FALLBACK = 1024, FLAG_IS_ACCESSIBILITY_EVENT = 2048,
        FLAG_PREDISPATCH = 536870912, FLAG_START_TRACKING = 1073741824, FLAG_TAINTED = -2147483648;
    public static final Creator<KeyEvent> CREATOR = new Creator<KeyEvent>() {
        public KeyEvent createFromParcel(Parcel in) { return new KeyEvent(in.readInt(), in.readInt()); }
        public KeyEvent[] newArray(int size) { return new KeyEvent[size]; }
    };

    public interface Callback {
        boolean onKeyDown(int code, KeyEvent event);
        boolean onKeyLongPress(int code, KeyEvent event);
        boolean onKeyUp(int code, KeyEvent event);
        boolean onKeyMultiple(int code, int count, KeyEvent event);
    }

    /** Which keys are down, and who wanted to know when they go up. */
    public static class DispatcherState {
        private int code;
        private Object target;
        private final HashSet<Integer> longOnes = new HashSet<>();

        public void reset() {
            code = 0;
            target = null;
            longOnes.clear();
        }

        public void reset(Object target) { if (this.target == target) { code = 0; this.target = null; } }

        public void startTracking(KeyEvent event, Object target) {
            if (event.action != ACTION_DOWN) throw new IllegalArgumentException("Can only start tracking on a down event");
            code = event.code;
            this.target = target;
        }

        public boolean isTracking(KeyEvent event) { return code == event.code; }
        public void performedLongPress(KeyEvent event) { longOnes.add(event.code); }

        public void handleUpEvent(KeyEvent event) {
            boolean was = longOnes.remove(event.code);
            if (code == event.code) {
                event.flags |= FLAG_TRACKING | (was ? FLAG_CANCELED | FLAG_CANCELED_LONG_PRESS : 0);
                code = 0;
                target = null;
            }
        }
    }

    private int action, code, repeat, meta, flags, source = InputDevice.SOURCE_KEYBOARD;
    private long down, time;
    private String characters;
    private boolean tracks;

    public KeyEvent(int action, int code) { this(0, 0, action, code, 0, 0, 0, 0, 0); }
    public KeyEvent(long down, long time, int action, int code, int repeat) { this(down, time, action, code, repeat, 0, 0, 0, 0); }
    public KeyEvent(long down, long time, int action, int code, int repeat, int meta) { this(down, time, action, code, repeat, meta, 0, 0, 0); }
    public KeyEvent(long down, long time, int action, int code, int repeat, int meta, int device, int scan) { this(down, time, action, code, repeat, meta, device, scan, 0); }
    public KeyEvent(long down, long time, int action, int code, int repeat, int meta, int device, int scan, int flags) { this(down, time, action, code, repeat, meta, device, scan, flags, InputDevice.SOURCE_KEYBOARD); }

    public KeyEvent(long down, long time, int action, int code, int repeat, int meta, int device, int scan, int flags, int source) {
        this.down = down;
        this.time = time;
        this.action = action;
        this.code = code;
        this.repeat = repeat;
        this.meta = meta;
        this.flags = flags;
        this.source = source;
    }

    public KeyEvent(long time, String characters, int device, int flags) {
        this(time, time, ACTION_MULTIPLE, KEYCODE_UNKNOWN, 0, 0, device, 0, flags);
        this.characters = characters;
    }

    public KeyEvent(KeyEvent other) {
        this(other.down, other.time, other.action, other.code, other.repeat, other.meta, 0, 0, other.flags, other.source);
        characters = other.characters;
    }

    public static KeyEvent changeAction(KeyEvent event, int action) {
        KeyEvent out = new KeyEvent(event);
        out.action = action;
        return out;
    }

    public static KeyEvent changeFlags(KeyEvent event, int flags) {
        KeyEvent out = new KeyEvent(event);
        out.flags = flags;
        return out;
    }

    public static KeyEvent changeTimeRepeat(KeyEvent event, long time, int repeat) {
        KeyEvent out = new KeyEvent(event);
        out.time = time;
        out.repeat = repeat;
        return out;
    }

    public static int getMaxKeyCode() { return 320; }
    public static int getDeadChar(int accent, int c) { return 0; }
    public int getAction() { return action; }
    public int getKeyCode() { return code; }
    public int getRepeatCount() { return repeat; }
    public int getMetaState() { return meta; }
    public int getModifiers() { return meta & (META_SHIFT_ON | META_ALT_ON | META_CTRL_ON | META_META_ON); }
    public int getFlags() { return flags; }
    public int getSource() { return source; }
    public void setSource(int source) { this.source = source; }
    public int getDeviceId() { return -1; }
    public int getScanCode() { return 0; }
    public long getDownTime() { return down; }
    public long getEventTime() { return time; }
    public String getCharacters() { return characters; }
    public boolean isShiftPressed() { return (meta & META_SHIFT_ON) != 0; }
    public boolean isAltPressed() { return (meta & META_ALT_ON) != 0; }
    public boolean isCtrlPressed() { return (meta & META_CTRL_ON) != 0; }
    public boolean isMetaPressed() { return (meta & META_META_ON) != 0; }
    public boolean isSymPressed() { return (meta & META_SYM_ON) != 0; }
    public boolean isFunctionPressed() { return (meta & META_FUNCTION_ON) != 0; }
    public boolean isCapsLockOn() { return (meta & META_CAPS_LOCK_ON) != 0; }
    public boolean isNumLockOn() { return (meta & META_NUM_LOCK_ON) != 0; }
    public boolean isCanceled() { return (flags & FLAG_CANCELED) != 0; }
    public void cancel() { flags |= FLAG_CANCELED; }
    public boolean isLongPress() { return (flags & FLAG_LONG_PRESS) != 0; }
    public boolean isTracking() { return (flags & FLAG_TRACKING) != 0; }
    public void startTracking() { tracks = true; }
    public boolean isSystem() { return code == KEYCODE_BACK || code == KEYCODE_HOME || code == KEYCODE_MENU || code == KEYCODE_POWER || code == KEYCODE_VOLUME_UP || code == KEYCODE_VOLUME_DOWN; }
    public boolean isPrintingKey() { return getUnicodeChar() > 32; }
    public boolean hasNoModifiers() { return getModifiers() == 0; }
    public boolean hasModifiers(int modifiers) { return getModifiers() == (modifiers & (META_SHIFT_ON | META_ALT_ON | META_CTRL_ON | META_META_ON)); }
    public static int getModifierMetaStateMask() { return META_SHIFT_MASK | META_ALT_MASK | META_CTRL_MASK | META_META_MASK | META_SYM_ON | META_FUNCTION_ON; }

    public static int normalizeMetaState(int meta) {
        if ((meta & META_SHIFT_MASK) != 0) meta |= META_SHIFT_ON;
        if ((meta & META_ALT_MASK) != 0) meta |= META_ALT_ON;
        if ((meta & META_CTRL_MASK) != 0) meta |= META_CTRL_ON;
        if ((meta & META_META_MASK) != 0) meta |= META_META_ON;
        return meta;
    }

    public static boolean metaStateHasNoModifiers(int meta) { return metaStateHasModifiers(meta, 0); }
    public static boolean metaStateHasModifiers(int meta, int modifiers) { return (normalizeMetaState(meta) & (META_SHIFT_ON | META_ALT_ON | META_CTRL_ON | META_META_ON)) == modifiers; }
    public static boolean isModifierKey(int code) { return code == KEYCODE_SHIFT_LEFT || code == KEYCODE_SHIFT_RIGHT || code == KEYCODE_ALT_LEFT || code == KEYCODE_ALT_RIGHT || code == KEYCODE_CTRL_LEFT || code == KEYCODE_CTRL_RIGHT; }
    public static boolean isGamepadButton(int code) { return code >= KEYCODE_BUTTON_A && code <= KEYCODE_BUTTON_MODE; }
    public static boolean isConfirmKey(int code) { return code == KEYCODE_DPAD_CENTER || code == KEYCODE_ENTER || code == KEYCODE_SPACE || code == KEYCODE_NUMPAD_ENTER; }
    public int getUnicodeChar() { return getUnicodeChar(meta); }

    public int getUnicodeChar(int meta) {
        boolean shift = (meta & META_SHIFT_ON) != 0;
        if (code >= KEYCODE_A && code <= KEYCODE_Z) return (shift ? 'A' : 'a') + code - KEYCODE_A;
        if (code >= KEYCODE_0 && code <= KEYCODE_9) return shift ? ")!@#$%^&*(".charAt(code - KEYCODE_0) : '0' + code - KEYCODE_0;
        switch (code) {
            case KEYCODE_SPACE: return ' ';
            case KEYCODE_ENTER: return '\n';
            case KEYCODE_TAB: return '\t';
            case KEYCODE_PERIOD: return shift ? '>' : '.';
            case KEYCODE_COMMA: return shift ? '<' : ',';
            case KEYCODE_MINUS: return shift ? '_' : '-';
            case KEYCODE_EQUALS: return shift ? '+' : '=';
            case KEYCODE_SLASH: return shift ? '?' : '/';
        }
        return 0;
    }

    public char getNumber() { return code >= KEYCODE_0 && code <= KEYCODE_9 ? (char) ('0' + code - KEYCODE_0) : 0; }
    public char getMatch(char[] chars) { return getMatch(chars, 0); }

    public char getMatch(char[] chars, int meta) {
        int c = getUnicodeChar(meta);
        for (char one : chars) if (one == c) return one;
        return 0;
    }

    public char getDisplayLabel() { return Character.toUpperCase((char) getUnicodeChar(0)); }
    public KeyCharacterMap getKeyCharacterMap() { return KeyCharacterMap.load(-1); }
    public final boolean dispatch(Callback to) { return dispatch(to, null, null); }

    public final boolean dispatch(Callback to, DispatcherState state, Object target) {
        if (action == ACTION_DOWN) {
            tracks = false;
            boolean done = to.onKeyDown(code, this);
            if (state != null) {
                if (done && repeat == 0 && tracks) state.startTracking(this, target);
                else if (isLongPress() && state.isTracking(this) && to.onKeyLongPress(code, this)) {
                    state.performedLongPress(this);
                    done = true;
                }
            }
            return done;
        }
        if (action == ACTION_UP) {
            if (state != null) state.handleUpEvent(this);
            return to.onKeyUp(code, this);
        }
        return action == ACTION_MULTIPLE && to.onKeyMultiple(code, repeat, this);
    }

    public static String keyCodeToString(int code) {
        if (code >= KEYCODE_A && code <= KEYCODE_Z) return "KEYCODE_" + (char) ('A' + code - KEYCODE_A);
        if (code >= KEYCODE_0 && code <= KEYCODE_9) return "KEYCODE_" + (code - KEYCODE_0);
        return code == KEYCODE_BACK ? "KEYCODE_BACK" : code == KEYCODE_DEL ? "KEYCODE_DEL" : code == KEYCODE_ENTER ? "KEYCODE_ENTER" : Integer.toString(code);
    }

    public static int keyCodeFromString(String name) {
        if (name.startsWith("KEYCODE_")) name = name.substring(8);
        if (name.length() == 1 && name.charAt(0) >= 'A' && name.charAt(0) <= 'Z') return KEYCODE_A + name.charAt(0) - 'A';
        if (name.length() == 1 && Character.isDigit(name.charAt(0))) return KEYCODE_0 + name.charAt(0) - '0';
        return KEYCODE_UNKNOWN;
    }

    /** The key for a letter, or 0. */
    public static int petrelCode(char c) {
        if (c >= 'a' && c <= 'z') return KEYCODE_A + c - 'a';
        if (c >= 'A' && c <= 'Z') return KEYCODE_A + c - 'A';
        if (c >= '0' && c <= '9') return KEYCODE_0 + c - '0';
        return c == ' ' ? KEYCODE_SPACE : c == '\n' ? KEYCODE_ENTER : c == '.' ? KEYCODE_PERIOD : c == ',' ? KEYCODE_COMMA : c == '-' ? KEYCODE_MINUS : 0;
    }

    public void writeToParcel(Parcel out, int flags) {
        out.writeInt(action);
        out.writeInt(code);
    }

    public String toString() { return "KeyEvent { action=" + (action == 0 ? "ACTION_DOWN" : "ACTION_UP") + ", keyCode=" + keyCodeToString(code) + ", repeatCount=" + repeat + " }"; }

    public boolean getKeyData(KeyCharacterMap.KeyData out) {
        out.displayLabel = getDisplayLabel();
        out.number = getNumber();
        if (out.displayLabel == 0) return false;
        out.meta[0] = (char) getUnicodeChar(0);
        out.meta[1] = (char) getUnicodeChar(META_SHIFT_ON);
        return true;
    }
}
