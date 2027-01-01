// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class SimpleDateFormat extends DateFormat {
    private static final String LETTERS = "GyMdkHmsSEDFwWahKzZXLcuY";

    private String pattern;
    private final Locale locale;
    private DateFormatSymbols names;

    public SimpleDateFormat() {
        this("M/d/yy, h:mm a");
    }

    public SimpleDateFormat(String pattern) {
        this(pattern, Locale.getDefault());
    }

    public SimpleDateFormat(String pattern, DateFormatSymbols names) {
        this(pattern);
        this.names = names;
    }

    public SimpleDateFormat(String pattern, Locale locale) {
        this.locale = locale;
        names = DateFormatSymbols.getInstance(locale);
        calendar = Calendar.getInstance(locale);
        applyPattern(pattern);
    }

    public void applyPattern(String pattern) {
        boolean quoted = false;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '\'') quoted = !quoted;
            else if (!quoted && Character.isLetter(c) && c < 128 && LETTERS.indexOf(c) < 0) {
                throw new IllegalArgumentException("Illegal pattern character '" + c + "'");
            }
        }
        this.pattern = pattern;
    }

    public String toPattern() { return pattern; }
    public String toLocalizedPattern() { return pattern; }
    public DateFormatSymbols getDateFormatSymbols() { return names; }
    public void setDateFormatSymbols(DateFormatSymbols names) { this.names = names; }
    public int hashCode() { return pattern.hashCode(); }

    public boolean equals(Object other) {
        return other instanceof SimpleDateFormat && ((SimpleDateFormat) other).pattern.equals(pattern);
    }

    /** The end of a piece of the pattern: text in quotes, a run of one letter, or one other sign. */
    private int end(int i) {
        char c = pattern.charAt(i++);
        if (c == '\'') {
            if (i < pattern.length() && pattern.charAt(i) == '\'') return i + 1;
            while (i < pattern.length()) {
                if (pattern.charAt(i++) != '\'') continue;
                if (i >= pattern.length() || pattern.charAt(i) != '\'') return i;
                i++;
            }
        } else if (Character.isLetter(c)) {
            while (i < pattern.length() && pattern.charAt(i) == c) i++;
        }
        return i;
    }

    private static String plain(String piece) {
        if (!piece.startsWith("'")) return piece;
        if (piece.equals("''")) return "'";
        int end = piece.length() > 1 && piece.endsWith("'") ? piece.length() - 1 : piece.length();
        return piece.substring(1, end).replace("''", "'");
    }

    private static void number(StringBuffer out, int value, int digits) {
        String text = String.valueOf(value);
        for (int i = text.length(); i < digits; i++) out.append('0');
        out.append(text);
    }

    public StringBuffer format(Date date, StringBuffer out, FieldPosition place) {
        calendar.setTimeInMillis(date.getTime());
        for (int i = 0, end; i < pattern.length(); i = end) {
            end = end(i);
            char c = pattern.charAt(i);
            if (Character.isLetter(c)) field(out, c, end - i);
            else out.append(plain(pattern.substring(i, end)));
        }
        return out;
    }

    private void field(StringBuffer out, char c, int count) {
        switch (c) {
            case 'G': out.append(names.getEras()[calendar.get(Calendar.ERA)]); break;
            case 'y': case 'Y': {
                int year = calendar.get(Calendar.YEAR);
                number(out, count == 2 ? year % 100 : year, count);
                break;
            }
            case 'M': case 'L': {
                int month = calendar.get(Calendar.MONTH);
                if (count == 5) out.append(names.getMonths()[month].charAt(0));
                else if (count >= 3) out.append((count == 3 ? names.getShortMonths() : names.getMonths())[month]);
                else number(out, month + 1, count);
                break;
            }
            case 'E': case 'c': {
                int day = calendar.get(Calendar.DAY_OF_WEEK);
                if (count == 5) out.append(names.getWeekdays()[day].charAt(0));
                else out.append((count <= 3 ? names.getShortWeekdays() : names.getWeekdays())[day]);
                break;
            }
            case 'a': out.append(names.getAmPmStrings()[calendar.get(Calendar.AM_PM)]); break;
            case 'd': number(out, calendar.get(Calendar.DATE), count); break;
            case 'D': number(out, calendar.get(Calendar.DAY_OF_YEAR), count); break;
            case 'F': number(out, calendar.get(Calendar.DAY_OF_WEEK_IN_MONTH), count); break;
            case 'w': number(out, calendar.get(Calendar.WEEK_OF_YEAR), count); break;
            case 'W': number(out, calendar.get(Calendar.WEEK_OF_MONTH), count); break;
            case 'u': number(out, (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1, count); break;
            case 'H': number(out, calendar.get(Calendar.HOUR_OF_DAY), count); break;
            case 'k': number(out, (calendar.get(Calendar.HOUR_OF_DAY) + 23) % 24 + 1, count); break;
            case 'K': number(out, calendar.get(Calendar.HOUR), count); break;
            case 'h': number(out, (calendar.get(Calendar.HOUR) + 11) % 12 + 1, count); break;
            case 'm': number(out, calendar.get(Calendar.MINUTE), count); break;
            case 's': number(out, calendar.get(Calendar.SECOND), count); break;
            case 'S': {
                // The digits after the point, and not a number of milliseconds.
                String digits = String.valueOf(1000 + calendar.get(Calendar.MILLISECOND)).substring(1) + "000000";
                out.append(digits, 0, Math.min(count, digits.length()));
                break;
            }
            case 'z': out.append(calendar.getTimeZone().getID()); break;
            case 'Z': case 'X': {
                int minutes = calendar.getTimeZone().getOffset(calendar.getTimeInMillis()) / 60000;
                if (c == 'X' && minutes == 0) {
                    out.append('Z');
                    break;
                }
                out.append(minutes < 0 ? '-' : '+');
                number(out, Math.abs(minutes) / 60, 2);
                if (c == 'X' && count == 1 && minutes % 60 == 0) break;
                if (c == 'X' && count == 3 || c == 'Z' && count == 5) out.append(':');
                number(out, Math.abs(minutes) % 60, 2);
                break;
            }
        }
    }

    public Date parse(String text, ParsePosition place) {
        Calendar out = (Calendar) calendar.clone();
        out.clear();
        int at = place.index;
        for (int i = 0, end; i < pattern.length(); i = end) {
            end = end(i);
            char c = pattern.charAt(i);
            if (Character.isLetter(c)) {
                boolean next = end < pattern.length() && Character.isLetter(pattern.charAt(end));
                at = field(out, text, at, c, end - i, next);
            } else {
                String piece = plain(pattern.substring(i, end));
                if (piece.trim().isEmpty()) {
                    while (at >= 0 && at < text.length() && Character.isWhitespace(text.charAt(at))) at++;
                } else {
                    at = text.startsWith(piece, at) ? at + piece.length() : -1;
                }
            }
            if (at < 0) {
                place.error = place.index;
                return null;
            }
        }
        Date date;
        try {
            date = out.getTime();
        } catch (IllegalArgumentException e) {
            place.error = place.index;
            return null;
        }
        place.index = at;
        return date;
    }

    private static int name(Calendar out, String text, int at, int field, String[]... all) {
        for (String[] names : all) {
            for (int i = 0; i < names.length; i++) {
                if (names[i].isEmpty() || !text.regionMatches(true, at, names[i], 0, names[i].length())) continue;
                out.set(field, i);
                return at + names[i].length();
            }
        }
        return -1;
    }

    private int field(Calendar out, String text, int at, char c, int count, boolean next) {
        while (at < text.length() && text.charAt(at) == ' ') at++;
        switch (c) {
            case 'G': return name(out, text, at, Calendar.ERA, names.getEras());
            case 'a': return name(out, text, at, Calendar.AM_PM, names.getAmPmStrings());
            case 'E': case 'c': return name(out, text, at, Calendar.DAY_OF_WEEK, names.getWeekdays(), names.getShortWeekdays());
            case 'M': case 'L':
                if (count >= 3) return name(out, text, at, Calendar.MONTH, names.getMonths(), names.getShortMonths());
                break;
            case 'z': case 'Z': case 'X': return zone(out, text, at);
        }
        int end = at;
        if (end < text.length() && text.charAt(end) == '-' && c == 'y') end++;
        int most = next ? at + count : text.length();
        while (end < text.length() && end < most && Character.isDigit(text.charAt(end))) end++;
        if (end == at || end - at > 9) return -1;
        int value = Integer.parseInt(text.substring(at, end));
        switch (c) {
            case 'y': case 'Y':
                if (count <= 2 && end - at == 2) {
                    int now = Calendar.getInstance().get(Calendar.YEAR);
                    value += (now + 20) / 100 * 100;
                    if (value > now + 20) value -= 100;
                }
                out.set(Calendar.YEAR, value);
                break;
            case 'M': case 'L': out.set(Calendar.MONTH, value - 1); break;
            case 'd': out.set(Calendar.DATE, value); break;
            case 'D': out.set(Calendar.DAY_OF_YEAR, value); break;
            case 'F': out.set(Calendar.DAY_OF_WEEK_IN_MONTH, value); break;
            case 'w': out.set(Calendar.WEEK_OF_YEAR, value); break;
            case 'W': out.set(Calendar.WEEK_OF_MONTH, value); break;
            case 'u': out.set(Calendar.DAY_OF_WEEK, value % 7 + 1); break;
            case 'H': out.set(Calendar.HOUR_OF_DAY, value); break;
            case 'k': out.set(Calendar.HOUR_OF_DAY, value % 24); break;
            case 'K': out.set(Calendar.HOUR, value); break;
            case 'h': out.set(Calendar.HOUR, value % 12); break;
            case 'm': out.set(Calendar.MINUTE, value); break;
            case 's': out.set(Calendar.SECOND, value); break;
            case 'S': out.set(Calendar.MILLISECOND, (int) (value * 1000L / (long) Math.pow(10, end - at))); break;
        }
        return end;
    }

    private static int zone(Calendar out, String text, int at) {
        int start = at;
        if (text.startsWith("GMT", at) || text.startsWith("UTC", at)) at += 3;
        else if (text.startsWith("Z", at)) at++;
        boolean named = at > start;
        int millis = 0;
        if (at < text.length() && (text.charAt(at) == '+' || text.charAt(at) == '-')) {
            int end = at + 1;
            while (end < text.length() && (Character.isDigit(text.charAt(end)) || text.charAt(end) == ':')) end++;
            String digits = text.substring(at + 1, end).replace(":", "");
            if (digits.isEmpty() || digits.length() > 4) return -1;
            int value = Integer.parseInt(digits);
            millis = (digits.length() > 2 ? value / 100 * 60 + value % 100 : value * 60) * 60000;
            if (text.charAt(at) == '-') millis = -millis;
            at = end;
        } else if (!named) {
            return -1;
        }
        out.set(Calendar.ZONE_OFFSET, millis);
        out.set(Calendar.DST_OFFSET, 0);
        return at;
    }

    public void set2DigitYearStart(Date date) {}
}
