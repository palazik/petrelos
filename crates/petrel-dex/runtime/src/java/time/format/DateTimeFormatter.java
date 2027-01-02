// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.format;

import static java.time.temporal.ChronoField.*;

import java.io.IOException;
import java.text.FieldPosition;
import java.text.Format;
import java.text.ParsePosition;
import java.time.*;
import java.time.chrono.*;
import java.time.temporal.*;
import java.util.*;

public final class DateTimeFormatter {
    public static final DateTimeFormatter ISO_LOCAL_DATE, ISO_OFFSET_DATE, ISO_DATE, ISO_LOCAL_TIME, ISO_OFFSET_TIME, ISO_TIME, ISO_LOCAL_DATE_TIME,
            ISO_OFFSET_DATE_TIME, ISO_ZONED_DATE_TIME, ISO_DATE_TIME, ISO_ORDINAL_DATE, ISO_WEEK_DATE, ISO_INSTANT, BASIC_ISO_DATE, RFC_1123_DATE_TIME;
    static final TemporalQuery<Period> EXCESS = t -> t instanceof Parsed ? ((Parsed) t).excess : Period.ZERO;
    static final TemporalQuery<Boolean> LEAP = t -> t instanceof Parsed && ((Parsed) t).leap;

    private static DateTimeFormatterBuilder year() { return new DateTimeFormatterBuilder().appendValue(YEAR, 4, 10, SignStyle.EXCEEDS_PAD).appendLiteral('-'); }
    private static DateTimeFormatterBuilder any() { return new DateTimeFormatterBuilder().parseCaseInsensitive(); }
    private static DateTimeFormatter iso(DateTimeFormatterBuilder builder) { return builder.toFormatter(ResolverStyle.STRICT, IsoChronology.INSTANCE); }
    private static DateTimeFormatter isoTime(DateTimeFormatterBuilder builder) { return builder.toFormatter(ResolverStyle.STRICT, null); }

    static {
        ISO_LOCAL_DATE = iso(year().appendValue(MONTH_OF_YEAR, 2).appendLiteral('-').appendValue(DAY_OF_MONTH, 2));
        ISO_OFFSET_DATE = iso(any().append(ISO_LOCAL_DATE).appendOffsetId());
        ISO_DATE = iso(any().append(ISO_LOCAL_DATE).optionalStart().appendOffsetId());
        ISO_LOCAL_TIME = isoTime(new DateTimeFormatterBuilder().appendValue(HOUR_OF_DAY, 2).appendLiteral(':').appendValue(MINUTE_OF_HOUR, 2)
                .optionalStart().appendLiteral(':').appendValue(SECOND_OF_MINUTE, 2).optionalStart().appendFraction(NANO_OF_SECOND, 0, 9, true));
        ISO_OFFSET_TIME = isoTime(any().append(ISO_LOCAL_TIME).appendOffsetId());
        ISO_TIME = isoTime(any().append(ISO_LOCAL_TIME).optionalStart().appendOffsetId());
        ISO_LOCAL_DATE_TIME = iso(any().append(ISO_LOCAL_DATE).appendLiteral('T').append(ISO_LOCAL_TIME));
        ISO_OFFSET_DATE_TIME = iso(any().append(ISO_LOCAL_DATE_TIME).parseLenient().appendOffsetId().parseStrict());
        ISO_ZONED_DATE_TIME = iso(new DateTimeFormatterBuilder().append(ISO_OFFSET_DATE_TIME).optionalStart().appendLiteral('[').parseCaseSensitive().appendZoneRegionId().appendLiteral(']'));
        ISO_DATE_TIME = iso(new DateTimeFormatterBuilder().append(ISO_LOCAL_DATE_TIME).optionalStart().appendOffsetId().optionalStart()
                .appendLiteral('[').parseCaseSensitive().appendZoneRegionId().appendLiteral(']'));
        ISO_ORDINAL_DATE = iso(any().append(year().toFormatter()).appendValue(DAY_OF_YEAR, 3).optionalStart().appendOffsetId());
        ISO_WEEK_DATE = iso(any().appendValue(IsoFields.WEEK_BASED_YEAR, 4, 10, SignStyle.EXCEEDS_PAD).appendLiteral("-W")
                .appendValue(IsoFields.WEEK_OF_WEEK_BASED_YEAR, 2).appendLiteral('-').appendValue(DAY_OF_WEEK, 1).optionalStart().appendOffsetId());
        ISO_INSTANT = isoTime(any().appendInstant());
        BASIC_ISO_DATE = iso(any().appendValue(YEAR, 4).appendValue(MONTH_OF_YEAR, 2).appendValue(DAY_OF_MONTH, 2)
                .optionalStart().parseLenient().appendOffset("+HHMMss", "Z").parseStrict());
        Map<Long, String> days = names("Mon Tue Wed Thu Fri Sat Sun"), months = names("Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec");
        RFC_1123_DATE_TIME = any().parseLenient().optionalStart().appendText(DAY_OF_WEEK, days).appendLiteral(", ").optionalEnd()
                .appendValue(DAY_OF_MONTH, 1, 2, SignStyle.NOT_NEGATIVE).appendLiteral(' ').appendText(MONTH_OF_YEAR, months).appendLiteral(' ')
                .appendValue(YEAR, 4).appendLiteral(' ').appendValue(HOUR_OF_DAY, 2).appendLiteral(':').appendValue(MINUTE_OF_HOUR, 2)
                .optionalStart().appendLiteral(':').appendValue(SECOND_OF_MINUTE, 2).optionalEnd().appendLiteral(' ').appendOffset("+HHMM", "GMT")
                .toFormatter(ResolverStyle.SMART, IsoChronology.INSTANCE);
    }

    private static Map<Long, String> names(String all) {
        Map<Long, String> out = new HashMap<>();
        for (String name : all.split(" ")) out.put(out.size() + 1L, name);
        return out;
    }

    final DateTimeFormatterBuilder.All parts;
    private final Locale locale;
    private final DecimalStyle style;
    private final ResolverStyle resolver;
    private final Set<TemporalField> fields;
    private final Chronology chrono;
    private final ZoneId zone;

    DateTimeFormatter(DateTimeFormatterBuilder.All parts, Locale locale, DecimalStyle style, ResolverStyle resolver, Set<TemporalField> fields, Chronology chrono, ZoneId zone) {
        this.parts = parts;
        this.locale = Objects.requireNonNull(locale, "locale");
        this.style = Objects.requireNonNull(style, "decimalStyle");
        this.resolver = Objects.requireNonNull(resolver, "resolverStyle");
        this.fields = fields;
        this.chrono = chrono;
        this.zone = zone;
    }

    public static DateTimeFormatter ofPattern(String pattern) { return new DateTimeFormatterBuilder().appendPattern(pattern).toFormatter(); }
    public static DateTimeFormatter ofPattern(String pattern, Locale locale) { return new DateTimeFormatterBuilder().appendPattern(pattern).toFormatter(locale); }
    public static DateTimeFormatter ofLocalizedPattern(String wanted) { return new DateTimeFormatterBuilder().appendLocalized(wanted).toFormatter(ResolverStyle.SMART, IsoChronology.INSTANCE); }
    private static DateTimeFormatter localized(FormatStyle date, FormatStyle time) { return new DateTimeFormatterBuilder().appendLocalized(date, time).toFormatter(ResolverStyle.SMART, IsoChronology.INSTANCE); }
    public static DateTimeFormatter ofLocalizedDate(FormatStyle style) { return localized(Objects.requireNonNull(style), null); }
    public static DateTimeFormatter ofLocalizedTime(FormatStyle style) { return localized(null, Objects.requireNonNull(style)); }
    public static DateTimeFormatter ofLocalizedDateTime(FormatStyle style) { return localized(Objects.requireNonNull(style), style); }
    public static DateTimeFormatter ofLocalizedDateTime(FormatStyle date, FormatStyle time) { return localized(Objects.requireNonNull(date), Objects.requireNonNull(time)); }
    public static TemporalQuery<Period> parsedExcessDays() { return EXCESS; }
    public static TemporalQuery<Boolean> parsedLeapSecond() { return LEAP; }

    public Locale getLocale() { return locale; }
    public DateTimeFormatter withLocale(Locale locale) { return new DateTimeFormatter(parts, locale, style, resolver, fields, chrono, zone); }
    public DateTimeFormatter localizedBy(Locale locale) { return withLocale(locale).withDecimalStyle(DecimalStyle.of(locale)); }
    public DecimalStyle getDecimalStyle() { return style; }
    public DateTimeFormatter withDecimalStyle(DecimalStyle style) { return new DateTimeFormatter(parts, locale, style, resolver, fields, chrono, zone); }
    public Chronology getChronology() { return chrono; }
    public DateTimeFormatter withChronology(Chronology chrono) { return new DateTimeFormatter(parts, locale, style, resolver, fields, chrono, zone); }
    public ZoneId getZone() { return zone; }
    public DateTimeFormatter withZone(ZoneId zone) { return new DateTimeFormatter(parts, locale, style, resolver, fields, chrono, zone); }
    public ResolverStyle getResolverStyle() { return resolver; }
    public DateTimeFormatter withResolverStyle(ResolverStyle resolver) { return new DateTimeFormatter(parts, locale, style, resolver, fields, chrono, zone); }
    public Set<TemporalField> getResolverFields() { return fields; }
    public DateTimeFormatter withResolverFields(TemporalField... fields) { return withResolverFields(fields == null ? null : new HashSet<>(Arrays.asList(fields))); }

    public DateTimeFormatter withResolverFields(Set<TemporalField> fields) {
        return new DateTimeFormatter(parts, locale, style, resolver, fields == null ? null : Collections.unmodifiableSet(new HashSet<>(fields)), chrono, zone);
    }

    public String format(TemporalAccessor temporal) {
        StringBuilder out = new StringBuilder(32);
        formatTo(temporal, out);
        return out.toString();
    }

    public void formatTo(TemporalAccessor temporal, Appendable to) {
        Objects.requireNonNull(temporal, "temporal");
        StringBuilder out = to instanceof StringBuilder ? (StringBuilder) to : new StringBuilder(32);
        parts.print(new Printing(moved(temporal), locale, style), out);
        if (out == to) return;
        try {
            to.append(out);
        } catch (IOException e) {
            throw new DateTimeException(e.getMessage(), e);
        }
    }

    /** What is printed, in the zone that was set. */
    private TemporalAccessor moved(TemporalAccessor temporal) {
        if (zone == null || zone.equals(temporal.query(TemporalQueries.zoneId()))) return temporal;
        if (temporal.isSupported(INSTANT_SECONDS)) return ZonedDateTime.ofInstant(Instant.from(temporal), zone);
        if (zone.normalized() instanceof ZoneOffset && temporal.isSupported(OFFSET_SECONDS) && temporal.get(OFFSET_SECONDS) != zone.getRules().getOffset(Instant.EPOCH).getTotalSeconds()) {
            throw new DateTimeException("Unable to apply override zone '" + zone + "' because the temporal object being formatted has a different offset but does not represent an instant: " + temporal);
        }
        return new TemporalAccessor() {
            public boolean isSupported(TemporalField field) { return temporal.isSupported(field); }
            public ValueRange range(TemporalField field) { return temporal.range(field); }
            public long getLong(TemporalField field) { return temporal.getLong(field); }
            @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) { return query == TemporalQueries.zoneId() ? (R) zone : query == TemporalQueries.zone() ? query.queryFrom(this) : temporal.query(query); }
            public String toString() { return temporal + " with zone " + zone; }
        };
    }

    public TemporalAccessor parse(CharSequence text) { return all(text); }

    public TemporalAccessor parse(CharSequence text, ParsePosition position) {
        try {
            return resolved(text, position);
        } catch (DateTimeParseException | IndexOutOfBoundsException e) {
            throw e;
        } catch (RuntimeException e) {
            throw failed(text, e);
        }
    }

    public <T> T parse(CharSequence text, TemporalQuery<T> query) {
        Parsed found = all(text);
        try {
            return found.query(query);
        } catch (RuntimeException e) {
            throw failed(text, e);
        }
    }

    public TemporalAccessor parseBest(CharSequence text, TemporalQuery<?>... queries) {
        if (queries.length < 2) throw new IllegalArgumentException("At least two queries must be specified");
        Parsed found = all(text);
        for (TemporalQuery<?> query : queries) {
            try {
                return (TemporalAccessor) found.query(query);
            } catch (RuntimeException next) {
                // The next one may fit.
            }
        }
        throw failed(text, new DateTimeException("Unable to convert parsed text using any of the specified queries"));
    }

    private static String cut(CharSequence text) { return text.length() > 64 ? text.subSequence(0, 64) + "..." : text.toString(); }
    private static DateTimeParseException failed(CharSequence text, RuntimeException e) { return new DateTimeParseException("Text '" + cut(text) + "' could not be parsed: " + e.getMessage(), text, 0, e); }

    private Parsed all(CharSequence text) {
        Objects.requireNonNull(text, "text");
        try {
            return resolved(text, null);
        } catch (DateTimeParseException e) {
            throw e;
        } catch (RuntimeException e) {
            throw failed(text, e);
        }
    }

    private Parsed resolved(CharSequence text, ParsePosition given) {
        ParsePosition position = given == null ? new ParsePosition(0) : given;
        Reading reading = read(text, position);
        if (reading == null || position.getErrorIndex() >= 0 || given == null && position.getIndex() < text.length()) {
            if (position.getErrorIndex() >= 0) throw new DateTimeParseException("Text '" + cut(text) + "' could not be parsed at index " + position.getErrorIndex(), text, position.getErrorIndex());
            throw new DateTimeParseException("Text '" + cut(text) + "' could not be parsed, unparsed text found at index " + position.getIndex(), text, position.getIndex());
        }
        return reading.found.resolve(resolver, fields, zone);
    }

    public TemporalAccessor parseUnresolved(CharSequence text, ParsePosition position) {
        Reading reading = read(text, position);
        return reading == null ? null : reading.found;
    }

    private Reading read(CharSequence text, ParsePosition position) {
        Reading reading = new Reading(locale, style);
        int end = parts.read(reading, text, position.getIndex());
        if (end < 0) {
            position.setErrorIndex(~end);
            return null;
        }
        position.setIndex(end);
        return reading;
    }

    public Format toFormat() { return new Classic(this, null); }
    public Format toFormat(TemporalQuery<?> query) { return new Classic(this, Objects.requireNonNull(query)); }

    public String toString() {
        String text = parts.toString();
        return text.startsWith("[") ? text : text.substring(1, text.length() - 1);
    }

    /** What is printed, and how. */
    static final class Printing {
        final TemporalAccessor temporal;
        final Locale locale;
        final DecimalStyle style;
        /** Within so many parts that are left out if something is missing. */
        int optional;

        Printing(TemporalAccessor temporal, Locale locale, DecimalStyle style) {
            this.temporal = temporal;
            this.locale = locale;
            this.style = style;
        }

        Long value(TemporalField field) { return optional > 0 && !temporal.isSupported(field) ? null : (Long) temporal.getLong(field); }

        <R> R ask(TemporalQuery<R> query) {
            R found = temporal.query(query);
            if (found == null && optional == 0) throw new DateTimeException("Unable to extract " + query + " from temporal " + temporal);
            return found;
        }
    }

    /** What has been read so far. */
    static final class Reading {
        final Locale locale;
        final DecimalStyle style;
        boolean exact = true, strict = true;
        Parsed found = new Parsed();

        Reading(Locale locale, DecimalStyle style) {
            this.locale = locale;
            this.style = style;
        }

        boolean same(char a, char b) { return a == b || !exact && (Character.toUpperCase(a) == Character.toUpperCase(b) || Character.toLowerCase(a) == Character.toLowerCase(b)); }

        boolean same(CharSequence text, int at, CharSequence other) {
            int size = other.length();
            if (at + size > text.length()) return false;
            for (int i = 0; i < size; i++) {
                if (!same(text.charAt(at + i), other.charAt(i))) return false;
            }
            return true;
        }

        int put(TemporalField field, long value, int from, int to) {
            Long old = found.fields.put(field, value);
            return old != null && old != value ? ~from : to;
        }
    }

    /** What a text says, and what follows from it. */
    static final class Parsed implements TemporalAccessor {
        final Map<TemporalField, Long> fields = new HashMap<>();
        ZoneId zone;
        boolean leap;
        Period excess = Period.ZERO;
        private ResolverStyle style;
        private ChronoLocalDate date;
        private LocalTime time;

        Parsed copy() {
            Parsed out = new Parsed();
            out.fields.putAll(fields);
            out.zone = zone;
            out.leap = leap;
            return out;
        }

        public boolean isSupported(TemporalField field) {
            if (fields.containsKey(field) || date != null && date.isSupported(field) || time != null && time.isSupported(field)) return true;
            return field != null && !(field instanceof ChronoField) && field.isSupportedBy(this);
        }

        public long getLong(TemporalField field) {
            Long value = fields.get(field);
            if (value != null) return value;
            if (date != null && date.isSupported(field)) return date.getLong(field);
            if (time != null && time.isSupported(field)) return time.getLong(field);
            if (field instanceof ChronoField) throw new UnsupportedTemporalTypeException("Unsupported field: " + field);
            return field.getFrom(this);
        }

        @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
            if (query == TemporalQueries.zoneId()) return (R) zone;
            if (query == TemporalQueries.chronology()) return (R) IsoChronology.INSTANCE;
            if (query == TemporalQueries.localDate()) return date == null ? null : (R) LocalDate.from(date);
            if (query == TemporalQueries.localTime()) return (R) time;
            if (query == TemporalQueries.offset()) {
                Long offset = fields.get(OFFSET_SECONDS);
                if (offset != null) return (R) ZoneOffset.ofTotalSeconds(Math.toIntExact(offset));
                return zone instanceof ZoneOffset ? (R) zone : query.queryFrom(this);
            }
            return query == TemporalQueries.precision() ? null : query.queryFrom(this);
        }

        Parsed resolve(ResolverStyle style, Set<TemporalField> only, ZoneId other) {
            if (only != null) fields.keySet().retainAll(only);
            this.style = style;
            if (zone == null) zone = other;
            instant();
            date(IsoChronology.INSTANCE.resolveDate(fields, style));
            time();
            special();
            pieces();
            check();
            if (date != null && time != null && !excess.isZero()) {
                date = date.plus(excess);
                excess = Period.ZERO;
            }
            if (time == null && (fields.containsKey(INSTANT_SECONDS) || fields.containsKey(SECOND_OF_DAY) || fields.containsKey(SECOND_OF_MINUTE))) {
                Long nanos = fields.get(NANO_OF_SECOND);
                long value = nanos == null ? 0 : nanos;
                fields.put(NANO_OF_SECOND, value);
                fields.put(MICRO_OF_SECOND, value / 1000);
                fields.put(MILLI_OF_SECOND, value / 1000000);
            }
            if (date != null && time != null) {
                Long offset = fields.get(OFFSET_SECONDS);
                if (offset != null) fields.put(INSTANT_SECONDS, date.atTime(time).toEpochSecond(ZoneOffset.ofTotalSeconds(Math.toIntExact(offset))));
                else if (zone != null) fields.put(INSTANT_SECONDS, date.atTime(time).atZone(zone).toEpochSecond());
            }
            return this;
        }

        private void put(TemporalField from, TemporalField field, long value) {
            Long old = fields.put(field, value);
            if (old != null && old != value) throw new DateTimeException("Conflict found: " + field + " " + old + " differs from " + field + " " + value + " while resolving  " + from);
        }

        private void date(ChronoLocalDate next) {
            if (next == null) return;
            if (date != null && !date.equals(next)) throw new DateTimeException("Conflict found: Fields resolved to two different dates: " + date + " " + next);
            date = next;
        }

        private void time(LocalTime next, Period more) {
            if (time != null && !time.equals(next)) throw new DateTimeException("Conflict found: Fields resolved to different times: " + time + " " + next);
            if (time != null && !excess.isZero() && !more.isZero() && !excess.equals(more)) throw new DateTimeException("Conflict found: Fields resolved to different excess periods: " + excess + " " + more);
            if (time == null || !more.isZero()) excess = more;
            time = next;
        }

        private void instant() {
            Long second = fields.get(INSTANT_SECONDS);
            if (second == null) return;
            Long offset = fields.get(OFFSET_SECONDS);
            ZoneId in = zone != null ? zone : offset != null ? ZoneOffset.ofTotalSeconds(Math.toIntExact(offset)) : null;
            if (in == null) return;
            fields.remove(INSTANT_SECONDS);
            ZonedDateTime at = ZonedDateTime.ofInstant(Instant.ofEpochSecond(second), in);
            date(at.toLocalDate());
            put(INSTANT_SECONDS, SECOND_OF_DAY, at.toLocalTime().toSecondOfDay());
            put(INSTANT_SECONDS, OFFSET_SECONDS, at.getOffset().getTotalSeconds());
        }

        /** Fields that say themselves what they mean: weeks, quarters and days that are counted in another way. */
        private void special() {
            boolean again = true;
            for (int round = 0; again && round < 50; round++) {
                again = false;
                for (TemporalField field : new ArrayList<>(fields.keySet())) {
                    if (field instanceof ChronoField || !fields.containsKey(field)) continue;
                    TemporalAccessor to = field.resolve(fields, this, style);
                    if (to instanceof ChronoZonedDateTime) to = ((ChronoZonedDateTime<?>) to).toLocalDateTime();
                    if (to instanceof ChronoLocalDateTime) {
                        time(((ChronoLocalDateTime<?>) to).toLocalTime(), Period.ZERO);
                        to = ((ChronoLocalDateTime<?>) to).toLocalDate();
                    }
                    if (to instanceof ChronoLocalDate) date((ChronoLocalDate) to);
                    else if (to instanceof LocalTime) time((LocalTime) to, Period.ZERO);
                    else if (to != null) throw new DateTimeException("Method resolve() can only return ChronoZonedDateTime, ChronoLocalDateTime, ChronoLocalDate or LocalTime");
                    if (to != null || !fields.containsKey(field)) {
                        again = true;
                        break;
                    }
                }
            }
            if (again) throw new DateTimeException("One of the parsed fields has an incorrectly implemented resolve method");
            date(IsoChronology.INSTANCE.resolveDate(fields, style));
            time();
        }

        private void time() {
            boolean lenient = style == ResolverStyle.LENIENT;
            Long value = fields.remove(CLOCK_HOUR_OF_DAY);
            if (value != null) {
                if (style == ResolverStyle.STRICT || style == ResolverStyle.SMART && value != 0) CLOCK_HOUR_OF_DAY.checkValidValue(value);
                put(CLOCK_HOUR_OF_DAY, HOUR_OF_DAY, value == 24 ? 0 : value);
            }
            value = fields.remove(CLOCK_HOUR_OF_AMPM);
            if (value != null) {
                if (style == ResolverStyle.STRICT || style == ResolverStyle.SMART && value != 0) CLOCK_HOUR_OF_AMPM.checkValidValue(value);
                put(CLOCK_HOUR_OF_AMPM, HOUR_OF_AMPM, value == 12 ? 0 : value);
            }
            if (fields.containsKey(AMPM_OF_DAY) && fields.containsKey(HOUR_OF_AMPM)) {
                long half = fields.remove(AMPM_OF_DAY), hour = fields.remove(HOUR_OF_AMPM);
                if (!lenient) {
                    AMPM_OF_DAY.checkValidValue(half);
                    HOUR_OF_AMPM.checkValidValue(hour);
                }
                put(AMPM_OF_DAY, HOUR_OF_DAY, Math.addExact(Math.multiplyExact(half, 12L), hour));
            }
            value = fields.remove(NANO_OF_DAY);
            if (value != null) {
                if (!lenient) NANO_OF_DAY.checkValidValue(value);
                put(NANO_OF_DAY, HOUR_OF_DAY, value / 3600000000000L);
                put(NANO_OF_DAY, MINUTE_OF_HOUR, value / 60000000000L % 60);
                put(NANO_OF_DAY, SECOND_OF_MINUTE, value / 1000000000 % 60);
                put(NANO_OF_DAY, NANO_OF_SECOND, value % 1000000000);
            }
            divide(MICRO_OF_DAY, 1000000L, SECOND_OF_DAY, MICRO_OF_SECOND);
            divide(MILLI_OF_DAY, 1000L, SECOND_OF_DAY, MILLI_OF_SECOND);
            value = fields.remove(SECOND_OF_DAY);
            if (value != null) {
                if (!lenient) SECOND_OF_DAY.checkValidValue(value);
                put(SECOND_OF_DAY, HOUR_OF_DAY, value / 3600);
                put(SECOND_OF_DAY, MINUTE_OF_HOUR, value / 60 % 60);
                put(SECOND_OF_DAY, SECOND_OF_MINUTE, value % 60);
            }
            divide(MINUTE_OF_DAY, 60L, HOUR_OF_DAY, MINUTE_OF_HOUR);
            value = fields.get(NANO_OF_SECOND);
            if (value != null) {
                if (!lenient) NANO_OF_SECOND.checkValidValue(value);
                Long micros = fields.get(MICRO_OF_SECOND), millis = fields.get(MILLI_OF_SECOND);
                if (micros != null) {
                    if (!lenient) MICRO_OF_SECOND.checkValidValue(micros);
                    value = micros * 1000 + value % 1000;
                    put(MICRO_OF_SECOND, NANO_OF_SECOND, value);
                    fields.remove(MICRO_OF_SECOND);
                }
                if (millis != null) {
                    if (!lenient) MILLI_OF_SECOND.checkValidValue(millis);
                    put(MILLI_OF_SECOND, NANO_OF_SECOND, millis * 1000000 + value % 1000000);
                    fields.remove(MILLI_OF_SECOND);
                }
            }
            if (fields.containsKey(HOUR_OF_DAY) && fields.containsKey(MINUTE_OF_HOUR) && fields.containsKey(SECOND_OF_MINUTE) && fields.containsKey(NANO_OF_SECOND)) {
                time(fields.remove(HOUR_OF_DAY), fields.remove(MINUTE_OF_HOUR), fields.remove(SECOND_OF_MINUTE), fields.remove(NANO_OF_SECOND));
            }
        }

        private void divide(ChronoField all, long size, ChronoField high, ChronoField low) {
            Long value = fields.remove(all);
            if (value == null) return;
            if (style != ResolverStyle.LENIENT) all.checkValidValue(value);
            put(all, high, value / size);
            put(all, low, value % size);
        }

        /** A time of which only the larger fields are known. */
        private void pieces() {
            if (time != null) return;
            if (fields.containsKey(MILLI_OF_SECOND)) {
                long millis = fields.remove(MILLI_OF_SECOND);
                Long micros = fields.get(MICRO_OF_SECOND);
                if (micros != null) {
                    long all = millis * 1000 + micros % 1000;
                    put(MILLI_OF_SECOND, MICRO_OF_SECOND, all);
                    fields.remove(MICRO_OF_SECOND);
                    fields.put(NANO_OF_SECOND, all * 1000);
                } else {
                    fields.put(NANO_OF_SECOND, millis * 1000000);
                }
            } else if (fields.containsKey(MICRO_OF_SECOND)) {
                fields.put(NANO_OF_SECOND, fields.remove(MICRO_OF_SECOND) * 1000);
            }
            Long hour = fields.get(HOUR_OF_DAY);
            if (hour != null) {
                Long minute = fields.get(MINUTE_OF_HOUR), second = fields.get(SECOND_OF_MINUTE), nano = fields.get(NANO_OF_SECOND);
                if (minute == null && (second != null || nano != null) || minute != null && second == null && nano != null) return;
                time(hour, minute == null ? 0 : minute, second == null ? 0 : second, nano == null ? 0 : nano);
                for (TemporalField field : new TemporalField[] {HOUR_OF_DAY, MINUTE_OF_HOUR, SECOND_OF_MINUTE, NANO_OF_SECOND}) fields.remove(field);
            }
            if (style == ResolverStyle.LENIENT) return;
            for (Map.Entry<TemporalField, Long> entry : fields.entrySet()) {
                if (entry.getKey() instanceof ChronoField && entry.getKey().isTimeBased()) ((ChronoField) entry.getKey()).checkValidValue(entry.getValue());
            }
        }

        private void time(long hour, long minute, long second, long nano) {
            if (style == ResolverStyle.LENIENT) {
                long all = Math.addExact(Math.addExact(Math.multiplyExact(hour, 3600000000000L), Math.multiplyExact(minute, 60000000000L)), Math.addExact(Math.multiplyExact(second, 1000000000L), nano));
                time(LocalTime.ofNanoOfDay(Math.floorMod(all, 86400000000000L)), Period.ofDays((int) Math.floorDiv(all, 86400000000000L)));
                return;
            }
            int m = MINUTE_OF_HOUR.checkValidIntValue(minute), n = NANO_OF_SECOND.checkValidIntValue(nano);
            if (style == ResolverStyle.SMART && hour == 24 && m == 0 && second == 0 && n == 0) time(LocalTime.MIDNIGHT, Period.ofDays(1));
            else time(LocalTime.of(HOUR_OF_DAY.checkValidIntValue(hour), m, SECOND_OF_MINUTE.checkValidIntValue(second), n), Period.ZERO);
        }

        private void check() {
            if (date != null) check(date);
            if (time == null) return;
            check(time);
            if (date != null && !fields.isEmpty()) check(date.atTime(time));
        }

        /** Whatever else the text said has to be true as well. */
        private void check(TemporalAccessor of) {
            for (Iterator<Map.Entry<TemporalField, Long>> all = fields.entrySet().iterator(); all.hasNext(); ) {
                Map.Entry<TemporalField, Long> entry = all.next();
                TemporalField field = entry.getKey();
                if (!of.isSupported(field)) continue;
                long is;
                try {
                    is = of.getLong(field);
                } catch (RuntimeException e) {
                    continue;
                }
                long said = entry.getValue();
                if (is != said) throw new DateTimeException("Conflict found: Field " + field + " " + is + " differs from " + field + " " + said + " derived from " + of);
                all.remove();
            }
        }

        public String toString() {
            StringBuilder out = new StringBuilder(64).append(fields).append(',').append(IsoChronology.INSTANCE);
            if (zone != null) out.append(',').append(zone);
            if (date == null && time == null) return out.toString();
            out.append(" resolved to ").append(date == null ? "" : date.toString());
            return out.append(date != null && time != null ? "T" : "").append(time == null ? "" : time.toString()).toString();
        }
    }

    private static final class Classic extends Format {
        private final DateTimeFormatter own;
        private final TemporalQuery<?> query;

        Classic(DateTimeFormatter own, TemporalQuery<?> query) {
            this.own = own;
            this.query = query;
        }

        public StringBuffer format(Object value, StringBuffer out, FieldPosition position) {
            if (!(value instanceof TemporalAccessor)) throw new IllegalArgumentException("Format target must implement TemporalAccessor");
            position.setBeginIndex(0);
            position.setEndIndex(0);
            try {
                own.formatTo((TemporalAccessor) value, out);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(e.getMessage(), e);
            }
            return out;
        }

        public Object parseObject(String text, ParsePosition position) {
            int from = position.getIndex();
            try {
                Parsed found = own.resolved(text, position);
                return query == null ? found : found.query(query);
            } catch (RuntimeException e) {
                position.setIndex(from);
                if (position.getErrorIndex() < 0) position.setErrorIndex(from);
                return null;
            }
        }
    }
}
