// SPDX-License-Identifier: GPL-3.0-or-later
package android.icu.text;

import android.icu.util.ULocale;
import java.util.Locale;

public class DateTimePatternGenerator implements Cloneable {
    private final Locale locale;

    private DateTimePatternGenerator(Locale locale) { this.locale = locale; }
    public static DateTimePatternGenerator getInstance() { return new DateTimePatternGenerator(Locale.getDefault()); }
    public static DateTimePatternGenerator getInstance(Locale locale) { return new DateTimePatternGenerator(locale); }
    public static DateTimePatternGenerator getInstance(ULocale locale) { return new DateTimePatternGenerator(locale.toLocale()); }
    public String getBestPattern(String wanted) { return android.text.format.DateFormat.getBestDateTimePattern(locale, wanted); }
}
