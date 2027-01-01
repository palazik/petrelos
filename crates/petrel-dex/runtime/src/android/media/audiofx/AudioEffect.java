// SPDX-License-Identifier: GPL-3.0-or-later
package android.media.audiofx;

import android.content.Context;

public class AudioEffect {
    public static final String
        ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL = "android.media.action.DISPLAY_AUDIO_EFFECT_CONTROL_PANEL",
        ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION = "android.media.action.OPEN_AUDIO_EFFECT_CONTROL_SESSION",
        ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION = "android.media.action.CLOSE_AUDIO_EFFECT_CONTROL_SESSION",
        EXTRA_AUDIO_SESSION = "android.media.extra.AUDIO_SESSION", EXTRA_PACKAGE_NAME = "android.media.extra.PACKAGE_NAME",
        EXTRA_CONTENT_TYPE = "android.media.extra.CONTENT_TYPE";
    public static final int CONTENT_TYPE_MUSIC = 0, SUCCESS = 0, ERROR = -1;
    AudioEffect() { throw new UnsupportedOperationException("There are no effects for sound here"); }
    public int setEnabled(boolean on) { return ERROR; }
    public boolean getEnabled() { return false; }
    public void release() {}
}
