// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.res;

import android.os.LocaleList;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.Locale;

/** What the device is like, as far as resources depend on it. */
public final class Configuration implements Parcelable, Comparable<Configuration> {
    public static final Configuration EMPTY = new Configuration();
    public static final int MNC_ZERO = 65535, COLOR_MODE_WIDE_COLOR_GAMUT_MASK = 3,
        COLOR_MODE_WIDE_COLOR_GAMUT_UNDEFINED = 0, COLOR_MODE_WIDE_COLOR_GAMUT_NO = 1,
        COLOR_MODE_WIDE_COLOR_GAMUT_YES = 2, COLOR_MODE_HDR_MASK = 12, COLOR_MODE_HDR_SHIFT = 2,
        COLOR_MODE_HDR_UNDEFINED = 0, COLOR_MODE_HDR_NO = 4, COLOR_MODE_HDR_YES = 8, COLOR_MODE_UNDEFINED = 0,
        SCREENLAYOUT_SIZE_MASK = 15, SCREENLAYOUT_SIZE_UNDEFINED = 0, SCREENLAYOUT_SIZE_SMALL = 1,
        SCREENLAYOUT_SIZE_NORMAL = 2, SCREENLAYOUT_SIZE_LARGE = 3, SCREENLAYOUT_SIZE_XLARGE = 4,
        SCREENLAYOUT_LONG_MASK = 48, SCREENLAYOUT_LONG_UNDEFINED = 0, SCREENLAYOUT_LONG_NO = 16,
        SCREENLAYOUT_LONG_YES = 32, SCREENLAYOUT_LAYOUTDIR_MASK = 192, SCREENLAYOUT_LAYOUTDIR_SHIFT = 6,
        SCREENLAYOUT_LAYOUTDIR_UNDEFINED = 0, SCREENLAYOUT_LAYOUTDIR_LTR = 64, SCREENLAYOUT_LAYOUTDIR_RTL = 128,
        SCREENLAYOUT_ROUND_MASK = 768, SCREENLAYOUT_ROUND_SHIFT = 8, SCREENLAYOUT_ROUND_UNDEFINED = 0,
        SCREENLAYOUT_ROUND_NO = 256, SCREENLAYOUT_ROUND_YES = 512, SCREENLAYOUT_UNDEFINED = 0,
        SCREENLAYOUT_COMPAT_NEEDED = 268435456, FONT_WEIGHT_ADJUSTMENT_UNDEFINED = 2147483647, TOUCHSCREEN_UNDEFINED = 0,
        TOUCHSCREEN_NOTOUCH = 1, TOUCHSCREEN_STYLUS = 2, TOUCHSCREEN_FINGER = 3, KEYBOARD_UNDEFINED = 0,
        KEYBOARD_NOKEYS = 1, KEYBOARD_QWERTY = 2, KEYBOARD_12KEY = 3, KEYBOARDHIDDEN_UNDEFINED = 0,
        KEYBOARDHIDDEN_NO = 1, KEYBOARDHIDDEN_YES = 2, KEYBOARDHIDDEN_SOFT = 3, HARDKEYBOARDHIDDEN_UNDEFINED = 0,
        HARDKEYBOARDHIDDEN_NO = 1, HARDKEYBOARDHIDDEN_YES = 2, NAVIGATION_UNDEFINED = 0, NAVIGATION_NONAV = 1,
        NAVIGATION_DPAD = 2, NAVIGATION_TRACKBALL = 3, NAVIGATION_WHEEL = 4, NAVIGATIONHIDDEN_UNDEFINED = 0,
        NAVIGATIONHIDDEN_NO = 1, NAVIGATIONHIDDEN_YES = 2, ORIENTATION_UNDEFINED = 0, ORIENTATION_PORTRAIT = 1,
        ORIENTATION_LANDSCAPE = 2, ORIENTATION_SQUARE = 3, UI_MODE_TYPE_MASK = 15, UI_MODE_TYPE_UNDEFINED = 0,
        UI_MODE_TYPE_NORMAL = 1, UI_MODE_TYPE_DESK = 2, UI_MODE_TYPE_CAR = 3, UI_MODE_TYPE_TELEVISION = 4,
        UI_MODE_TYPE_APPLIANCE = 5, UI_MODE_TYPE_WATCH = 6, UI_MODE_TYPE_VR_HEADSET = 7, UI_MODE_NIGHT_MASK = 48,
        UI_MODE_NIGHT_UNDEFINED = 0, UI_MODE_NIGHT_NO = 16, UI_MODE_NIGHT_YES = 32, SCREEN_WIDTH_DP_UNDEFINED = 0,
        SCREEN_HEIGHT_DP_UNDEFINED = 0, SMALLEST_SCREEN_WIDTH_DP_UNDEFINED = 0, DENSITY_DPI_UNDEFINED = 0,
        DENSITY_DPI_ANY = 65534, DENSITY_DPI_NONE = 65535;
    public static final int GRAMMATICAL_GENDER_NOT_SPECIFIED = 0, GRAMMATICAL_GENDER_NEUTRAL = 1, GRAMMATICAL_GENDER_FEMININE = 2,
        GRAMMATICAL_GENDER_MASCULINE = 3;
    public static final Parcelable.Creator<Configuration> CREATOR = new Parcelable.Creator<Configuration>() {
        public Configuration createFromParcel(Parcel in) { return new Configuration((Configuration) in.readValue(null)); }
        public Configuration[] newArray(int size) { return new Configuration[size]; }
    };

    public float fontScale;
    public int mcc, mnc, screenLayout, colorMode, fontWeightAdjustment, touchscreen, keyboard, keyboardHidden, hardKeyboardHidden,
        navigation, navigationHidden, orientation, uiMode, screenWidthDp, screenHeightDp, smallestScreenWidthDp, densityDpi;
    public Locale locale;
    public boolean userSetLocale;
    private LocaleList locales;

    public Configuration() {
        unset();
    }

    public Configuration(Configuration other) {
        setTo(other);
    }

    /** What the device is like now. */
    public static Configuration petrelNow() {
        Configuration out = new Configuration();
        float density = petrel.Host.density();
        int width = (int) (petrel.Host.width() / density), height = (int) (petrel.Host.height() / density), small = Math.min(width, height);
        out.fontScale = 1;
        out.fontWeightAdjustment = 0;
        out.screenWidthDp = width;
        out.screenHeightDp = height;
        out.smallestScreenWidthDp = small;
        out.densityDpi = Resources.petrelDensity();
        out.orientation = width > height ? ORIENTATION_LANDSCAPE : ORIENTATION_PORTRAIT;
        out.setLocale(Locale.getDefault());
        out.userSetLocale = false;
        out.screenLayout = out.screenLayout & SCREENLAYOUT_LAYOUTDIR_MASK | SCREENLAYOUT_LONG_YES | SCREENLAYOUT_ROUND_NO
            | (small >= 720 ? SCREENLAYOUT_SIZE_XLARGE : small >= 480 ? SCREENLAYOUT_SIZE_LARGE : SCREENLAYOUT_SIZE_NORMAL);
        out.colorMode = COLOR_MODE_WIDE_COLOR_GAMUT_NO | COLOR_MODE_HDR_NO;
        out.touchscreen = TOUCHSCREEN_FINGER;
        out.keyboard = KEYBOARD_NOKEYS;
        out.keyboardHidden = KEYBOARDHIDDEN_NO;
        out.hardKeyboardHidden = HARDKEYBOARDHIDDEN_YES;
        out.navigation = NAVIGATION_NONAV;
        out.navigationHidden = NAVIGATIONHIDDEN_YES;
        out.uiMode = UI_MODE_TYPE_NORMAL | (petrel.Host.dark() ? UI_MODE_NIGHT_YES : UI_MODE_NIGHT_NO);
        return out;
    }

    public void unset() {
        setToDefaults();
        fontScale = 0;
    }

    public void setToDefaults() {
        fontScale = 1;
        mcc = mnc = touchscreen = keyboard = keyboardHidden = hardKeyboardHidden = navigation = navigationHidden = orientation = 0;
        screenLayout = colorMode = uiMode = screenWidthDp = screenHeightDp = smallestScreenWidthDp = densityDpi = 0;
        fontWeightAdjustment = FONT_WEIGHT_ADJUSTMENT_UNDEFINED;
        locale = null;
        locales = null;
        userSetLocale = false;
    }

    public void setTo(Configuration other) {
        fontScale = other.fontScale;
        mcc = other.mcc;
        mnc = other.mnc;
        locale = other.locale;
        locales = other.locales;
        userSetLocale = other.userSetLocale;
        touchscreen = other.touchscreen;
        keyboard = other.keyboard;
        keyboardHidden = other.keyboardHidden;
        hardKeyboardHidden = other.hardKeyboardHidden;
        navigation = other.navigation;
        navigationHidden = other.navigationHidden;
        orientation = other.orientation;
        screenLayout = other.screenLayout;
        colorMode = other.colorMode;
        uiMode = other.uiMode;
        screenWidthDp = other.screenWidthDp;
        screenHeightDp = other.screenHeightDp;
        smallestScreenWidthDp = other.smallestScreenWidthDp;
        densityDpi = other.densityDpi;
        fontWeightAdjustment = other.fontWeightAdjustment;
    }

    public boolean isLayoutSizeAtLeast(int size) {
        int own = screenLayout & SCREENLAYOUT_SIZE_MASK;
        return own != SCREENLAYOUT_SIZE_UNDEFINED && own >= size;
    }

    private static int parts(int own, int delta, int mask) { return (delta & mask) != 0 ? own & ~mask | delta & mask : own; }

    private static final int[] LAYOUT_MASKS = {SCREENLAYOUT_SIZE_MASK, SCREENLAYOUT_LONG_MASK, SCREENLAYOUT_LAYOUTDIR_MASK, SCREENLAYOUT_ROUND_MASK},
        MODE_MASKS = {UI_MODE_TYPE_MASK, UI_MODE_NIGHT_MASK}, COLOR_MASKS = {COLOR_MODE_WIDE_COLOR_GAMUT_MASK, COLOR_MODE_HDR_MASK};

    private static int merged(int own, int delta, int[] masks) {
        for (int mask : masks) own = parts(own, delta, mask);
        return own;
    }

    /** Takes over what the other one says, and returns what that changed. */
    public int updateFrom(Configuration delta) {
        int changed = diff(delta);
        if (delta.fontScale > 0) fontScale = delta.fontScale;
        if (delta.mcc != 0) mcc = delta.mcc;
        if (delta.mnc != 0) mnc = delta.mnc;
        if (!delta.getLocales().isEmpty() && !delta.getLocales().equals(getLocales())) {
            locales = delta.getLocales();
            locale = locales.get(0);
            setLayoutDirection(locale);
        }
        if (delta.userSetLocale) userSetLocale = true;
        if (delta.touchscreen != 0) touchscreen = delta.touchscreen;
        if (delta.keyboard != 0) keyboard = delta.keyboard;
        if (delta.keyboardHidden != 0) keyboardHidden = delta.keyboardHidden;
        if (delta.hardKeyboardHidden != 0) hardKeyboardHidden = delta.hardKeyboardHidden;
        if (delta.navigation != 0) navigation = delta.navigation;
        if (delta.navigationHidden != 0) navigationHidden = delta.navigationHidden;
        if (delta.orientation != 0) orientation = delta.orientation;
        screenLayout = merged(screenLayout, delta.screenLayout, LAYOUT_MASKS);
        colorMode = merged(colorMode, delta.colorMode, COLOR_MASKS);
        uiMode = merged(uiMode, delta.uiMode, MODE_MASKS);
        if (delta.screenWidthDp != 0) screenWidthDp = delta.screenWidthDp;
        if (delta.screenHeightDp != 0) screenHeightDp = delta.screenHeightDp;
        if (delta.smallestScreenWidthDp != 0) smallestScreenWidthDp = delta.smallestScreenWidthDp;
        if (delta.densityDpi != 0) densityDpi = delta.densityDpi;
        if (delta.fontWeightAdjustment != FONT_WEIGHT_ADJUSTMENT_UNDEFINED) fontWeightAdjustment = delta.fontWeightAdjustment;
        return changed;
    }

    /** What would change if this took over the values of the other one. Values that are not set change nothing. */
    public int diff(Configuration delta) {
        int out = 0;
        if (delta.fontScale > 0 && fontScale != delta.fontScale) out |= android.content.pm.ActivityInfo.CONFIG_FONT_SCALE;
        if (delta.mcc != 0 && mcc != delta.mcc) out |= android.content.pm.ActivityInfo.CONFIG_MCC;
        if (delta.mnc != 0 && mnc != delta.mnc) out |= android.content.pm.ActivityInfo.CONFIG_MNC;
        if (!delta.getLocales().isEmpty() && !delta.getLocales().equals(getLocales())) {
            out |= android.content.pm.ActivityInfo.CONFIG_LOCALE | android.content.pm.ActivityInfo.CONFIG_LAYOUT_DIRECTION;
        }
        if (differs(touchscreen, delta.touchscreen)) out |= android.content.pm.ActivityInfo.CONFIG_TOUCHSCREEN;
        if (differs(keyboard, delta.keyboard)) out |= android.content.pm.ActivityInfo.CONFIG_KEYBOARD;
        if (differs(keyboardHidden, delta.keyboardHidden) || differs(hardKeyboardHidden, delta.hardKeyboardHidden)
            || differs(navigationHidden, delta.navigationHidden)) out |= android.content.pm.ActivityInfo.CONFIG_KEYBOARD_HIDDEN;
        if (differs(navigation, delta.navigation)) out |= android.content.pm.ActivityInfo.CONFIG_NAVIGATION;
        if (differs(orientation, delta.orientation)) out |= android.content.pm.ActivityInfo.CONFIG_ORIENTATION;
        int layout = merged(screenLayout, delta.screenLayout, LAYOUT_MASKS) ^ screenLayout;
        if ((layout & SCREENLAYOUT_LAYOUTDIR_MASK) != 0) out |= android.content.pm.ActivityInfo.CONFIG_LAYOUT_DIRECTION;
        if ((layout & ~SCREENLAYOUT_LAYOUTDIR_MASK) != 0) out |= android.content.pm.ActivityInfo.CONFIG_SCREEN_LAYOUT;
        if (merged(colorMode, delta.colorMode, COLOR_MASKS) != colorMode) out |= android.content.pm.ActivityInfo.CONFIG_COLOR_MODE;
        if (merged(uiMode, delta.uiMode, MODE_MASKS) != uiMode) out |= android.content.pm.ActivityInfo.CONFIG_UI_MODE;
        if (differs(screenWidthDp, delta.screenWidthDp) || differs(screenHeightDp, delta.screenHeightDp)) out |= android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE;
        if (differs(smallestScreenWidthDp, delta.smallestScreenWidthDp)) out |= android.content.pm.ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE;
        if (differs(densityDpi, delta.densityDpi)) out |= android.content.pm.ActivityInfo.CONFIG_DENSITY;
        if (delta.fontWeightAdjustment != FONT_WEIGHT_ADJUSTMENT_UNDEFINED && delta.fontWeightAdjustment != fontWeightAdjustment) {
            out |= android.content.pm.ActivityInfo.CONFIG_FONT_WEIGHT_ADJUSTMENT;
        }
        return out;
    }

    private static boolean differs(int own, int delta) { return delta != 0 && own != delta; }

    public static boolean needNewResources(int changes, int interesting) {
        return (changes & (interesting | android.content.pm.ActivityInfo.CONFIG_FONT_SCALE)) != 0;
    }

    public LocaleList getLocales() {
        // The field can be set by anybody.
        if (locale == null) return LocaleList.getEmptyLocaleList();
        if (locales == null || locales.isEmpty() || !locale.equals(locales.get(0))) locales = new LocaleList(locale);
        return locales;
    }

    public void setLocales(LocaleList list) {
        locales = list == null ? LocaleList.getEmptyLocaleList() : list;
        locale = locales.isEmpty() ? null : locales.get(0);
        setLayoutDirection(locale);
    }

    public void setLocale(Locale locale) { setLocales(locale == null ? null : new LocaleList(locale)); }

    public int getLayoutDirection() {
        return (screenLayout & SCREENLAYOUT_LAYOUTDIR_MASK) == SCREENLAYOUT_LAYOUTDIR_RTL ? android.view.View.LAYOUT_DIRECTION_RTL : android.view.View.LAYOUT_DIRECTION_LTR;
    }

    public void setLayoutDirection(Locale locale) {
        boolean right = locale != null && " ar fa he iw ur yi ji dv ps sd ug ckb ".contains(" " + locale.getLanguage() + " ") && !locale.getLanguage().isEmpty();
        screenLayout = screenLayout & ~SCREENLAYOUT_LAYOUTDIR_MASK | (right ? SCREENLAYOUT_LAYOUTDIR_RTL : SCREENLAYOUT_LAYOUTDIR_LTR);
    }

    public boolean isScreenRound() { return (screenLayout & SCREENLAYOUT_ROUND_MASK) == SCREENLAYOUT_ROUND_YES; }
    public boolean isScreenWideColorGamut() { return (colorMode & COLOR_MODE_WIDE_COLOR_GAMUT_MASK) == COLOR_MODE_WIDE_COLOR_GAMUT_YES; }
    public boolean isScreenHdr() { return (colorMode & COLOR_MODE_HDR_MASK) == COLOR_MODE_HDR_YES; }
    public boolean isNightModeActive() { return (uiMode & UI_MODE_NIGHT_MASK) == UI_MODE_NIGHT_YES; }
    public int getGrammaticalGender() { return GRAMMATICAL_GENDER_NOT_SPECIFIED; }

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(new Configuration(this)); }
    public void readFromParcel(Parcel in) { setTo((Configuration) in.readValue(null)); }

    private int[] numbers() {
        return new int[] {mcc, mnc, touchscreen, keyboard, keyboardHidden, hardKeyboardHidden, navigation, navigationHidden, orientation, colorMode,
            screenLayout, uiMode, screenWidthDp, screenHeightDp, smallestScreenWidthDp, densityDpi, fontWeightAdjustment};
    }

    public int compareTo(Configuration other) {
        int order = Float.compare(fontScale, other.fontScale);
        if (order != 0) return order;
        order = getLocales().toLanguageTags().compareTo(other.getLocales().toLanguageTags());
        int[] own = numbers(), others = other.numbers();
        for (int i = 0; order == 0 && i < own.length; i++) order = Integer.compare(own[i], others[i]);
        return order;
    }

    public boolean equals(Configuration other) { return other != null && (other == this || compareTo(other) == 0); }
    public boolean equals(Object other) { return other instanceof Configuration && equals((Configuration) other); }
    public int hashCode() { return 31 * (31 * java.util.Arrays.hashCode(numbers()) + Float.floatToIntBits(fontScale)) + getLocales().hashCode(); }

    public String toString() {
        return "{" + fontScale + " " + getLocales().toLanguageTags() + " sw" + smallestScreenWidthDp + "dp w" + screenWidthDp + "dp h" + screenHeightDp + "dp "
            + densityDpi + "dpi " + (orientation == ORIENTATION_LANDSCAPE ? "land" : "port") + (isNightModeActive() ? " night" : "") + "}";
    }
}
