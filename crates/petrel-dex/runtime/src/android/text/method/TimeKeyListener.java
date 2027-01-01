// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.InputType;
import java.util.Locale;

public class TimeKeyListener extends NumberKeyListener {
    public static final char[] CHARACTERS = "0123456789amp:".toCharArray();
    private static TimeKeyListener one;

    @Deprecated
    public TimeKeyListener() {}
    public TimeKeyListener(Locale locale) {}
    public int getInputType() { return InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_TIME; }
    protected char[] getAcceptedChars() { return CHARACTERS; }
    @Deprecated
    public static TimeKeyListener getInstance() { return getInstance(null); }

    public static TimeKeyListener getInstance(Locale locale) {
        if (one == null) one = new TimeKeyListener();
        return one;
    }
}
