// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** The calendar that most of the world uses, as if it had always been used. */
public class GregorianCalendar extends Calendar {
    public static final int BC = 0;
    public static final int AD = 1;
    private static final long DAY = 86400000L;

    public GregorianCalendar() {
        setTimeInMillis(System.currentTimeMillis());
    }

    public GregorianCalendar(TimeZone zone) {
        this(zone, Locale.getDefault());
    }

    public GregorianCalendar(Locale locale) {
        this(TimeZone.getDefault(), locale);
    }

    public GregorianCalendar(TimeZone zone, Locale locale) {
        super(zone, locale);
        setTimeInMillis(System.currentTimeMillis());
    }

    public GregorianCalendar(int year, int month, int day) {
        this(year, month, day, 0, 0, 0);
    }

    public GregorianCalendar(int year, int month, int day, int hour, int minute) {
        this(year, month, day, hour, minute, 0);
    }

    public GregorianCalendar(int year, int month, int day, int hour, int minute, int second) {
        clear();
        set(year, month, day, hour, minute, second);
    }

    public boolean isLeapYear(int year) {
        return year % 4 == 0 && (year % 100 != 0 || year % 400 == 0);
    }

    /** Days since 1970. Years here begin in March, so that the odd day comes last. */
    private static long day(long year, int month, int day) {
        long months = year * 12 + month - 2;
        long y = Math.floorDiv(months, 12L);
        int m = (int) Math.floorMod(months, 12L);
        return y * 365 + Math.floorDiv(y, 4L) - Math.floorDiv(y, 100L) + Math.floorDiv(y, 400L) + (153 * m + 2) / 5 + day - 719469;
    }

    private int daysInMonth(int year, int month) {
        return (int) (day(year, month + 1, 1) - day(year, month, 1));
    }

    private static int weekday(long day) {
        return (int) Math.floorMod(day + 4, 7L) + 1;
    }

    /** The number of the week of a day that is so many days into a year or a month. */
    private int week(int into, int weekday) {
        int first = Math.floorMod(weekday - getFirstDayOfWeek() - into, 7);
        int week = (into + first) / 7;
        return 7 - first >= getMinimalDaysInFirstWeek() ? week + 1 : week;
    }

    protected void computeFields() {
        long local = time + getTimeZone().getOffset(time);
        long days = Math.floorDiv(local, DAY);
        int millis = (int) Math.floorMod(local, DAY);
        // Of 400 years each has as many days as the others.
        long shifted = days + 719468;
        long era = Math.floorDiv(shifted, 146097L);
        int of = (int) Math.floorMod(shifted, 146097L);
        int y = (of - of / 1460 + of / 36524 - of / 146096) / 365;
        int rest = of - (365 * y + y / 4 - y / 100);
        int m = (5 * rest + 2) / 153;
        int month = m < 10 ? m + 2 : m - 10;
        int year = (int) (y + era * 400) + (month < 2 ? 1 : 0);
        int day = rest - (153 * m + 2) / 5 + 1;
        int into = (int) (days - day(year, 0, 1));
        int weekday = weekday(days);
        fields[ERA] = year > 0 ? AD : BC;
        fields[YEAR] = year > 0 ? year : 1 - year;
        fields[MONTH] = month;
        fields[DATE] = day;
        fields[DAY_OF_YEAR] = into + 1;
        fields[DAY_OF_WEEK] = weekday;
        fields[DAY_OF_WEEK_IN_MONTH] = (day - 1) / 7 + 1;
        fields[WEEK_OF_MONTH] = week(day - 1, weekday);
        int week = week(into, weekday);
        int length = isLeapYear(year) ? 366 : 365;
        if (week == 0) {
            int before = isLeapYear(year - 1) ? 366 : 365;
            week = week(into + before, weekday);
        } else if (week >= 52) {
            int next = Math.floorMod(weekday - getFirstDayOfWeek() + length - into, 7);
            if (length - into <= 7 - 0 && length - into + next <= 7 && next >= 0) {
                int inNext = 7 - next;
                if (next > 0 && inNext >= getMinimalDaysInFirstWeek()) week = 1;
            }
        }
        fields[WEEK_OF_YEAR] = week;
        fields[HOUR_OF_DAY] = millis / 3600000;
        fields[AM_PM] = millis >= DAY / 2 ? PM : AM;
        fields[HOUR] = fields[HOUR_OF_DAY] % 12;
        fields[MINUTE] = millis / 60000 % 60;
        fields[SECOND] = millis / 1000 % 60;
        fields[MILLISECOND] = millis % 1000;
        fields[ZONE_OFFSET] = getTimeZone().getRawOffset();
        fields[DST_OFFSET] = getTimeZone().getOffset(time) - fields[ZONE_OFFSET];
    }

    private int latest(int... which) {
        int best = which[0];
        for (int field : which) if (stamps[field] > stamps[best]) best = field;
        return best;
    }

    protected void computeTime() {
        if (!isLenient()) {
            for (int i = 0; i < FIELD_COUNT; i++) {
                if (stamps[i] > 1 && (fields[i] < getMinimum(i) || fields[i] > getMaximum(i))) {
                    throw new IllegalArgumentException("a field of the date is out of range");
                }
            }
        }
        int year = stamps[YEAR] == 0 ? 1970 : fields[YEAR];
        if (stamps[ERA] > 0 && fields[ERA] == BC) year = 1 - year;
        long days;
        int by = latest(DATE, MONTH, DAY_OF_YEAR, WEEK_OF_YEAR, WEEK_OF_MONTH, DAY_OF_WEEK_IN_MONTH, DAY_OF_WEEK);
        if (by == DAY_OF_WEEK) {
            by = latest(DATE, WEEK_OF_YEAR, WEEK_OF_MONTH, DAY_OF_WEEK_IN_MONTH);
            // A new weekday means the same week, whatever its days were.
            if (by == DATE || stamps[by] <= 1) by = stamps[WEEK_OF_MONTH] > 0 || stamps[WEEK_OF_YEAR] == 0 ? WEEK_OF_MONTH : WEEK_OF_YEAR;
        }
        int weekday = stamps[DAY_OF_WEEK] == 0 ? getFirstDayOfWeek() : fields[DAY_OF_WEEK];
        if (by == DAY_OF_YEAR) {
            days = day(year, 0, 1) + fields[DAY_OF_YEAR] - 1;
        } else if (by == WEEK_OF_YEAR || by == WEEK_OF_MONTH) {
            long start = by == WEEK_OF_YEAR ? day(year, 0, 1) : day(year, fields[MONTH], 1);
            int first = Math.floorMod(weekday(start) - getFirstDayOfWeek(), 7);
            int week = fields[by] - (7 - first >= getMinimalDaysInFirstWeek() ? 1 : 0);
            days = start - first + week * 7L + Math.floorMod(weekday - getFirstDayOfWeek(), 7);
        } else if (by == DAY_OF_WEEK_IN_MONTH) {
            long start = day(year, fields[MONTH], 1);
            int nth = fields[by];
            if (nth < 0) {
                long end = day(year, fields[MONTH] + 1, 1) - 1;
                days = end - Math.floorMod(weekday(end) - weekday, 7) + (nth + 1) * 7L;
            } else {
                days = start + Math.floorMod(weekday - weekday(start), 7) + (nth - 1) * 7L;
            }
        } else {
            days = day(year, stamps[MONTH] == 0 ? 0 : fields[MONTH], stamps[DATE] == 0 ? 1 : fields[DATE]);
        }
        long hour = latest(HOUR_OF_DAY, HOUR, AM_PM) == HOUR_OF_DAY ? fields[HOUR_OF_DAY] : fields[HOUR] + 12 * fields[AM_PM];
        long local = days * DAY + hour * 3600000 + fields[MINUTE] * 60000L + fields[SECOND] * 1000L + fields[MILLISECOND];
        int offset = stamps[ZONE_OFFSET] > 1 ? fields[ZONE_OFFSET] + fields[DST_OFFSET] : ahead(local);
        time = local - offset;
    }

    /** How far a time of the clock is ahead. One that comes twice is the later one, and one that is left out is later as well. */
    private int ahead(long local) {
        TimeZone zone = getTimeZone();
        int plain = zone.getRawOffset(), offset = zone.getOffset(local - plain);
        return zone.getOffset(local - offset) == offset ? offset : plain;
    }

    public java.time.ZonedDateTime toZonedDateTime() { return java.time.ZonedDateTime.ofInstant(toInstant(), getTimeZone().toZoneId()); }

    public static GregorianCalendar from(java.time.ZonedDateTime time) {
        GregorianCalendar out = new GregorianCalendar(TimeZone.getTimeZone(time.getZone()));
        out.setFirstDayOfWeek(MONDAY);
        out.setMinimalDaysInFirstWeek(4);
        out.setTimeInMillis(time.toInstant().toEpochMilli());
        return out;
    }

    public void add(int field, int amount) {
        if (amount == 0) return;
        complete();
        if (field == YEAR || field == MONTH) {
            int year = fields[YEAR] * (fields[ERA] == BC ? -1 : 1) + (fields[ERA] == BC ? 1 : 0);
            long months = year * 12L + fields[MONTH] + (field == YEAR ? amount * 12L : amount);
            int y = (int) Math.floorDiv(months, 12L), m = (int) Math.floorMod(months, 12L);
            int day = Math.min(fields[DATE], daysInMonth(y, m));
            long millis = Math.floorMod(time + getTimeZone().getOffset(time), DAY);
            long local = day(y, m, day) * DAY + millis;
            setTimeInMillis(local - ahead(local));
            return;
        }
        long unit;
        switch (field) {
            case WEEK_OF_YEAR: case WEEK_OF_MONTH: case DAY_OF_WEEK_IN_MONTH: unit = 7 * DAY; break;
            case DATE: case DAY_OF_YEAR: case DAY_OF_WEEK: unit = DAY; break;
            case AM_PM: unit = DAY / 2; break;
            case HOUR: case HOUR_OF_DAY: unit = 3600000; break;
            case MINUTE: unit = 60000; break;
            case SECOND: unit = 1000; break;
            case MILLISECOND: unit = 1; break;
            default: throw new IllegalArgumentException();
        }
        setTimeInMillis(time + amount * unit);
    }

    public void roll(int field, boolean up) {
        complete();
        int least = getActualMinimum(field), most = getActualMaximum(field);
        int next = fields[field] + (up ? 1 : -1);
        if (field == MONTH) set(DATE, Math.min(fields[DATE], daysInMonth(fields[YEAR], Math.floorMod(next, 12))));
        set(field, next > most ? least : next < least ? most : next);
    }

    public int getMinimum(int field) {
        return field == YEAR || field == WEEK_OF_YEAR || field == DATE || field == DAY_OF_YEAR || field == DAY_OF_WEEK ? 1 : 0;
    }

    public int getMaximum(int field) {
        int[] most = {1, 292278994, 11, 53, 6, 31, 366, 7, 6, 1, 11, 23, 59, 59, 999, 50400000, 7200000};
        return most[field];
    }

    public int getActualMaximum(int field) {
        complete();
        if (field == DATE) return daysInMonth(fields[YEAR], fields[MONTH]);
        if (field == DAY_OF_YEAR) return isLeapYear(fields[YEAR]) ? 366 : 365;
        if (field == WEEK_OF_MONTH) {
            int last = daysInMonth(fields[YEAR], fields[MONTH]);
            return week(last - 1, weekday(day(fields[YEAR], fields[MONTH], last)));
        }
        if (field == WEEK_OF_YEAR) {
            GregorianCalendar end = (GregorianCalendar) clone();
            end.set(MONTH, DECEMBER);
            end.set(DATE, 31);
            if (end.get(WEEK_OF_YEAR) == 1) end.add(DATE, -7);
            return end.get(WEEK_OF_YEAR);
        }
        return getMaximum(field);
    }

    public final Date getGregorianChange() { return new Date(Long.MIN_VALUE); }
    public void setGregorianChange(Date date) {}
    public String getCalendarType() { return "gregory"; }
    public boolean isWeekDateSupported() { return true; }

    public int getWeekYear() {
        int year = get(YEAR), week = get(WEEK_OF_YEAR), month = get(MONTH);
        if (get(ERA) == BC) year = 1 - year;
        return month == JANUARY && week > 50 ? year - 1 : month == DECEMBER && week == 1 ? year + 1 : year;
    }

    public void setWeekDate(int year, int week, int day) {
        if (day < SUNDAY || day > SATURDAY) throw new IllegalArgumentException("invalid dayOfWeek: " + day);
        // The first week of a year has its January `minimalDays` in it.
        GregorianCalendar first = (GregorianCalendar) clone();
        first.setLenient(true);
        first.set(year, JANUARY, getMinimalDaysInFirstWeek());
        int back = (first.get(DAY_OF_WEEK) - getFirstDayOfWeek() + 7) % 7;
        first.add(DATE, -back + (week - 1) * 7 + (day - getFirstDayOfWeek() + 7) % 7);
        setTimeInMillis(first.getTimeInMillis());
    }

    public int getWeeksInWeekYear() {
        GregorianCalendar last = (GregorianCalendar) clone();
        last.setLenient(true);
        last.setWeekDate(getWeekYear() + 1, 1, getFirstDayOfWeek());
        last.add(DATE, -7);
        return last.get(WEEK_OF_YEAR);
    }
}
