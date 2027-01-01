// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public class ConfigurationInfo {
    public static final int GL_ES_VERSION_UNDEFINED = 0, INPUT_FEATURE_FIVE_WAY_NAV = 2, INPUT_FEATURE_HARD_KEYBOARD = 1;

    public int reqTouchScreen, reqKeyboardType, reqNavigation, reqInputFeatures, reqGlEsVersion;

    public String getGlEsVersion() { return (reqGlEsVersion >> 16) + "." + (reqGlEsVersion & 0xffff); }
}
