// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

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
        if (id.equals(getDefault().id)) return chosen;
        return new SimpleTimeZone(0, id.equals("UTC") || id.equals("Etc/UTC") ? id : "GMT");
    }

    public static String[] getAvailableIDs() { return new String[] {"UTC", "GMT", getDefault().id}; }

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
