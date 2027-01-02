// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.format;

import static java.time.temporal.ChronoField.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.chrono.*;
import java.time.format.DateTimeFormatter.Printing;
import java.time.format.DateTimeFormatter.Reading;
import java.time.temporal.*;
import java.time.zone.ZoneRules;
import java.util.*;

public final class DateTimeFormatterBuilder {
    private final List<Part> parts = new ArrayList<>();
    private final DateTimeFormatterBuilder outer;
    private final boolean optional;
    /** Where new parts go. Within an optional section that is another builder. */
    private DateTimeFormatterBuilder now = this;
    private int pad, number = -1;
    private char padding;

    public DateTimeFormatterBuilder() { this(null, false); }

    private DateTimeFormatterBuilder(DateTimeFormatterBuilder outer, boolean optional) {
        this.outer = outer;
        this.optional = optional;
    }

    private DateTimeFormatterBuilder add(Part part) {
        place(part);
        now.number = -1;
        return this;
    }

    private int place(Part part) {
        Objects.requireNonNull(part);
        if (now.pad > 0) {
            part = new Pad(part, now.pad, now.padding);
            now.pad = 0;
        }
        now.parts.add(part);
        return now.parts.size() - 1;
    }

    /** Numbers that follow each other leave digits for those with a fixed width. */
    private DateTimeFormatterBuilder value(Value part) {
        if (now.number < 0) {
            now.number = place(part);
            return this;
        }
        int at = now.number;
        Value first = (Value) now.parts.get(at);
        if (part.min == part.max && part.sign == SignStyle.NOT_NEGATIVE) {
            first = first.after(first.after < 0 ? part.max : first.after + part.max);
            place(part.after(-1));
            now.number = at;
        } else {
            first = first.after(-1);
            now.number = place(part);
        }
        now.parts.set(at, first);
        return this;
    }

    public DateTimeFormatterBuilder parseCaseSensitive() { return add(new Setting(0, "ParseCaseSensitive(true)")); }
    public DateTimeFormatterBuilder parseCaseInsensitive() { return add(new Setting(1, "ParseCaseSensitive(false)")); }
    public DateTimeFormatterBuilder parseStrict() { return add(new Setting(2, "ParseStrict(true)")); }
    public DateTimeFormatterBuilder parseLenient() { return add(new Setting(3, "ParseStrict(false)")); }

    public DateTimeFormatterBuilder parseDefaulting(TemporalField field, long value) {
        return add(new Part() {
            boolean print(Printing p, StringBuilder out) { return true; }

            int read(Reading r, CharSequence text, int at) {
                if (!r.found.fields.containsKey(field)) r.put(field, value, at, at);
                return at;
            }
        });
    }

    public DateTimeFormatterBuilder appendValue(TemporalField field) { return value(new Value(Objects.requireNonNull(field, "field"), 1, 19, SignStyle.NORMAL, 0)); }

    public DateTimeFormatterBuilder appendValue(TemporalField field, int width) {
        if (width < 1 || width > 19) throw new IllegalArgumentException("The width must be from 1 to 19 inclusive but was " + width);
        return value(new Value(field, width, width, SignStyle.NOT_NEGATIVE, 0));
    }

    public DateTimeFormatterBuilder appendValue(TemporalField field, int min, int max, SignStyle sign) {
        if (min == max && sign == SignStyle.NOT_NEGATIVE) return appendValue(field, max);
        if (min < 1 || min > 19) throw new IllegalArgumentException("The minimum width must be from 1 to 19 inclusive but was " + min);
        if (max < 1 || max > 19) throw new IllegalArgumentException("The maximum width must be from 1 to 19 inclusive but was " + max);
        if (max < min) throw new IllegalArgumentException("The maximum width must exceed or equal the minimum width but " + max + " < " + min);
        return value(new Value(field, min, max, sign, 0));
    }

    public DateTimeFormatterBuilder appendValueReduced(TemporalField field, int width, int max, int base) { return value(new Reduced(field, width, max, base, 0)); }
    public DateTimeFormatterBuilder appendValueReduced(TemporalField field, int width, int max, ChronoLocalDate base) { return appendValueReduced(field, width, max, base.get(field)); }
    public DateTimeFormatterBuilder appendFraction(TemporalField field, int min, int max, boolean point) {
        Fraction part = new Fraction(field, min, max, point);
        if (point || min != max || now.number < 0) return add(part);
        // Its digits belong to it, as with other numbers of a fixed width.
        int at = now.number;
        Value first = (Value) now.parts.get(at);
        now.parts.set(at, first.after(first.after < 0 ? max : first.after + max));
        place(part);
        now.number = at;
        return this;
    }
    public DateTimeFormatterBuilder appendText(TemporalField field) { return appendText(field, TextStyle.FULL); }
    public DateTimeFormatterBuilder appendText(TemporalField field, TextStyle style) { return add(new Name(field, style, null)); }
    public DateTimeFormatterBuilder appendText(TemporalField field, Map<Long, String> names) { return add(new Name(field, TextStyle.FULL, new LinkedHashMap<>(names))); }
    public DateTimeFormatterBuilder appendInstant() { return add(new Moment(-2)); }

    public DateTimeFormatterBuilder appendInstant(int digits) {
        if (digits < -1 || digits > 9) throw new IllegalArgumentException("The fractional digits must be from -1 to 9 inclusive but was " + digits);
        return add(new Moment(digits));
    }

    public DateTimeFormatterBuilder appendOffsetId() { return add(new Offset("+HH:MM:ss", "Z")); }
    public DateTimeFormatterBuilder appendOffset(String pattern, String zero) { return add(new Offset(pattern, zero)); }

    public DateTimeFormatterBuilder appendLocalizedOffset(TextStyle style) {
        if (style != TextStyle.FULL && style != TextStyle.SHORT) throw new IllegalArgumentException("Style must be either full or short");
        return add(new Ahead(style));
    }

    public DateTimeFormatterBuilder appendZoneId() { return add(new Zone(TemporalQueries.zoneId(), "ZoneId()")); }
    public DateTimeFormatterBuilder appendZoneRegionId() { return add(new Zone(t -> { ZoneId zone = t.query(TemporalQueries.zoneId()); return zone instanceof ZoneOffset ? null : zone; }, "ZoneRegionId()")); }
    public DateTimeFormatterBuilder appendZoneOrOffsetId() { return add(new Zone(TemporalQueries.zone(), "ZoneOrOffsetId()")); }
    public DateTimeFormatterBuilder appendZoneText(TextStyle style) { return add(new ZoneName(style, "ZoneText(" + style + ")")); }
    public DateTimeFormatterBuilder appendZoneText(TextStyle style, Set<ZoneId> preferred) { return appendZoneText(style); }
    public DateTimeFormatterBuilder appendGenericZoneText(TextStyle style) { return add(new ZoneName(style, "ZoneText(" + style + ")")); }
    public DateTimeFormatterBuilder appendGenericZoneText(TextStyle style, Set<ZoneId> preferred) { return appendGenericZoneText(style); }
    public DateTimeFormatterBuilder appendChronologyId() { return appendLiteral("ISO"); }
    public DateTimeFormatterBuilder appendChronologyText(TextStyle style) { return appendLiteral("ISO"); }
    public DateTimeFormatterBuilder appendDayPeriodText(TextStyle style) { return add(new TimeOfDay(style)); }

    public DateTimeFormatterBuilder appendLocalized(FormatStyle date, FormatStyle time) {
        if (date == null && time == null) throw new IllegalArgumentException("Either the date or time style must be non-null");
        return add(new Local(date, time, null));
    }

    public DateTimeFormatterBuilder appendLocalized(String wanted) { return add(new Local(null, null, wanted)); }
    public DateTimeFormatterBuilder appendLiteral(char literal) { return add(new Literal(String.valueOf(literal))); }
    public DateTimeFormatterBuilder appendLiteral(String literal) { return literal.isEmpty() ? this : add(new Literal(literal)); }
    public DateTimeFormatterBuilder append(DateTimeFormatter formatter) { return add(new All(formatter.parts.all, false)); }
    public DateTimeFormatterBuilder appendOptional(DateTimeFormatter formatter) { return add(new All(formatter.parts.all, true)); }
    public DateTimeFormatterBuilder padNext(int width) { return padNext(width, ' '); }

    public DateTimeFormatterBuilder padNext(int width, char with) {
        if (width < 1) throw new IllegalArgumentException("The pad width must be at least one but was " + width);
        now.pad = width;
        now.padding = with;
        now.number = -1;
        return this;
    }

    public DateTimeFormatterBuilder optionalStart() {
        now.number = -1;
        now = new DateTimeFormatterBuilder(now, true);
        return this;
    }

    public DateTimeFormatterBuilder optionalEnd() {
        if (now.outer == null) throw new IllegalStateException("Cannot call optionalEnd() as there was no previous call to optionalStart()");
        All inner = new All(now.parts.toArray(new Part[0]), now.optional);
        boolean some = !now.parts.isEmpty();
        now = now.outer;
        return some ? add(inner) : this;
    }

    public DateTimeFormatter toFormatter() { return toFormatter(Locale.getDefault()); }
    public DateTimeFormatter toFormatter(Locale locale) { return formatter(locale, ResolverStyle.SMART, null); }
    DateTimeFormatter toFormatter(ResolverStyle style, Chronology chrono) { return formatter(Locale.getDefault(), style, chrono); }

    private DateTimeFormatter formatter(Locale locale, ResolverStyle style, Chronology chrono) {
        while (now.outer != null) optionalEnd();
        return new DateTimeFormatter(new All(parts.toArray(new Part[0]), false), locale, DecimalStyle.STANDARD, style, null, chrono, null);
    }

    public static String getLocalizedDateTimePattern(FormatStyle date, FormatStyle time, Chronology chrono, Locale locale) {
        if (date == null && time == null) throw new IllegalArgumentException("Either dateStyle or timeStyle must be non-null");
        String day = date == null ? "" : new String[] {"EEEE, MMMM d, y", "MMMM d, y", "MMM d, y", "M/d/yy"}[date.ordinal()];
        String clock = time == null ? "" : new String[] {"h:mm:ss a zzzz", "h:mm:ss a z", "h:mm:ss a", "h:mm a"}[time.ordinal()];
        return day + (date == null || time == null ? "" : date.ordinal() < 2 ? " 'at' " : ", ") + clock;
    }

    public static String getLocalizedDateTimePattern(String wanted, Chronology chrono, Locale locale) { return android.text.format.DateFormat.getBestDateTimePattern(locale, wanted); }

    private static final String LETTERS = "GuyDMLdQqEecFahKkHmsSAnNYwWVvzOXxZgB";

    private static TemporalField field(char c) {
        switch (c) {
            case 'G': return ERA;
            case 'y': return YEAR_OF_ERA;
            case 'u': return YEAR;
            case 'Q': case 'q': return IsoFields.QUARTER_OF_YEAR;
            case 'M': case 'L': return MONTH_OF_YEAR;
            case 'D': return DAY_OF_YEAR;
            case 'd': return DAY_OF_MONTH;
            case 'F': return ALIGNED_WEEK_OF_MONTH;
            case 'E': case 'e': case 'c': return DAY_OF_WEEK;
            case 'a': return AMPM_OF_DAY;
            case 'H': return HOUR_OF_DAY;
            case 'k': return CLOCK_HOUR_OF_DAY;
            case 'K': return HOUR_OF_AMPM;
            case 'h': return CLOCK_HOUR_OF_AMPM;
            case 'm': return MINUTE_OF_HOUR;
            case 's': return SECOND_OF_MINUTE;
            case 'S': case 'n': return NANO_OF_SECOND;
            case 'A': return MILLI_OF_DAY;
            case 'N': return NANO_OF_DAY;
            case 'g': return JulianFields.MODIFIED_JULIAN_DAY;
            default: return null;
        }
    }

    public DateTimeFormatterBuilder appendPattern(String pattern) {
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z') {
                int from = i++;
                while (i < pattern.length() && pattern.charAt(i) == c) i++;
                int count = i - from;
                if (c == 'p') {
                    int wide = count;
                    count = 0;
                    if (i < pattern.length() && Character.isLetter(pattern.charAt(i))) {
                        c = pattern.charAt(i);
                        from = i++;
                        while (i < pattern.length() && pattern.charAt(i) == c) i++;
                        count = i - from;
                    }
                    if (count == 0) throw new IllegalArgumentException("Pad letter 'p' must be followed by valid pad pattern: " + pattern);
                    padNext(wide);
                }
                if (LETTERS.indexOf(c) < 0) throw new IllegalArgumentException("Unknown pattern letter: " + c);
                letter(c, count);
                i--;
            } else if (c == '\'') {
                int from = i++;
                for (; i < pattern.length(); i++) {
                    if (pattern.charAt(i) != '\'') continue;
                    if (i + 1 < pattern.length() && pattern.charAt(i + 1) == '\'') i++;
                    else break;
                }
                if (i >= pattern.length()) throw new IllegalArgumentException("Pattern ends with an incomplete string literal: " + pattern);
                String text = pattern.substring(from + 1, i);
                appendLiteral(text.isEmpty() ? "'" : text.replace("''", "'"));
            } else if (c == '[') {
                optionalStart();
            } else if (c == ']') {
                if (now.outer == null) throw new IllegalArgumentException("Pattern invalid as it contains ] without previous [");
                optionalEnd();
            } else if (c == '{' || c == '}' || c == '#') {
                throw new IllegalArgumentException("Pattern includes reserved character: '" + c + "'");
            } else {
                appendLiteral(c);
            }
        }
        return this;
    }

    private static IllegalArgumentException many(char c) { return new IllegalArgumentException("Too many pattern letters: " + c); }

    private void letter(char c, int count) {
        TemporalField field = field(c);
        switch (c) {
            case 'u': case 'y':
                if (count == 2) value(new Reduced(field, 2, 2, 2000, 0));
                else if (count < 4) appendValue(field, count, 19, SignStyle.NORMAL);
                else appendValue(field, count, 19, SignStyle.EXCEEDS_PAD);
                return;
            case 'M': case 'L': case 'Q': case 'q': case 'E': case 'e': case 'c': {
                boolean week = c == 'e' || c == 'c';
                if (count > 5) throw many(c);
                if (count <= 2 && c != 'E') {
                    if (c == 'c' && count == 2) throw new IllegalArgumentException("Invalid pattern \"cc\"");
                    if (week) add(new Weekly(c, count));
                    else if (count == 1) appendValue(field);
                    else appendValue(field, 2);
                    return;
                }
                TextStyle style = count == 4 ? TextStyle.FULL : count == 5 ? TextStyle.NARROW : TextStyle.SHORT;
                appendText(field, c == 'L' || c == 'q' || c == 'c' ? style.asStandalone() : style);
                return;
            }
            case 'a':
                if (count > 1) throw many(c);
                appendText(field, TextStyle.SHORT);
                return;
            case 'G':
                if (count > 5) throw many(c);
                appendText(field, count == 4 ? TextStyle.FULL : count == 5 ? TextStyle.NARROW : TextStyle.SHORT);
                return;
            case 'S': appendFraction(field, count, count, false); return;
            case 'F':
                if (count > 1) throw many(c);
                appendValue(field);
                return;
            case 'D':
                if (count > 3) throw many(c);
                if (count == 1) appendValue(field);
                else appendValue(field, count, 3, SignStyle.NOT_NEGATIVE);
                return;
            case 'A': case 'n': case 'N': appendValue(field, count, 19, SignStyle.NOT_NEGATIVE); return;
            case 'g': appendValue(field, count, 19, SignStyle.NORMAL); return;
            case 'B':
                if (count != 1 && count != 4 && count != 5) throw new IllegalArgumentException("Wrong number of pattern letters: " + c);
                appendDayPeriodText(count == 1 ? TextStyle.SHORT : count == 4 ? TextStyle.FULL : TextStyle.NARROW);
                return;
            case 'V':
                if (count != 2) throw new IllegalArgumentException("Pattern letter count must be 2: " + c);
                appendZoneId();
                return;
            case 'v':
                if (count != 1 && count != 4) throw new IllegalArgumentException("Wrong number of pattern letters: " + c);
                appendGenericZoneText(count == 1 ? TextStyle.SHORT : TextStyle.FULL);
                return;
            case 'z':
                if (count > 4) throw many(c);
                appendZoneText(count == 4 ? TextStyle.FULL : TextStyle.SHORT);
                return;
            case 'O':
                if (count != 1 && count != 4) throw new IllegalArgumentException("Pattern letter count must be 1 or 4: " + c);
                appendLocalizedOffset(count == 1 ? TextStyle.SHORT : TextStyle.FULL);
                return;
            case 'X': case 'x':
                if (count > 5) throw many(c);
                appendOffset(new String[] {"+HHmm", "+HHMM", "+HH:MM", "+HHMMss", "+HH:MM:ss"}[count - 1], c == 'X' ? "Z" : count == 1 ? "+00" : count % 2 == 0 ? "+0000" : "+00:00");
                return;
            case 'Z':
                if (count > 5) throw many(c);
                if (count == 4) appendLocalizedOffset(TextStyle.FULL);
                else if (count == 5) appendOffset("+HH:MM:ss", "Z");
                else appendOffset("+HHMM", "+0000");
                return;
            case 'W':
                if (count > 1) throw many(c);
                add(new Weekly(c, count));
                return;
            case 'w':
                if (count > 2) throw many(c);
                add(new Weekly(c, count));
                return;
            case 'Y': add(new Weekly(c, count)); return;
            default:
                if (count > 2) throw many(c);
                if (count == 1) appendValue(field);
                else appendValue(field, 2);
        }
    }

    /** One piece of a text. `read` gives the place behind it, or the place of a mistake with all its bits turned. */
    abstract static class Part {
        abstract boolean print(Printing p, StringBuilder out);
        abstract int read(Reading r, CharSequence text, int at);
        public String toString() { return ""; }
    }

    static final class All extends Part {
        final Part[] all;
        private final boolean optional;

        All(Part[] all, boolean optional) {
            this.all = all;
            this.optional = optional;
        }

        boolean print(Printing p, StringBuilder out) {
            int size = out.length();
            if (optional) p.optional++;
            try {
                for (Part part : all) {
                    if (!part.print(p, out)) {
                        out.setLength(size);
                        return true;
                    }
                }
            } finally {
                if (optional) p.optional--;
            }
            return true;
        }

        int read(Reading r, CharSequence text, int at) {
            DateTimeFormatter.Parsed before = optional ? r.found.copy() : null;
            boolean exact = r.exact, strict = r.strict;
            int next = at;
            for (Part part : all) {
                next = part.read(r, text, next);
                if (next >= 0) continue;
                if (!optional) return next;
                r.found = before;
                r.exact = exact;
                r.strict = strict;
                return at;
            }
            return next;
        }

        public String toString() {
            StringBuilder out = new StringBuilder(optional ? "[" : "(");
            for (Part part : all) out.append(part);
            return out.append(optional ? "]" : ")").toString();
        }
    }

    private static final class Setting extends Part {
        private final int what;
        private final String text;

        Setting(int what, String text) {
            this.what = what;
            this.text = text;
        }

        boolean print(Printing p, StringBuilder out) { return true; }

        int read(Reading r, CharSequence text, int at) {
            if (what < 2) r.exact = what == 0;
            else r.strict = what == 2;
            return at;
        }

        public String toString() { return text; }
    }

    private static final class Literal extends Part {
        private final String literal;

        Literal(String literal) { this.literal = literal; }

        boolean print(Printing p, StringBuilder out) {
            out.append(literal);
            return true;
        }

        int read(Reading r, CharSequence text, int at) { return r.same(text, at, literal) ? at + literal.length() : ~at; }
        public String toString() { return literal.equals("'") ? "''" : "'" + literal.replace("'", "''") + "'"; }
    }

    private static final class Pad extends Part {
        private final Part part;
        private final int wide;
        private final char with;

        Pad(Part part, int wide, char with) {
            this.part = part;
            this.wide = wide;
            this.with = with;
        }

        boolean print(Printing p, StringBuilder out) {
            int from = out.length();
            if (!part.print(p, out)) return false;
            int size = out.length() - from;
            if (size > wide) throw new DateTimeException("Cannot print as output of " + size + " characters exceeds pad width of " + wide);
            for (; size < wide; size++) out.insert(from, with);
            return true;
        }

        int read(Reading r, CharSequence text, int at) {
            if (at == text.length()) return ~at;
            int end = at + wide;
            if (end > text.length()) {
                if (r.strict) return ~at;
                end = text.length();
            }
            int from = at;
            while (from < end && r.same(text.charAt(from), with)) from++;
            int next = part.read(r, text.subSequence(0, end), from);
            return next != end && r.strict ? ~(at + from) : next;
        }

        public String toString() { return "Pad(" + part + "," + wide + (with == ' ' ? ")" : ",'" + with + "')"); }
    }

    private static class Value extends Part {
        final TemporalField field;
        final int min, max;
        final SignStyle sign;
        /** So many digits belong to what follows. -1 for a number that leaves its width to none. */
        final int after;

        Value(TemporalField field, int min, int max, SignStyle sign, int after) {
            this.field = field;
            this.min = min;
            this.max = max;
            this.sign = sign;
            this.after = after;
        }

        Value after(int count) { return new Value(field, min, max, sign, count); }
        long shown(long value) { return value; }
        boolean fixed(Reading r) { return after == -1 || after > 0 && min == max && sign == SignStyle.NOT_NEGATIVE; }
        int put(Reading r, long value, int from, int to) { return r.put(field, value, from, to); }

        boolean print(Printing p, StringBuilder out) {
            Long asked = p.value(field);
            if (asked == null) return false;
            long value = shown(asked);
            String text = value == Long.MIN_VALUE ? "9223372036854775808" : Long.toString(Math.abs(value));
            if (text.length() > max) throw new DateTimeException("Field " + field + " cannot be printed as the value " + value + " exceeds the maximum print width of " + max);
            if (value >= 0) {
                if (sign == SignStyle.ALWAYS || sign == SignStyle.EXCEEDS_PAD && text.length() > min) out.append(p.style.getPositiveSign());
            } else if (sign == SignStyle.NOT_NEGATIVE) {
                throw new DateTimeException("Field " + field + " cannot be printed as the value " + value + " cannot be negative according to the SignStyle");
            } else if (sign != SignStyle.NEVER) {
                out.append(p.style.getNegativeSign());
            }
            for (int i = text.length(); i < min; i++) out.append(p.style.getZeroDigit());
            p.style.digits(out, text);
            return true;
        }

        int read(Reading r, CharSequence text, int at) {
            int size = text.length();
            if (at == size) return ~at;
            char first = text.charAt(at);
            boolean plus = first == r.style.getPositiveSign(), minus = !plus && first == r.style.getNegativeSign(), fixed = r.strict || fixed(r);
            if (plus || minus) {
                if (!sign.allows(plus, r.strict, min == max)) return ~at;
                at++;
            } else if (sign == SignStyle.ALWAYS && r.strict) {
                return ~at;
            }
            int least = fixed ? min : 1, most = (fixed ? max : 9) + Math.max(after, 0);
            if (at + least > size) return ~at;
            int end = at;
            while (end < size && end < at + most && r.style.digit(text.charAt(end)) >= 0) end++;
            if (end < at + least) return ~at;
            if (after > 0) end = Math.min(end, at + Math.max(least, end - at - after));
            long value = 0;
            java.math.BigInteger big = null;
            for (int i = at; i < end; i++) {
                int digit = r.style.digit(text.charAt(i));
                if (i - at > 17) big = (big == null ? java.math.BigInteger.valueOf(value) : big).multiply(java.math.BigInteger.TEN).add(java.math.BigInteger.valueOf(digit));
                else value = value * 10 + digit;
            }
            if (big != null) {
                if (minus) big = big.negate();
                // A digit too many belongs to something else.
                if (big.bitLength() > 63) {
                    big = big.divide(java.math.BigInteger.TEN);
                    end--;
                }
                return put(r, big.longValue(), at, end);
            }
            if (minus) {
                if (value == 0 && r.strict) return ~(at - 1);
                value = -value;
            } else if (sign == SignStyle.EXCEEDS_PAD && r.strict) {
                if (plus ? end - at <= min : end - at > min) return ~(plus ? at - 1 : at);
            }
            return put(r, value, at, end);
        }

        public String toString() {
            if (min == 1 && max == 19 && sign == SignStyle.NORMAL) return "Value(" + field + ")";
            return "Value(" + field + "," + min + (min == max && sign == SignStyle.NOT_NEGATIVE ? ")" : "," + max + "," + sign + ")");
        }
    }

    /** Only the last digits of a number, such as those of a year. */
    private static final class Reduced extends Value {
        private final int base;

        Reduced(TemporalField field, int min, int max, int base, int after) {
            super(field, min, max, SignStyle.NOT_NEGATIVE, after);
            this.base = base;
            if (min < 1 || min > 10) throw new IllegalArgumentException("The minWidth must be from 1 to 10 inclusive but was " + min);
            if (max < 1 || max > 10) throw new IllegalArgumentException("The maxWidth must be from 1 to 10 inclusive but was " + min);
            if (max < min) throw new IllegalArgumentException("Maximum width must exceed or equal the minimum width but " + max + " < " + min);
            if (!field.range().isValidValue(base)) throw new IllegalArgumentException("The base value must be within the range of the field");
        }

        private static long power(int size) {
            long out = 1;
            for (int i = 0; i < size; i++) out *= 10;
            return out;
        }

        Value after(int count) { return new Reduced(field, min, max, base, count); }
        boolean fixed(Reading r) { return r.strict && super.fixed(r); }

        long shown(long value) {
            long size = Math.abs(value);
            return size % power(value >= base && value < base + power(min) ? min : max);
        }

        int put(Reading r, long value, int from, int to) {
            if (to - from == min && value >= 0) {
                long size = power(min), rest = base % size;
                value = base > 0 ? base - rest + value : base - rest - value;
                if (value < base) value += size;
            }
            return r.put(field, value, from, to);
        }

        public String toString() { return "ReducedValue(" + field + "," + min + "," + max + "," + (base == 2000 ? "2000-01-01" : "" + base) + ")"; }
    }

    private static final class Fraction extends Part {
        private final TemporalField field;
        private final int min, max;
        private final boolean point;

        Fraction(TemporalField field, int min, int max, boolean point) {
            if (!field.range().isFixed()) throw new IllegalArgumentException("Field must have a fixed set of values: " + field);
            if (min < 0 || min > 9) throw new IllegalArgumentException("Minimum width must be from 0 to 9 inclusive but was " + min);
            if (max < 1 || max > 9) throw new IllegalArgumentException("Maximum width must be from 1 to 9 inclusive but was " + max);
            if (max < min) throw new IllegalArgumentException("Maximum width must exceed or equal the minimum width but " + max + " < " + min);
            this.field = field;
            this.min = min;
            this.max = max;
            this.point = point;
        }

        boolean print(Printing p, StringBuilder out) {
            Long value = p.value(field);
            if (value == null) return false;
            ValueRange range = field.range();
            range.checkValidValue(value, field);
            BigDecimal first = BigDecimal.valueOf(range.getMinimum()), count = BigDecimal.valueOf(range.getMaximum()).subtract(first).add(BigDecimal.ONE);
            String digits = BigDecimal.valueOf(value).subtract(first).divide(count, 9, RoundingMode.FLOOR).movePointRight(9).toBigInteger().toString();
            digits = "000000000".substring(digits.length()) + digits;
            int size = max;
            while (size > min && digits.charAt(size - 1) == '0') size--;
            if (size == 0) return true;
            if (point) out.append(p.style.getDecimalSeparator());
            p.style.digits(out, digits.substring(0, size));
            return true;
        }

        int read(Reading r, CharSequence text, int at) {
            int least = r.strict ? min : 0, most = r.strict ? max : 9, size = text.length();
            if (at == size) return least > 0 ? ~at : at;
            if (point) {
                if (text.charAt(at) != r.style.getDecimalSeparator()) return least > 0 ? ~at : at;
                at++;
            }
            if (at + least > size) return ~at;
            int end = at, value = 0;
            while (end < size && end < at + most && r.style.digit(text.charAt(end)) >= 0) value = value * 10 + r.style.digit(text.charAt(end++));
            if (end < at + least) return ~at;
            if (end == at && point) return r.strict && min == 0 && end < size ? r.put(field, field.range().getMinimum(), at, end) : r.put(field, field.range().getMinimum(), at, end);
            ValueRange range = field.range();
            BigDecimal first = BigDecimal.valueOf(range.getMinimum()), count = BigDecimal.valueOf(range.getMaximum()).subtract(first).add(BigDecimal.ONE);
            long found = new BigDecimal(value).movePointLeft(end - at).multiply(count).setScale(0, RoundingMode.FLOOR).add(first).longValueExact();
            return r.put(field, found, at, end);
        }

        public String toString() { return "Fraction(" + field + "," + min + "," + max + (point ? ",DecimalPoint)" : ")"); }
    }

    private static final class Name extends Part {
        private static final String[][] MONTHS = {"January February March April May June July August September October November December".split(" "),
                "Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec".split(" "), "J F M A M J J A S O N D".split(" ")};
        private static final String[][] DAYS = {"Monday Tuesday Wednesday Thursday Friday Saturday Sunday".split(" "), "Mon Tue Wed Thu Fri Sat Sun".split(" "), "M T W T F S S".split(" ")};
        private static final String[][] HALVES = {{"AM", "PM"}, {"AM", "PM"}, {"a", "p"}};
        private static final String[][] ERAS = {{"Before Christ", "Anno Domini"}, {"BC", "AD"}, {"B", "A"}};
        private static final String[][] QUARTERS = {{"1st quarter", "2nd quarter", "3rd quarter", "4th quarter"}, {"Q1", "Q2", "Q3", "Q4"}, {"1", "2", "3", "4"}};

        private final TemporalField field;
        private final TextStyle style;
        private final Map<Long, String> own;

        Name(TemporalField field, TextStyle style, Map<Long, String> own) {
            this.field = Objects.requireNonNull(field, "field");
            this.style = Objects.requireNonNull(style, "textStyle");
            this.own = own;
        }

        private static String[][] names(TemporalField field) {
            if (field == MONTH_OF_YEAR) return MONTHS;
            if (field == DAY_OF_WEEK) return DAYS;
            if (field == AMPM_OF_DAY) return HALVES;
            return field == ERA ? ERAS : field == IsoFields.QUARTER_OF_YEAR ? QUARTERS : null;
        }

        private int first() { return field == AMPM_OF_DAY || field == ERA ? 0 : 1; }

        boolean print(Printing p, StringBuilder out) {
            Long value = p.value(field);
            if (value == null) return false;
            String[][] all = names(field);
            String name = null;
            if (own != null) {
                name = own.get(value);
            } else if (all != null) {
                String[] names = all[style.ordinal() / 2];
                long at = value - first();
                if (at >= 0 && at < names.length) name = names[(int) at];
            }
            if (name == null) return number().print(p, out);
            out.append(name);
            return true;
        }

        private Part number() { return new Value(field, 1, 19, SignStyle.NORMAL, 0); }

        int read(Reading r, CharSequence text, int at) {
            if (at > text.length()) throw new IndexOutOfBoundsException();
            String[][] all = names(field);
            if (own == null && all == null) return number().read(r, text, at);
            String best = null;
            long value = 0;
            if (own != null) {
                for (Map.Entry<Long, String> entry : own.entrySet()) {
                    if ((best == null || entry.getValue().length() > best.length()) && r.same(text, at, entry.getValue())) {
                        best = entry.getValue();
                        value = entry.getKey();
                    }
                }
            } else {
                for (int kind = 0; kind < 3; kind++) {
                    if (r.strict && kind != style.ordinal() / 2) continue;
                    // Names that several have in common mean the last one, or nothing if anything may come.
                    for (int i = all[kind].length - 1; i >= 0; i--) {
                        String name = all[kind][i];
                        if (kind == 2 && !r.strict && Arrays.asList(all[2]).indexOf(name) != Arrays.asList(all[2]).lastIndexOf(name)) continue;
                        if ((best == null || name.length() > best.length()) && r.same(text, at, name)) {
                            best = name;
                            value = i + first();
                        }
                    }
                }
            }
            if (best != null) return r.put(field, value, at, at + best.length());
            return r.strict ? ~at : number().read(r, text, at);
        }

        public String toString() { return style == TextStyle.FULL ? "Text(" + field + ")" : "Text(" + field + "," + style + ")"; }
    }

    private static final class Moment extends Part {
        private final int digits;

        Moment(int digits) { this.digits = digits; }

        boolean print(Printing p, StringBuilder out) {
            Long asked = p.value(INSTANT_SECONDS);
            if (asked == null) return false;
            int nano = p.temporal.isSupported(NANO_OF_SECOND) ? NANO_OF_SECOND.checkValidIntValue(p.temporal.getLong(NANO_OF_SECOND)) : 0;
            long second = asked, day = Math.floorDiv(second, 86400L);
            // A little more than the years that a date can have.
            int turn = day > LocalDate.MAX.toEpochDay() ? 400 : day < LocalDate.MIN.toEpochDay() ? -400 : 0;
            LocalDate date = LocalDate.ofEpochDay(day - turn / 400 * 146097L);
            if (turn == 0) out.append(date);
            else out.append(turn > 0 ? "+" : "").append(date.getYear() + turn).append(date.toString(), date.toString().length() - 6, date.toString().length());
            LocalTime time = LocalTime.ofSecondOfDay(Math.floorMod(second, 86400L));
            out.append('T').append(time);
            if (time.getSecond() == 0) out.append(":00");
            String rest = Integer.toString(1000000000 + nano).substring(1);
            int size = digits;
            if (digits == -2) size = nano == 0 ? 0 : nano % 1000000 == 0 ? 3 : nano % 1000 == 0 ? 6 : 9;
            if (digits == -1) for (size = 9; size > 0 && rest.charAt(size - 1) == '0'; ) size--;
            if (size > 0) out.append('.').append(rest, 0, size);
            out.append('Z');
            return true;
        }

        int read(Reading r, CharSequence text, int at) {
            int least = Math.max(digits, 0), most = digits < 0 ? 9 : digits;
            DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().append(DateTimeFormatter.ISO_LOCAL_DATE).appendLiteral('T').appendValue(HOUR_OF_DAY, 2)
                    .appendLiteral(':').appendValue(MINUTE_OF_HOUR, 2).appendLiteral(':').appendValue(SECOND_OF_MINUTE, 2);
            if (most > 0) builder.appendFraction(NANO_OF_SECOND, least, most, true);
            All form = builder.appendOffsetId().toFormatter().parts;
            Reading inner = new Reading(r.locale, r.style);
            inner.exact = r.exact;
            inner.strict = r.strict;
            int end = form.read(inner, text, at);
            if (end < 0) return end;
            Map<TemporalField, Long> f = inner.found.fields;
            long year = f.get(YEAR), second = f.get(SECOND_OF_MINUTE), nano = f.containsKey(NANO_OF_SECOND) ? f.get(NANO_OF_SECOND) : 0;
            int hour = f.get(HOUR_OF_DAY).intValue(), minute = f.get(MINUTE_OF_HOUR).intValue(), offset = f.containsKey(OFFSET_SECONDS) ? f.get(OFFSET_SECONDS).intValue() : 0, days = 0;
            if (hour == 24 && minute == 0 && second == 0 && nano == 0) {
                hour = 0;
                days = 1;
            } else if (hour == 23 && minute == 59 && second == 60) {
                r.found.leap = true;
                second = 59;
            }
            long all;
            try {
                long round = year / 10000;
                LocalDate date = LocalDate.of((int) (year % 10000), f.get(MONTH_OF_YEAR).intValue(), f.get(DAY_OF_MONTH).intValue());
                all = date.plusDays(days).toEpochDay() * 86400 + LocalTime.of(hour, minute, (int) second).toSecondOfDay() - offset + Math.multiplyExact(round, 146097L * 25 * 86400);
            } catch (RuntimeException e) {
                return ~at;
            }
            return r.put(NANO_OF_SECOND, nano, at, r.put(INSTANT_SECONDS, all, at, end));
        }

        public String toString() { return "Instant()"; }
    }

    private static final class Offset extends Part {
        private final String pattern, zero;
        private final boolean colon, one;
        /** 0: never, 1: if there are some, 2: always. */
        private final int minutes, seconds;

        Offset(String pattern, String zero) {
            if (!pattern.matches("\\+HH?(:?(mm|MM)(:?(ss|SS))?)?") || pattern.matches(".*(:mm?..|:MM..|H(mm|MM):..)") || pattern.contains("mmSS") || pattern.contains("mm:SS")) {
                throw new IllegalArgumentException("Invalid zone offset pattern: " + pattern);
            }
            this.pattern = pattern;
            this.zero = Objects.requireNonNull(zero, "noOffsetText");
            colon = pattern.contains(":");
            one = !pattern.startsWith("+HH");
            minutes = pattern.contains("MM") ? 2 : pattern.contains("mm") ? 1 : 0;
            seconds = pattern.contains("SS") ? 2 : pattern.contains("ss") ? 1 : 0;
        }

        private static void two(StringBuilder out, int value) { out.append((char) (value / 10 + '0')).append((char) (value % 10 + '0')); }

        boolean print(Printing p, StringBuilder out) {
            Long asked = p.value(OFFSET_SECONDS);
            if (asked == null) return false;
            int all = Math.toIntExact(asked), size = Math.abs(all), hour = size / 3600 % 100, minute = size / 60 % 60, second = size % 60;
            if (all == 0) {
                out.append(zero);
                return true;
            }
            int from = out.length(), sum = hour;
            out.append(all < 0 ? '-' : '+');
            if (one && hour < 10) out.append((char) (hour + '0'));
            else two(out, hour);
            if (minutes == 2 || minutes == 1 && (minute > 0 || seconds == 1 && second > 0)) {
                two(colon ? out.append(':') : out, minute);
                sum += minute;
                if (seconds == 2 || seconds == 1 && second > 0) {
                    two(colon ? out.append(':') : out, second);
                    sum += second;
                }
            }
            if (sum == 0) {
                out.setLength(from);
                out.append(zero);
            }
            return true;
        }

        private static int digits(CharSequence text, int at) {
            if (at + 2 > text.length()) return -1;
            char a = text.charAt(at), b = text.charAt(at + 1);
            return a < '0' || a > '9' || b < '0' || b > '9' ? -1 : (a - '0') * 10 + b - '0';
        }

        int read(Reading r, CharSequence text, int at) {
            int size = text.length();
            if (zero.isEmpty()) {
                if (at == size) return r.put(OFFSET_SECONDS, 0, at, at);
            } else {
                if (at == size) return ~at;
                if (r.same(text, at, zero)) return r.put(OFFSET_SECONDS, 0, at, at + zero.length());
            }
            char sign = text.charAt(at);
            if (sign == '+' || sign == '-') {
                int next = at + 1, hour = digits(text, next), width = 2;
                if (hour < 0 && (one || !r.strict) && next < size && Character.isDigit(text.charAt(next))) {
                    hour = text.charAt(next) - '0';
                    width = 1;
                }
                if (hour >= 0) {
                    next += width;
                    int[] rest = new int[2];
                    boolean good = true;
                    for (int i = 0; i < 2 && good; i++) {
                        int need = r.strict ? i == 0 ? minutes : seconds : 1;
                        if (need == 0) break;
                        boolean mark = next < size && text.charAt(next) == ':';
                        int value = r.strict ? mark == colon ? digits(text, next + (colon ? 1 : 0)) : -1 : digits(text, next + (mark ? 1 : 0));
                        if (value < 0 || value > 59) {
                            good = need != 2 && !(mark && r.strict && colon && value > 59);
                            break;
                        }
                        rest[i] = value;
                        next += 2 + (mark ? 1 : 0);
                    }
                    if (good) {
                        long all = hour * 3600L + rest[0] * 60 + rest[1];
                        return r.put(OFFSET_SECONDS, sign == '-' ? -all : all, at, next);
                    }
                }
            }
            return zero.isEmpty() ? r.put(OFFSET_SECONDS, 0, at, at) : ~at;
        }

        public String toString() { return "Offset(" + pattern + ",'" + zero.replace("'", "''") + "')"; }
    }

    /** Such as GMT+3. */
    private static final class Ahead extends Part {
        private final TextStyle style;

        Ahead(TextStyle style) { this.style = style; }

        static void write(StringBuilder out, int all, boolean full) {
            out.append("GMT");
            if (all == 0) return;
            int size = Math.abs(all), hour = size / 3600 % 100, minute = size / 60 % 60, second = size % 60;
            out.append(all < 0 ? '-' : '+');
            if (full) Offset.two(out, hour);
            else out.append(hour);
            if (full || minute != 0 || second != 0) Offset.two(out.append(':'), minute);
            if (second != 0) Offset.two(out.append(':'), second);
        }

        boolean print(Printing p, StringBuilder out) {
            Long asked = p.value(OFFSET_SECONDS);
            if (asked == null) return false;
            write(out, Math.toIntExact(asked), style == TextStyle.FULL);
            return true;
        }

        int read(Reading r, CharSequence text, int at) {
            if (!r.same(text, at, "GMT")) return ~at;
            int next = at + 3, size = text.length();
            if (next == size || text.charAt(next) != '+' && text.charAt(next) != '-') return r.put(OFFSET_SECONDS, 0, at, next);
            int way = text.charAt(next++) == '-' ? -1 : 1, hour = Offset.digits(text, next);
            if (hour >= 0) {
                next += 2;
            } else {
                if (style == TextStyle.FULL || next >= size || !Character.isDigit(text.charAt(next))) return ~at;
                hour = text.charAt(next++) - '0';
            }
            long all = hour * 3600L;
            for (int unit = 60; unit > 0 && next < size && text.charAt(next) == ':' && Offset.digits(text, next + 1) >= 0; unit /= 60) {
                all += Offset.digits(text, next + 1) * unit;
                next += 3;
            }
            return r.put(OFFSET_SECONDS, way * all, at, next);
        }

        public String toString() { return "LocalizedOffset(" + style + ")"; }
    }

    private static class Zone extends Part {
        private final TemporalQuery<ZoneId> query;
        private final String text;

        Zone(TemporalQuery<ZoneId> query, String text) {
            this.query = query;
            this.text = text;
        }

        boolean print(Printing p, StringBuilder out) {
            ZoneId zone = p.ask(query);
            if (zone == null) return false;
            out.append(zone.getId());
            return true;
        }

        private static int offset(Reading r, CharSequence text, int from, int at, Part form) {
            String prefix = text.subSequence(from, at).toString().toUpperCase(Locale.ROOT);
            if (at < text.length() && text.charAt(at) != '0' && !r.same(text.charAt(at), 'Z')) {
                Reading inner = new Reading(r.locale, r.style);
                inner.exact = r.exact;
                inner.strict = r.strict;
                int end = form.read(inner, text, at);
                if (end >= 0) {
                    ZoneOffset offset = ZoneOffset.ofTotalSeconds(inner.found.fields.get(OFFSET_SECONDS).intValue());
                    r.found.zone = prefix.isEmpty() ? offset : ZoneId.ofOffset(prefix, offset);
                    return end;
                }
                if (prefix.isEmpty()) return ~from;
            }
            r.found.zone = ZoneId.of(prefix);
            return at;
        }

        int read(Reading r, CharSequence text, int at) {
            int size = text.length();
            if (at > size) throw new IndexOutOfBoundsException();
            if (at == size) return ~at;
            char first = text.charAt(at);
            if (first == '+' || first == '-') return offset(r, text, at, at, new Offset("+HH:MM:ss", "Z"));
            for (String prefix : new String[] {"UTC", "GMT", "UT"}) {
                if (!r.same(text, at, prefix)) continue;
                if (r.same(text, at, "GMT0")) {
                    r.found.zone = ZoneId.of("GMT0");
                    return at + 4;
                }
                return offset(r, text, at, at + prefix.length(), new Offset("+HH:mm:ss", "0"));
            }
            int end = at;
            while (end < size && (Character.isLetterOrDigit(text.charAt(end)) || "/._+-~".indexOf(text.charAt(end)) >= 0)) end++;
            String best = null;
            for (String name : ZoneRules.petrelNames()) {
                if ((best == null || name.length() > best.length()) && name.length() <= end - at && r.same(text, at, name)) best = name;
            }
            if (best != null) {
                r.found.zone = ZoneId.of(best);
                return at + best.length();
            }
            if (r.same(first, 'Z')) {
                r.found.zone = ZoneOffset.UTC;
                return at + 1;
            }
            return ~at;
        }

        public String toString() { return text; }
    }

    private static final class ZoneName extends Zone {
        private final TextStyle style;

        ZoneName(TextStyle style, String text) {
            super(TemporalQueries.zoneId(), text);
            this.style = style;
        }

        boolean print(Printing p, StringBuilder out) {
            ZoneId zone = p.ask(TemporalQueries.zoneId());
            if (zone == null) return false;
            String id = zone.getId();
            boolean utc = id.equals("UTC") || id.equals("Etc/UTC");
            // Places have no names here, but everybody knows how far they are ahead.
            if (zone instanceof ZoneOffset || !utc && zone.getRules().isFixedOffset() && id.startsWith("UT")) out.append(id);
            else if (utc) out.append(style.ordinal() < 2 ? "Coordinated Universal Time" : "UTC");
            else if (id.equals("GMT")) out.append(style.ordinal() < 2 ? "Greenwich Mean Time" : "GMT");
            else if (p.temporal.isSupported(INSTANT_SECONDS)) Ahead.write(out, zone.getRules().getOffset(Instant.ofEpochSecond(p.temporal.getLong(INSTANT_SECONDS))).getTotalSeconds(), style.ordinal() < 2);
            else out.append(id);
            return true;
        }
    }

    private static final class TimeOfDay extends Part {
        private final TextStyle style;

        TimeOfDay(TextStyle style) { this.style = style; }

        boolean print(Printing p, StringBuilder out) {
            Long hour = p.value(HOUR_OF_DAY);
            if (hour == null) return false;
            boolean sharp = !p.temporal.isSupported(MINUTE_OF_HOUR) || p.temporal.getLong(MINUTE_OF_HOUR) == 0;
            boolean little = style.ordinal() / 2 == 2;
            if (sharp && hour == 0) out.append(little ? "mi" : "midnight");
            else if (sharp && hour == 12) out.append(little ? "n" : "noon");
            else out.append(hour < 6 || hour >= 21 ? "at night" : hour < 12 ? "in the morning" : hour < 18 ? "in the afternoon" : "in the evening");
            return true;
        }

        int read(Reading r, CharSequence text, int at) {
            for (String name : new String[] {"midnight", "noon", "at night", "in the morning", "in the afternoon", "in the evening"}) {
                if (r.same(text, at, name)) return name.endsWith("g") && name.startsWith("in the m") || name.startsWith("m") ? r.put(AMPM_OF_DAY, 0, at, at + name.length()) : name.equals("at night") ? at + name.length() : r.put(AMPM_OF_DAY, 1, at, at + name.length());
            }
            return ~at;
        }

        public String toString() { return "DayPeriod(" + style + ")"; }
    }

    private static final class Local extends Part {
        private final FormatStyle date, time;
        private final String wanted;

        Local(FormatStyle date, FormatStyle time, String wanted) {
            this.date = date;
            this.time = time;
            this.wanted = wanted;
        }

        private All form(Locale locale) {
            String pattern = wanted == null ? getLocalizedDateTimePattern(date, time, IsoChronology.INSTANCE, locale) : getLocalizedDateTimePattern(wanted, IsoChronology.INSTANCE, locale);
            return new DateTimeFormatterBuilder().appendPattern(pattern).toFormatter(locale).parts;
        }

        boolean print(Printing p, StringBuilder out) { return form(p.locale).print(p, out); }
        int read(Reading r, CharSequence text, int at) { return form(r.locale).read(r, text, at); }
        public String toString() { return "Localized(" + (wanted != null ? wanted : (date == null ? "" : date) + "," + (time == null ? "" : time)) + ")"; }
    }

    /** Numbers of weeks, which are counted in another way in each country. */
    private static final class Weekly extends Part {
        private final char letter;
        private final int count;

        Weekly(char letter, int count) {
            this.letter = letter;
            this.count = count;
        }

        private Part form(Locale locale) {
            WeekFields weeks = WeekFields.of(locale);
            if (letter == 'Y') {
                if (count == 2) return new Reduced(weeks.weekBasedYear(), 2, 2, 2000, 0);
                return new Value(weeks.weekBasedYear(), count, 19, count < 4 ? SignStyle.NORMAL : SignStyle.EXCEEDS_PAD, -1);
            }
            TemporalField field = letter == 'W' ? weeks.weekOfMonth() : letter == 'w' ? weeks.weekOfWeekBasedYear() : weeks.dayOfWeek();
            return new Value(field, count, letter == 'w' ? 2 : count, SignStyle.NOT_NEGATIVE, 0);
        }

        boolean print(Printing p, StringBuilder out) { return form(p.locale).print(p, out); }
        int read(Reading r, CharSequence text, int at) { return form(r.locale).read(r, text, at); }

        public String toString() {
            if (letter == 'Y') return "Localized(" + (count == 1 ? "WeekBasedYear" : count == 2 ? "ReducedValue(WeekBasedYear,2,2,2000-01-01)" : "WeekBasedYear," + count + ",19," + (count < 4 ? SignStyle.NORMAL : SignStyle.EXCEEDS_PAD)) + ")";
            return "Localized(" + (letter == 'W' ? "WeekOfMonth" : letter == 'w' ? "WeekOfWeekBasedYear" : "DayOfWeek") + "," + count + ")";
        }
    }
}
