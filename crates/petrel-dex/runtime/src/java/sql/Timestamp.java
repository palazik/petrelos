// SPDX-License-Identifier: GPL-3.0-or-later
package java.sql;

/** A time that knows billionths of a second. */
public class Timestamp extends java.util.Date {
    private int nanos;

    public Timestamp(long time) { super(Math.floorDiv(time, 1000L) * 1000); nanos = (int) Math.floorMod(time, 1000L) * 1000000; }

    @Deprecated public Timestamp(int year, int month, int day, int hour, int minute, int second, int nano) {
        super(year, month, day, hour, minute, second);
        setNanos(nano);
    }

    public static Timestamp valueOf(String text) {
        String s = text == null ? "" : text.trim();
        int gap = s.indexOf(' ');
        if (gap < 0) throw new IllegalArgumentException("Timestamp format must be yyyy-mm-dd hh:mm:ss[.fffffffff]");
        try {
            String[] day = s.substring(0, gap).split("-", -1), time = s.substring(gap + 1).trim().split(":", -1);
            int dot = time[2].indexOf('.'), nano = 0;
            if (dot >= 0) {
                String rest = time[2].substring(dot + 1);
                if (rest.isEmpty() || rest.length() > 9) throw new IllegalArgumentException("Timestamp format must be yyyy-mm-dd hh:mm:ss[.fffffffff]");
                nano = Integer.parseInt((rest + "00000000").substring(0, 9));
                time[2] = time[2].substring(0, dot);
            }
            if (day.length != 3 || time.length != 3 || day[0].length() != 4) throw new IllegalArgumentException("Timestamp format must be yyyy-mm-dd hh:mm:ss[.fffffffff]");
            return new Timestamp(Integer.parseInt(day[0]) - 1900, Integer.parseInt(day[1]) - 1, Integer.parseInt(day[2]), Integer.parseInt(time[0]), Integer.parseInt(time[1]), Integer.parseInt(time[2]), nano);
        } catch (ArrayIndexOutOfBoundsException e) {
            throw new IllegalArgumentException("Timestamp format must be yyyy-mm-dd hh:mm:ss[.fffffffff]");
        }
    }

    public static Timestamp valueOf(java.time.LocalDateTime t) { return new Timestamp(t.getYear() - 1900, t.getMonthValue() - 1, t.getDayOfMonth(), t.getHour(), t.getMinute(), t.getSecond(), t.getNano()); }

    public static Timestamp from(java.time.Instant t) {
        Timestamp out = new Timestamp(Math.multiplyExact(t.getEpochSecond(), 1000L));
        out.nanos = t.getNano();
        return out;
    }

    public java.time.LocalDateTime toLocalDateTime() { return java.time.LocalDateTime.of(getYear() + 1900, getMonth() + 1, getDate(), getHours(), getMinutes(), getSeconds(), nanos); }
    public java.time.Instant toInstant() { return java.time.Instant.ofEpochSecond(Math.floorDiv(super.getTime(), 1000L), nanos); }
    public int getNanos() { return nanos; }

    public void setNanos(int now) {
        if (now < 0 || now > 999999999) throw new IllegalArgumentException("nanos > 999999999 or < 0");
        nanos = now;
    }

    public long getTime() { return super.getTime() + nanos / 1000000; }

    public void setTime(long time) {
        super.setTime(Math.floorDiv(time, 1000L) * 1000);
        nanos = (int) Math.floorMod(time, 1000L) * 1000000;
    }

    public boolean equals(Timestamp other) { return other != null && getTime() == other.getTime() && nanos == other.nanos; }
    public boolean equals(Object other) { return other instanceof Timestamp && equals((Timestamp) other); }
    public int hashCode() { return super.hashCode(); }
    public boolean before(Timestamp other) { return compareTo(other) < 0; }
    public boolean after(Timestamp other) { return compareTo(other) > 0; }

    public int compareTo(Timestamp other) {
        int out = Long.compare(getTime(), other.getTime());
        return out != 0 ? out : Integer.compare(nanos, other.nanos);
    }

    public int compareTo(java.util.Date other) { return compareTo(other instanceof Timestamp ? (Timestamp) other : new Timestamp(other.getTime())); }

    public String toString() {
        String rest = String.format(java.util.Locale.ROOT, "%09d", nanos);
        int end = 9;
        while (end > 1 && rest.charAt(end - 1) == '0') end--;
        return String.format(java.util.Locale.ROOT, "%04d-%02d-%02d %02d:%02d:%02d.", getYear() + 1900, getMonth() + 1, getDate(), getHours(), getMinutes(), getSeconds()) + rest.substring(0, end);
    }
}
