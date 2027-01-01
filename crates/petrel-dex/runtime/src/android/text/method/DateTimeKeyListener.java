// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.InputType;
import java.util.Locale;

public class DateTimeKeyListener extends NumberKeyListener {
    public static final char[] CHARACTERS = "0123456789amp:/- ".toCharArray();
    private static DateTimeKeyListener one;

    @Deprecated
    public DateTimeKeyListener() {}
    public DateTimeKeyListener(Locale locale) {}
    public int getInputType() { return InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_NORMAL; }
    protected char[] getAcceptedChars() { return CHARACTERS; }
    @Deprecated
    public static DateTimeKeyListener getInstance() { return getInstance(null); }

    public static DateTimeKeyListener getInstance(Locale locale) {
        if (one == null) one = new DateTimeKeyListener();
        return one;
    }
}
