// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.zone.ZoneRules;

/** A fixed distance to Greenwich. The rules of summer times are not known here. */
public abstract class TimeZone implements java.io.Serializable, Cloneable {
    public static final int SHORT = 0;
    public static final int LONG = 1;

    private static TimeZone chosen;
    private String id;

    public static TimeZone getDefault() {
        if (chosen == null) {
            int minutes = petrel.Host.ahead();
            chosen = new SimpleTimeZone(minutes * 60000, minutes == 0 ? "UTC" : "GMT" + text(minutes, true));
        }
        return chosen;
    }

    public static void setDefault(TimeZone zone) { chosen = zone; }

    static String text(int minutes, boolean colon) {
        int size = Math.abs(minutes);
        String rest = (size / 60 < 10 ? "0" : "") + size / 60 + (colon ? ":" : "") + (size % 60 < 10 ? "0" : "") + size % 60;
        return (minutes < 0 ? "-" : "+") + rest;
    }

    public static TimeZone getTimeZone(String id) {
        int minutes = 0;
        if (id.startsWith("GMT") && id.length() > 3) {
            String digits = id.substring(4).replace(":", "");
            try {
                int value = Integer.parseInt(digits);
                minutes = digits.length() > 2 ? value / 100 * 60 + value % 100 : value * 60;
            } catch (NumberFormatException e) {
                return new SimpleTimeZone(0, "GMT");
            }
            if (id.charAt(3) == '-') minutes = -minutes;
            return new SimpleTimeZone(minutes * 60000, "GMT" + text(minutes, true));
        }
        if (id.equals(getDefault().id)) return (TimeZone) chosen.clone();
        ZoneRules rules = id.equals("UTC") || id.equals("GMT") ? null : ZoneRules.petrelNamed(id);
        return rules == null ? new SimpleTimeZone(0, id.equals("UTC") ? id : "GMT") : new Place(id, rules);
    }

    public static TimeZone getTimeZone(ZoneId zone) {
        String id = zone.getId();
        return getTimeZone(id.equals("Z") ? "UTC" : id.startsWith("+") || id.startsWith("-") ? "GMT" + id : id.startsWith("UTC") && id.length() > 3 ? "GMT" + id.substring(3) : id);
    }

    public ZoneId toZoneId() {
        try {
            return ZoneId.of(id);
        } catch (java.time.DateTimeException e) {
            return ZoneId.ofOffset("GMT", java.time.ZoneOffset.ofTotalSeconds(getRawOffset() / 1000));
        }
    }

    public static String[] getAvailableIDs() { return ZoneRules.petrelNames().clone(); }

    public static String[] getAvailableIDs(int offset) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (String id : ZoneRules.petrelNames()) {
            if (getTimeZone(id).getRawOffset() == offset) out.add(id);
        }
        return out.toArray(new String[0]);
    }

    /** One that is known by its name. */
    private static final class Place extends TimeZone {
        private final ZoneRules rules;

        Place(String id, ZoneRules rules) {
            setID(id);
            this.rules = rules;
        }

        public int getRawOffset() { return rules.getStandardOffset(Instant.ofEpochMilli(System.currentTimeMillis())).getTotalSeconds() * 1000; }
        public void setRawOffset(int millis) { throw new UnsupportedOperationException(); }
        public int getOffset(long time) { return rules.getOffset(Instant.ofEpochMilli(time)).getTotalSeconds() * 1000; }

        public int getOffset(int era, int year, int month, int day, int weekday, int millis) {
            long local = java.time.LocalDate.of(era == 0 ? 1 - year : year, month + 1, day).toEpochDay() * 86400000 + millis;
            return getOffset(local - getRawOffset());
        }

        public boolean useDaylightTime() { return rules.nextTransition(Instant.ofEpochMilli(System.currentTimeMillis())) != null; }
        public boolean observesDaylightTime() { return useDaylightTime(); }
        public boolean inDaylightTime(Date date) { return rules.isDaylightSavings(Instant.ofEpochMilli(date.getTime())); }
        public int getDSTSavings() { return useDaylightTime() ? 3600000 : 0; }
        public Object clone() { return new Place(getID(), rules); }
        public boolean hasSameRules(TimeZone other) { return other instanceof Place && rules.equals(((Place) other).rules); }
    }

    public String getID() { return id; }
    public void setID(String id) { this.id = id; }
    public abstract int getRawOffset();
    public abstract void setRawOffset(int millis);
    public int getOffset(long time) { return getRawOffset(); }
    public int getOffset(int era, int year, int month, int day, int weekday, int millis) { return getRawOffset(); }
    public boolean useDaylightTime() { return false; }
    public boolean inDaylightTime(Date date) { return false; }
    public boolean observesDaylightTime() { return false; }
    public int getDSTSavings() { return 0; }
    public String getDisplayName() { return id; }
    public String getDisplayName(Locale locale) { return id; }
    public String getDisplayName(boolean summer, int style) { return id; }
    public String getDisplayName(boolean summer, int style, Locale locale) { return id; }
    public boolean hasSameRules(TimeZone other) { return other != null && other.getRawOffset() == getRawOffset(); }
    public int hashCode() { return getRawOffset(); }
    public boolean equals(Object other) { return other instanceof TimeZone && ((TimeZone) other).id.equals(id) && hasSameRules((TimeZone) other); }

    public Object clone() {
        return new SimpleTimeZone(getRawOffset(), id);
    }
}
