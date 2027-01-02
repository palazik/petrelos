// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** A time as years, months and so on. */
public abstract class Calendar implements java.io.Serializable, Cloneable, Comparable<Calendar> {
    public static final int ERA = 0, YEAR = 1, MONTH = 2, WEEK_OF_YEAR = 3, WEEK_OF_MONTH = 4, DATE = 5,
        DAY_OF_MONTH = 5, DAY_OF_YEAR = 6, DAY_OF_WEEK = 7, DAY_OF_WEEK_IN_MONTH = 8, AM_PM = 9, HOUR = 10,
        HOUR_OF_DAY = 11, MINUTE = 12, SECOND = 13, MILLISECOND = 14, ZONE_OFFSET = 15, DST_OFFSET = 16,
        FIELD_COUNT = 17;
    public static final int SUNDAY = 1, MONDAY = 2, TUESDAY = 3, WEDNESDAY = 4, THURSDAY = 5, FRIDAY = 6, SATURDAY = 7;
    public static final int JANUARY = 0, FEBRUARY = 1, MARCH = 2, APRIL = 3, MAY = 4, JUNE = 5, JULY = 6, AUGUST = 7,
        SEPTEMBER = 8, OCTOBER = 9, NOVEMBER = 10, DECEMBER = 11, UNDECIMBER = 12;
    public static final int AM = 0, PM = 1, ALL_STYLES = 0, SHORT = 1, LONG = 2;

    protected int[] fields = new int[FIELD_COUNT];
    protected boolean[] isSet = new boolean[FIELD_COUNT];
    protected long time;
    protected boolean isTimeSet;
    protected boolean areFieldsSet;
    /** When each field was set. The latest ones decide. */
    final int[] stamps = new int[FIELD_COUNT];
    private int stamp = 1;
    private boolean lenient = true;
    private TimeZone zone;
    private int firstDay = SUNDAY;
    private int minimalDays = 1;

    protected Calendar() {
        this(TimeZone.getDefault(), Locale.getDefault());
    }

    protected Calendar(TimeZone zone, Locale locale) {
        this.zone = zone;
        String country = locale.getCountry();
        if (!country.isEmpty() && !"US CA JP KR TW IN BR MX".contains(country)) {
            firstDay = MONDAY;
            minimalDays = 4;
        }
    }

    public static Calendar getInstance() { return new GregorianCalendar(); }
    public static Calendar getInstance(TimeZone zone) { return new GregorianCalendar(zone); }
    public static Calendar getInstance(Locale locale) { return new GregorianCalendar(locale); }
    public static Calendar getInstance(TimeZone zone, Locale locale) { return new GregorianCalendar(zone, locale); }

    protected abstract void computeTime();
    protected abstract void computeFields();
    public abstract void add(int field, int amount);
    public abstract void roll(int field, boolean up);
    public abstract int getMinimum(int field);
    public abstract int getMaximum(int field);
    public int getGreatestMinimum(int field) { return getMinimum(field); }
    public int getLeastMaximum(int field) { return field == DATE ? 28 : getMaximum(field); }

    public void roll(int field, int amount) {
        for (; amount > 0; amount--) roll(field, true);
        for (; amount < 0; amount++) roll(field, false);
    }

    public long getTimeInMillis() {
        if (!isTimeSet) {
            computeTime();
            isTimeSet = true;
            areFieldsSet = false;
        }
        return time;
    }

    public void setTimeInMillis(long millis) {
        time = millis;
        isTimeSet = true;
        areFieldsSet = false;
    }

    public final Date getTime() { return new Date(getTimeInMillis()); }
    public final void setTime(Date date) { setTimeInMillis(date.getTime()); }

    protected void complete() {
        getTimeInMillis();
        if (areFieldsSet) return;
        computeFields();
        areFieldsSet = true;
        for (int i = 0; i < FIELD_COUNT; i++) {
            stamps[i] = 1;
            isSet[i] = true;
        }
        stamp = 2;
    }

    public int get(int field) {
        complete();
        return fields[field];
    }

    protected final int internalGet(int field) {
        return fields[field];
    }

    public void set(int field, int value) {
        if (isTimeSet && !areFieldsSet) complete();
        fields[field] = value;
        stamps[field] = stamp++;
        isSet[field] = true;
        isTimeSet = false;
    }

    public final void set(int year, int month, int day) {
        set(YEAR, year);
        set(MONTH, month);
        set(DATE, day);
    }

    public final void set(int year, int month, int day, int hour, int minute) {
        set(year, month, day);
        set(HOUR_OF_DAY, hour);
        set(MINUTE, minute);
    }

    public final void set(int year, int month, int day, int hour, int minute, int second) {
        set(year, month, day, hour, minute);
        set(SECOND, second);
    }

    public final void clear() {
        for (int i = 0; i < FIELD_COUNT; i++) clear(i);
        fields[YEAR] = 1970;
    }

    public final void clear(int field) {
        if (isTimeSet && !areFieldsSet) complete();
        fields[field] = field == DATE || field == DAY_OF_YEAR || field == ERA ? 1 : 0;
        stamps[field] = 0;
        isSet[field] = false;
        isTimeSet = areFieldsSet = false;
    }

    public final boolean isSet(int field) { return isSet[field]; }
    public final java.time.Instant toInstant() { return java.time.Instant.ofEpochMilli(getTimeInMillis()); }
    public TimeZone getTimeZone() { return zone; }

    public void setTimeZone(TimeZone zone) {
        getTimeInMillis();
        this.zone = zone;
        areFieldsSet = false;
    }

    public void setLenient(boolean lenient) { this.lenient = lenient; }
    public boolean isLenient() { return lenient; }
    public int getFirstDayOfWeek() { return firstDay; }
    public int getMinimalDaysInFirstWeek() { return minimalDays; }

    public void setFirstDayOfWeek(int day) {
        firstDay = day;
        if (isTimeSet) areFieldsSet = false;
    }

    public void setMinimalDaysInFirstWeek(int days) {
        minimalDays = days;
        if (isTimeSet) areFieldsSet = false;
    }

    public int getActualMaximum(int field) { return getMaximum(field); }
    public int getActualMinimum(int field) { return getMinimum(field); }
    public boolean before(Object other) { return other instanceof Calendar && compareTo((Calendar) other) < 0; }
    public boolean after(Object other) { return other instanceof Calendar && compareTo((Calendar) other) > 0; }
    public int compareTo(Calendar other) { return Long.compare(getTimeInMillis(), other.getTimeInMillis()); }
    public int hashCode() { return Long.hashCode(getTimeInMillis()); }

    public boolean equals(Object other) {
        return other instanceof Calendar && ((Calendar) other).getTimeInMillis() == getTimeInMillis();
    }

    public String getDisplayName(int field, int style, Locale locale) {
        java.text.DateFormatSymbols names = new java.text.DateFormatSymbols(locale);
        if (field == MONTH) return (style == LONG ? names.getMonths() : names.getShortMonths())[get(MONTH)];
        if (field == DAY_OF_WEEK) return (style == LONG ? names.getWeekdays() : names.getShortWeekdays())[get(DAY_OF_WEEK)];
        if (field == AM_PM) return names.getAmPmStrings()[get(AM_PM)];
        return null;
    }

    public Object clone() {
        Calendar copy = new GregorianCalendar(zone);
        copy.firstDay = firstDay;
        copy.minimalDays = minimalDays;
        copy.lenient = lenient;
        copy.setTimeInMillis(getTimeInMillis());
        return copy;
    }

    public String toString() {
        return "Calendar[" + getTime() + "]";
    }
    public static final int SHORT_FORMAT = 1, LONG_FORMAT = 2, NARROW_FORMAT = 4, SHORT_STANDALONE = 0x8001, LONG_STANDALONE = 0x8002, NARROW_STANDALONE = 0x8004;
    public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }
    public static Set<String> getAvailableCalendarTypes() { return Collections.singleton("gregory"); }
    public String getCalendarType() { return getClass().getName(); }
    public boolean isWeekDateSupported() { return false; }
    public int getWeekYear() { throw new UnsupportedOperationException(); }
    public void setWeekDate(int year, int week, int day) { throw new UnsupportedOperationException(); }
    public int getWeeksInWeekYear() { throw new UnsupportedOperationException(); }

    public Map<String, Integer> getDisplayNames(int field, int style, Locale locale) {
        Calendar each = (Calendar) clone();
        each.setLenient(true);
        Map<String, Integer> out = new HashMap<>();
        int[] styles = style == ALL_STYLES ? new int[] {SHORT, LONG} : new int[] {style};
        for (int value = getMinimum(field); value <= getMaximum(field); value++) {
            each.clear();
            if (field == MONTH) each.set(2000, value, 1);
            else if (field == DAY_OF_WEEK) each.set(2000, JANUARY, 1 + value);
            else each.set(field, value);
            for (int one : styles) {
                String name = each.getDisplayName(field, one, locale);
                if (name != null) out.put(name, value);
            }
        }
        return out.isEmpty() ? null : out;
    }
}
