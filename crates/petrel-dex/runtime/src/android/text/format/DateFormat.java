// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.format;

import android.content.Context;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.SpannedString;
import java.text.DateFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

public class DateFormat {
    @Deprecated
    public static final char QUOTE = '\'', AM_PM = 'a', CAPITAL_AM_PM = 'A', DATE = 'd', DAY = 'E', HOUR = 'h', HOUR_OF_DAY = 'k', MINUTE = 'm',
        MONTH = 'M', STANDALONE_MONTH = 'L', SECONDS = 's', TIME_ZONE = 'z', YEAR = 'y';

    /** What was set on the phone, or what is usual in the country. */
    public static boolean is24HourFormat(Context context) {
        String set = context == null ? null : Settings.System.getString(context.getContentResolver(), "time_12_24");
        return set != null ? set.equals("24") : is24HourLocale(locale(context));
    }

    public static boolean is24HourFormat(Context context, int user) { return is24HourFormat(context); }

    public static boolean is24HourLocale(Locale locale) {
        String country = locale.getCountry(), language = locale.getLanguage();
        if (country.isEmpty()) return !(language.equals("en") || language.equals("hi") || language.equals("ar") || language.equals("ko"));
        return " US CA AU NZ IN PK BD PH EG SA AE KR CO MY ".indexOf(" " + country + " ") < 0 || language.equals("fr");
    }

    private static Locale locale(Context context) { return context == null ? Locale.getDefault() : context.getResources().getConfiguration().getLocales().get(0); }

    private static int count(String skeleton, String letters) {
        int out = 0;
        for (int i = 0; i < skeleton.length(); i++) if (letters.indexOf(skeleton.charAt(i)) >= 0) out++;
        return out;
    }

    private static String times(char c, int n) {
        StringBuilder out = new StringBuilder();
        while (n-- > 0) out.append(c);
        return out.toString();
    }

    /** Puts the parts that are asked for into the order of a language. */
    public static String getBestDateTimePattern(Locale locale, String skeleton) {
        int y = count(skeleton, "yu"), m = count(skeleton, "ML"), d = count(skeleton, "d"), e = count(skeleton, "Ec");
        String language = locale.getLanguage();
        boolean east = language.equals("zh") || language.equals("ja") || language.equals("ko"), american = locale.getCountry().equals("US") || language.equals("en") && locale.getCountry().isEmpty();
        boolean points = " de ru uk pl cs sk fi no nb da tr ro bg et lv sl hr sr be kk az hy ka is ".indexOf(" " + language + " ") >= 0;
        String year = y == 0 ? "" : y == 2 ? "yy" : "y", day = times('d', Math.min(d, 2)), month = times('M', m), week = e == 0 ? "" : times('E', e), date;
        if (m == 0) {
            date = year + (y > 0 && d > 0 ? " " : "") + day;
        } else if (m <= 2) {
            String sign = points ? "." : language.equals("nl") || language.equals("sv") || language.equals("lt") ? "-" : "/";
            boolean first = east || language.equals("hu") || language.equals("sv") || language.equals("lt");
            if (points && d > 0) {
                month = "MM";
                day = "dd";
            }
            date = first ? join(sign, year, month, day) : american ? join(sign, month, day, year) : join(sign, day, month, year);
        } else if (east) {
            date = join(" ", year, month, day);
        } else if (american) {
            date = join(d > 0 ? ", " : " ", join(" ", month, day), year);
        } else {
            date = join(" ", language.equals("de") && d > 0 ? day + "." : day, month, year);
        }
        if (e > 0) date = date.isEmpty() ? week : week + (d > 0 && m == 0 ? " " : ", ") + date;
        String time = "";
        int hours = count(skeleton, "HkhKj"), minutes = count(skeleton, "m"), seconds = count(skeleton, "s");
        if (hours > 0) {
            boolean twelve = count(skeleton, "hK") > 0 || count(skeleton, "j") > 0 && !is24HourLocale(locale);
            time = times(twelve ? 'h' : 'H', twelve ? Math.min(2, hours) : 2);
            if (minutes > 0) time += ":mm";
            if (seconds > 0) time += ":ss";
            if (twelve) time += " a";
        } else if (minutes > 0) {
            time = seconds > 0 ? "mm:ss" : times('m', minutes);
        } else if (seconds > 0) {
            time = times('s', seconds);
        }
        if (count(skeleton, "zZvV") > 0) time += " z";
        return join(", ", date, time);
    }

    private static String join(String sign, String... parts) {
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (out.length() > 0) out.append(sign);
            out.append(part);
        }
        return out.toString();
    }

    public static java.text.DateFormat getTimeFormat(Context context) { return new SimpleDateFormat(getTimeFormatString(context), locale(context)); }
    public static String getTimeFormatString(Context context) { return is24HourFormat(context) ? "HH:mm" : "h:mm a"; }
    public static String getTimeFormatString(Context context, int user) { return getTimeFormatString(context); }
    private static java.text.DateFormat of(Context context, String skeleton) { return new SimpleDateFormat(getBestDateTimePattern(locale(context), skeleton), locale(context)); }
    public static java.text.DateFormat getDateFormat(Context context) { return of(context, "yMd"); }
    public static java.text.DateFormat getLongDateFormat(Context context) { return of(context, "yMMMMd"); }
    public static java.text.DateFormat getMediumDateFormat(Context context) { return of(context, "yMMMd"); }
    public static char[] getDateFormatOrder(Context context) { return getDateFormatOrder(getBestDateTimePattern(locale(context), "yMd")); }

    public static char[] getDateFormatOrder(String pattern) {
        char[] out = new char[3];
        int n = 0;
        for (int i = 0; i < pattern.length() && n < 3; i++) {
            char c = pattern.charAt(i);
            char is = c == 'd' ? 'd' : c == 'M' || c == 'L' ? 'M' : c == 'y' ? 'y' : 0;
            if (is != 0 && is != out[0] && is != out[1]) out[n++] = is;
        }
        return out;
    }

    public static CharSequence format(CharSequence pattern, long time) { return format(pattern, new Date(time)); }

    public static CharSequence format(CharSequence pattern, Date date) {
        Calendar calendar = new GregorianCalendar();
        calendar.setTime(date);
        return format(pattern, calendar);
    }

    public static boolean hasSeconds(CharSequence pattern) { return hasDesignator(pattern, SECONDS); }

    public static boolean hasDesignator(CharSequence pattern, char letter) {
        boolean quoted = false;
        for (int i = 0; pattern != null && i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == QUOTE) quoted = !quoted;
            else if (!quoted && c == letter) return true;
        }
        return false;
    }

    private static String number(int value, int width) {
        StringBuilder out = new StringBuilder().append(value);
        while (out.length() < width) out.insert(0, '0');
        return out.toString();
    }

    /** Styles in the pattern stay around what is put there. */
    public static CharSequence format(CharSequence pattern, Calendar calendar) {
        SpannableStringBuilder out = new SpannableStringBuilder(pattern);
        DateFormatSymbols names = DateFormatSymbols.getInstance(Locale.getDefault());
        int length = pattern.length();
        for (int i = 0, n; i < length; i += n) {
            n = 1;
            char c = out.charAt(i);
            if (c == QUOTE) {
                n = quoted(out, i);
                length = out.length();
                continue;
            }
            while (i + n < length && out.charAt(i + n) == c) n++;
            String is;
            switch (c) {
                case 'A': case 'a': is = names.getAmPmStrings()[calendar.get(Calendar.AM_PM)]; break;
                case 'd': is = number(calendar.get(Calendar.DATE), n); break;
                case 'E': case 'c': is = (n >= 4 ? names.getWeekdays() : names.getShortWeekdays())[calendar.get(Calendar.DAY_OF_WEEK)]; break;
                case 'K': case 'h': {
                    int hour = calendar.get(Calendar.HOUR);
                    is = number(c == 'h' && hour == 0 ? 12 : hour, n);
                    break;
                }
                case 'H': case 'k': {
                    int hour = calendar.get(Calendar.HOUR_OF_DAY);
                    is = number(c == 'k' && hour == 0 ? 24 : hour, n);
                    break;
                }
                case 'L': case 'M': {
                    int month = calendar.get(Calendar.MONTH);
                    is = n >= 4 ? names.getMonths()[month] : n == 3 ? names.getShortMonths()[month] : number(month + 1, n);
                    break;
                }
                case 'm': is = number(calendar.get(Calendar.MINUTE), n); break;
                case 's': is = number(calendar.get(Calendar.SECOND), n); break;
                case 'y': is = n == 2 ? number(calendar.get(Calendar.YEAR) % 100, 2) : number(calendar.get(Calendar.YEAR), n); break;
                case 'z': {
                    TimeZone zone = calendar.getTimeZone();
                    int offset = (calendar.get(Calendar.DST_OFFSET) + calendar.get(Calendar.ZONE_OFFSET)) / 60000, all = Math.abs(offset);
                    is = n < 2 ? (offset < 0 ? "-" : "+") + number(all / 60, 2) + number(all % 60, 2) : zone.getDisplayName(calendar.get(Calendar.DST_OFFSET) != 0, TimeZone.SHORT);
                    break;
                }
                default: continue;
            }
            out.replace(i, i + n, is);
            n = is.length();
            length = out.length();
        }
        return pattern instanceof Spanned ? new SpannedString(out) : out.toString();
    }

    /** Takes the quotes away, and says how long what was in them is. */
    private static int quoted(SpannableStringBuilder out, int at) {
        if (at + 1 < out.length() && out.charAt(at + 1) == QUOTE) {
            out.delete(at, at + 1);
            return 1;
        }
        out.delete(at, at + 1);
        int count = 0;
        while (at + count < out.length()) {
            if (out.charAt(at + count) != QUOTE) {
                count++;
            } else if (at + count + 1 < out.length() && out.charAt(at + count + 1) == QUOTE) {
                out.delete(at + count, at + count + 1);
                count++;
            } else {
                out.delete(at + count, at + count + 1);
                break;
            }
        }
        return count;
    }

    public static int appendQuotedText(SpannableStringBuilder text, int at) { return quoted(text, at); }
}
