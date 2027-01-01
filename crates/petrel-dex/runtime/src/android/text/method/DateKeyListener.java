// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.text.InputType;
import java.util.Locale;

public class DateKeyListener extends NumberKeyListener {
    public static final char[] CHARACTERS = "0123456789/-.".toCharArray();
    private static DateKeyListener one;

    @Deprecated
    public DateKeyListener() {}
    public DateKeyListener(Locale locale) {}
    public int getInputType() { return InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE; }
    protected char[] getAcceptedChars() { return CHARACTERS; }
    @Deprecated
    public static DateKeyListener getInstance() { return getInstance(null); }

    public static DateKeyListener getInstance(Locale locale) {
        if (one == null) one = new DateKeyListener();
        return one;
    }
}
