// SPDX-License-Identifier: GPL-3.0-or-later
package android.icu.text;

import android.icu.util.ULocale;
import java.util.Locale;

public class SimpleDateFormat extends DateFormat {
    private final String pattern;

    public SimpleDateFormat(String pattern) { this(pattern, Locale.getDefault()); }
    public SimpleDateFormat(String pattern, ULocale locale) { this(pattern, locale.toLocale()); }

    public SimpleDateFormat(String pattern, Locale locale) {
        super(new java.text.SimpleDateFormat(pattern, locale));
        this.pattern = pattern;
    }

    public String toPattern() { return pattern; }
}
