// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import static java.time.temporal.ChronoField.*;

import java.time.*;
import java.time.chrono.*;
import java.time.format.*;
import java.time.temporal.*;
import java.time.zone.*;
import java.util.*;
import java.util.function.Supplier;

/** Dates, times and zones. A real JDK runs the same code for the text to compare with. */
public class Times implements Runnable {
    private static final String[] PATTERNS = {"yyyy-MM-dd HH:mm:ss.SSS", "EEE, d MMM uuuu", "EEEE dd MMMM yy", "h:mm a", "hh:mm:ss a", "KK:k:kk", "D DDD", "G y", "GGGG yyyyy",
            "QQQ q QQ QQQQ", "w ww W YYYY YY", "e c eee ccc", "MMMMM EEEEE", "n N A", "SSSSSS", "ppppd|pppH", "'it''s' yyyy", "XXX xxx ZZZZZ Z x X XXXXX", "O OOOO", "VV", "[VV][XXX] uuuu", "L LL LLL LLLL", "F", "yyyyMMddHHmmssSSS", "u'-W'w", "g"};
    private static final String[] ZONES = {"UTC", "GMT", "Z", "+05:30", "-03:00", "Europe/Berlin", "America/New_York", "Asia/Kolkata", "Europe/Dublin", "Australia/Lord_Howe", "America/Sao_Paulo", "Pacific/Apia", "Africa/Cairo", "UTC+03:00", "GMT-2", "Asia/Ashgabat", "America/St_Johns", "Europe/London", "Asia/Gaza"};

    private final StringBuilder out = new StringBuilder();
    private int sum;
    /** Every single answer, to find the one that differs. */
    private boolean all;

    private void say(Object text) { out.append(text).append('\n'); }

    /** What comes of something, or what goes wrong. */
    private static String of(Supplier<?> what) {
        try {
            Object found = what.get();
            if (found instanceof TemporalAccessor && found.toString().startsWith("{")) return fields((TemporalAccessor) found);
            return found instanceof Object[] ? Arrays.toString((Object[]) found) : String.valueOf(found);
        } catch (DateTimeException | ArithmeticException | IllegalArgumentException | IllegalStateException | ClassCastException e) {
            return e.getClass().getSimpleName() + (e instanceof ClassCastException ? "" : ": " + e.getMessage());
        }
    }

    /** What a text says, in an order that does not depend on a hash. */
    private static String fields(TemporalAccessor of) {
        StringBuilder out = new StringBuilder();
        for (TemporalField field : FIELDS) {
            if (of.isSupported(field)) out.append(field).append('=').append(of.getLong(field)).append(' ');
        }
        return out.append(of.query(TemporalQueries.zone())).append(of.query(TemporalQueries.localDate())).append(of.query(TemporalQueries.localTime())).append(of.query(DateTimeFormatter.parsedExcessDays())).toString();
    }

    private void tell(Supplier<?> what) { say(of(what)); }

    private void count(String name, Supplier<?> what) {
        String text = of(what);
        sum = sum * 31 + text.hashCode();
        if (all) say(name + " = " + text);
    }

    private void done(String name) {
        say(name + " " + sum);
        sum = 0;
    }

    private void some() {
        LocalDate day = LocalDate.of(2024, 2, 29);
        say(day + " " + day.plusYears(1) + " " + day.plusMonths(12) + " " + day.minusDays(60) + " " + day.getDayOfWeek() + " " + day.isLeapYear() + " " + day.lengthOfMonth());
        tell(() -> LocalDate.of(2023, 2, 29));
        tell(() -> LocalDate.of(2023, 4, 31));
        tell(() -> LocalDate.of(2023, 13, 1));
        say(Period.between(LocalDate.of(2000, 1, 31), day) + " " + ChronoUnit.DAYS.between(LocalDate.EPOCH, day) + " " + day.datesUntil(day.plusDays(3)).count());
        say(day.with(TemporalAdjusters.lastInMonth(DayOfWeek.FRIDAY)) + " " + day.with(TemporalAdjusters.next(DayOfWeek.THURSDAY)) + " " + day.with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY)) + " " + day.with(TemporalAdjusters.lastDayOfYear()));
        LocalTime time = LocalTime.of(23, 59, 30);
        say(time + " " + time.plusMinutes(1) + " " + time.truncatedTo(ChronoUnit.HOURS) + " " + LocalTime.NOON + " " + LocalTime.of(1, 2, 3, 4000) + " " + time.toSecondOfDay());
        say(Duration.ofSeconds(3725, 5000000) + " " + Duration.ofMillis(-1500) + " " + Duration.parse("P1DT2H-3M4.5S") + " " + Duration.between(time, LocalTime.NOON) + " " + Duration.ofDays(2).dividedBy(7));
        tell(() -> Duration.parse("PT"));
        tell(() -> Period.parse("P1Y2M3W4D").normalized() + " " + Period.parse("-P1M"));
        ZoneId berlin = ZoneId.of("Europe/Berlin");
        say(ZonedDateTime.of(2024, 3, 31, 2, 30, 0, 0, berlin) + " " + ZonedDateTime.of(2024, 10, 27, 2, 30, 0, 0, berlin) + " " + ZonedDateTime.of(2024, 10, 27, 2, 30, 0, 0, berlin).plusHours(1));
        say(berlin.getRules().getTransition(LocalDateTime.of(2050, 3, 27, 2, 30)) + " " + berlin.getRules().nextTransition(Instant.EPOCH) + " " + berlin.getRules().isDaylightSavings(Instant.ofEpochSecond(1720000000)));
        tell(() -> ZoneId.of("Europe/Nowhere"));
        tell(() -> ZoneId.of("a b"));
        tell(() -> ZoneOffset.of("+19:00"));
        say(Instant.ofEpochMilli(1700000000123L) + " " + Instant.parse("2024-01-01T00:00:00+02:00") + " " + Instant.MAX + " " + Instant.MIN + " " + Instant.ofEpochSecond(0, 1));
        tell(() -> LocalDate.parse("2024-1-5"));
        tell(() -> LocalDateTime.parse("2024-01-05T10:15:30.5x"));
        tell(() -> LocalDate.parse("32/01/2024", DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        tell(() -> LocalDate.parse("31/02/2024", DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)));
        tell(() -> LocalTime.parse("24:00", DateTimeFormatter.ofPattern("HH:mm")));
        tell(() -> LocalTime.parse("7:05 pm", new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("h:mm a").toFormatter(Locale.US)));
        tell(() -> DateTimeFormatter.ofPattern("yyyy bb"));
        tell(() -> DateTimeFormatter.ofPattern("dd/MM", Locale.US).format(LocalTime.NOON));
        say(DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.of(2024, 1, 5, 3, 4, 5, 0, ZoneOffset.ofHours(2))) + " " + ZonedDateTime.parse("Fri, 5 Jan 2024 03:04:05 GMT", DateTimeFormatter.RFC_1123_DATE_TIME));
        say(DateTimeFormatter.ISO_WEEK_DATE.format(day) + " " + DateTimeFormatter.ISO_ORDINAL_DATE.format(day) + " " + DateTimeFormatter.BASIC_ISO_DATE.format(day) + " " + LocalDate.parse("2024-W09-4", DateTimeFormatter.ISO_WEEK_DATE) + " " + LocalDate.parse("2024-060", DateTimeFormatter.ISO_ORDINAL_DATE));
        for (FormatStyle style : FormatStyle.values()) say(DateTimeFormatter.ofLocalizedDate(style).withLocale(Locale.US).format(day));
        say(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(Locale.US).format(day.atTime(15, 4)).replace('\u202f', ' '));
        say(Month.MAY.getDisplayName(TextStyle.FULL, Locale.US) + DayOfWeek.MONDAY.getDisplayName(TextStyle.SHORT, Locale.US) + Month.JANUARY.minus(1) + DayOfWeek.SUNDAY.plus(1) + Month.of(2).maxLength());
        say(Year.of(2024).atDay(366) + " " + YearMonth.of(2024, 2).atEndOfMonth() + " " + YearMonth.parse("2024-11").plusMonths(3) + " " + MonthDay.parse("--02-29").atYear(2023) + " " + Year.parse("1999").plusYears(1));
        say(WeekFields.of(Locale.US) + " " + WeekFields.ISO + " " + day.get(WeekFields.ISO.weekOfWeekBasedYear()) + " " + day.get(IsoFields.QUARTER_OF_YEAR) + " " + day.getLong(JulianFields.JULIAN_DAY));
        Clock clock = Clock.fixed(Instant.ofEpochSecond(1700000000), berlin);
        say(LocalDateTime.now(clock) + " " + ZonedDateTime.now(Clock.offset(clock, Duration.ofHours(5))) + " " + LocalDate.now(clock) + " " + clock.millis() + " " + Clock.tick(clock, Duration.ofMinutes(1)).instant());
        say(new Date(1700000000000L).toInstant() + " " + Date.from(Instant.ofEpochSecond(5)).getTime() + " " + GregorianCalendar.from(ZonedDateTime.of(2024, 7, 1, 12, 0, 0, 0, berlin)).getTimeInMillis());
        say(new DateTimeFormatterBuilder().appendPattern("yyyy-MM[-dd][ HH:mm]").toFormatter(Locale.US));
        say(LocalDate.parse("2024-05", new DateTimeFormatterBuilder().appendPattern("yyyy-MM[-dd]").parseDefaulting(DAY_OF_MONTH, 1).toFormatter(Locale.US)));
        say(DateTimeFormatter.ISO_LOCAL_DATE_TIME + " " + DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        for (String pattern : PATTERNS) say(pattern + ": " + DateTimeFormatter.ofPattern(pattern, Locale.US));
        say(DateTimeFormatter.ofPattern("uuuu", Locale.US).parse("2024"));
        TimeZone zone = TimeZone.getTimeZone("America/New_York");
        say(zone.getID() + zone.getRawOffset() + zone.useDaylightTime() + zone.inDaylightTime(new Date(1720000000000L)) + zone.toZoneId() + TimeZone.getTimeZone("Nowhere").getID() + TimeZone.getTimeZone(ZoneId.of("+03:00")).getID());
        Calendar calendar = Calendar.getInstance(zone, Locale.US);
        for (int hour = 0; hour < 5; hour++) {
            calendar.clear();
            calendar.set(2024, Calendar.MARCH, 10, hour, 30);
            say(calendar.getTimeInMillis() + " " + calendar.get(Calendar.HOUR_OF_DAY));
            calendar.clear();
            calendar.set(2024, Calendar.NOVEMBER, 3, hour, 30);
            say(calendar.getTimeInMillis() + " " + calendar.get(Calendar.DST_OFFSET));
        }
    }

    private static final TemporalUnit[] UNITS = ChronoUnit.values();
    private static final TemporalField[] FIELDS = ChronoField.values();

    private void many(int rounds, long seed) {
        Random random = new Random(seed);
        TemporalField[] special = {IsoFields.QUARTER_OF_YEAR, IsoFields.DAY_OF_QUARTER, IsoFields.WEEK_OF_WEEK_BASED_YEAR, IsoFields.WEEK_BASED_YEAR, WeekFields.ISO.weekOfMonth(), WeekFields.ISO.weekOfYear(),
                WeekFields.SUNDAY_START.weekOfWeekBasedYear(), WeekFields.SUNDAY_START.dayOfWeek(), WeekFields.of(DayOfWeek.SATURDAY, 3).weekOfMonth(), WeekFields.of(DayOfWeek.SATURDAY, 3).weekOfYear(), JulianFields.RATA_DIE};
        DateTimeFormatter[] forms = new DateTimeFormatter[PATTERNS.length];
        for (int i = 0; i < forms.length; i++) forms[i] = DateTimeFormatter.ofPattern(PATTERNS[i], Locale.US);
        DateTimeFormatter[] iso = {DateTimeFormatter.ISO_DATE, DateTimeFormatter.ISO_DATE_TIME, DateTimeFormatter.ISO_INSTANT, DateTimeFormatter.ISO_WEEK_DATE, DateTimeFormatter.ISO_TIME, DateTimeFormatter.BASIC_ISO_DATE, DateTimeFormatter.ISO_OFFSET_DATE_TIME, DateTimeFormatter.ISO_ZONED_DATE_TIME};
        for (int n = 0; n < rounds; n++) {
            long second = random.nextInt(4) == 0 ? (random.nextLong() >> 20) : 86400L * 366 * random.nextInt(100) + random.nextInt(86400 * 366);
            if (second < 0 && second > -5000000000L) second = -second;
            int nano = random.nextInt(3) == 0 ? 0 : random.nextInt(1000) * (random.nextBoolean() ? 1000000 : 1);
            ZoneId zone = ZoneId.of(ZONES[random.nextInt(ZONES.length)]);
            // Older times are only known roughly.
            if (second < 0) zone = ZoneOffset.ofHours(random.nextInt(5));
            ZonedDateTime at = ZonedDateTime.ofInstant(Instant.ofEpochSecond(second, nano), zone), other = at.plusSeconds(random.nextInt() * (long) random.nextInt(50));
            if (second >= 0 && other.toEpochSecond() < 0) other = at;
            Temporal[] kinds = {at, at.toLocalDateTime(), at.toLocalDate(), at.toLocalTime(), at.toOffsetDateTime(), at.toInstant(), YearMonth.from(at), Year.from(at), at.toOffsetDateTime().toOffsetTime()};
            Temporal[] ends = {other, other.toLocalDateTime(), other.toLocalDate(), other.toLocalTime(), other.toOffsetDateTime(), other.toInstant(), YearMonth.from(other), Year.from(other), other.toOffsetDateTime().toOffsetTime()};
            int kind = random.nextInt(kinds.length);
            Temporal it = kinds[kind], end = ends[kind];
            // Java counts many half days wrongly.
            TemporalUnit some = UNITS[random.nextInt(UNITS.length)], unit = some == ChronoUnit.HALF_DAYS ? ChronoUnit.HOURS : some;
            TemporalField field = random.nextInt(4) == 0 ? special[random.nextInt(special.length)] : FIELDS[random.nextInt(FIELDS.length)];
            long count = random.nextInt(random.nextInt(5) == 0 ? 2000000 : 70) - 10;
            String name = it + " ";
            // What a JDK says about the years after 2037 in Gaza has changed with its tables.
            count(name, () -> it);
            count(name + "+" + count + unit, () -> it.plus(count, unit));
            count(name + "-" + count + unit, () -> it.minus(count, unit));
            count(name + "to " + end + unit, () -> it.until(end, unit));
            count(name + field, () -> it.getLong(field) + " " + it.range(field));
            count(name + field + ":=" + count, () -> it.with(field, count));
            count(name + "is", () -> it.isSupported(unit) + " " + it.isSupported(field) + " " + it.hashCode() * 0);
            DateTimeFormatter form = random.nextInt(4) == 0 ? iso[random.nextInt(iso.length)] : forms[random.nextInt(forms.length)];
            String text = of(() -> form.format(it));
            count(name + form, () -> text);
            if (text.indexOf("Exception") < 0) count(text + " by " + form, () -> form.parse(text));
            count(name + "between", () -> Duration.between(it, end));
            if (kind == 2) count(name + "until " + end, () -> ((LocalDate) it).until((LocalDate) end));
            LocalDateTime local = at.toLocalDateTime();
            ZoneRules rules = zone.getRules();
            count(name + "rules", () -> rules.getValidOffsets(local) + " " + rules.getOffset(at.toInstant()) + " " + rules.getTransition(local) + rules.nextTransition(at.toInstant()));
            // Something in the text is changed.
            if (!text.isEmpty()) {
                int place = random.nextInt(text.length());
                String broken = text.substring(0, place) + "0123 -+:Z".charAt(random.nextInt(10) % 9) + text.substring(place + random.nextInt(2));
                DateTimeFormatter as = random.nextInt(3) == 0 ? form.withResolverStyle(ResolverStyle.values()[random.nextInt(3)]) : form;
                count(broken + " by " + as.getResolverStyle() + as, () -> as.parse(broken));
            }
            if (n % 500 == 499) done("until " + (n + 1));
        }
    }

    public void run() {
        some();
        many(500, 4);
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Times times = new Times();
        if (args.length == 0) {
            times.run();
        } else {
            times.all = true;
            times.many(Integer.parseInt(args[0]), Long.parseLong(args[1]));
        }
        System.out.print(times);
    }
}
