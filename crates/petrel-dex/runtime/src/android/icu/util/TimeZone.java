// SPDX-License-Identifier: GPL-3.0-or-later
package android.icu.util;

/** As in `java.util`. */
public class TimeZone implements java.io.Serializable, Cloneable {
    private final java.util.TimeZone own;

    private TimeZone(java.util.TimeZone own) { this.own = own; }
    public static TimeZone getTimeZone(String id) { return new TimeZone(java.util.TimeZone.getTimeZone(id)); }
    public static TimeZone getDefault() { return new TimeZone(java.util.TimeZone.getDefault()); }
    public static String[] getAvailableIDs() { return java.util.TimeZone.getAvailableIDs(); }
    public String getID() { return own.getID(); }
    public int getOffset(long time) { return own.getOffset(time); }
    public int getRawOffset() { return own.getRawOffset(); }
    public boolean useDaylightTime() { return own.useDaylightTime(); }
    public boolean inDaylightTime(java.util.Date date) { return own.inDaylightTime(date); }
    public final String getDisplayName() { return own.getDisplayName(); }
    public java.util.TimeZone petrelOwn() { return own; }
    public boolean equals(Object other) { return other instanceof TimeZone && own.equals(((TimeZone) other).own); }
    public int hashCode() { return own.hashCode(); }
}
