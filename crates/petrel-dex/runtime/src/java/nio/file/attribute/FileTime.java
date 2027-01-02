// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file.attribute;

import java.util.concurrent.TimeUnit;

public final class FileTime implements Comparable<FileTime> {
    private final long millis;

    private FileTime(long millis) { this.millis = millis; }
    public static FileTime fromMillis(long millis) { return new FileTime(millis); }
    public static FileTime from(long value, TimeUnit unit) { return new FileTime(unit.toMillis(value)); }
    public long toMillis() { return millis; }
    public long to(TimeUnit unit) { return unit.convert(millis, TimeUnit.MILLISECONDS); }
    public int compareTo(FileTime other) { return Long.compare(millis, other.millis); }
    public boolean equals(Object other) { return other instanceof FileTime && ((FileTime) other).millis == millis; }
    public int hashCode() { return Long.hashCode(millis); }
    public static FileTime from(java.time.Instant time) { return new FileTime(time.toEpochMilli()); }
    public java.time.Instant toInstant() { return java.time.Instant.ofEpochMilli(millis); }

    public String toString() {
        java.time.LocalDateTime at = java.time.LocalDateTime.ofEpochSecond(Math.floorDiv(millis, 1000L), (int) Math.floorMod(millis, 1000L) * 1000000, java.time.ZoneOffset.UTC);
        String text = at.truncatedTo(java.time.temporal.ChronoUnit.SECONDS).format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        String rest = String.valueOf(1000 + Math.floorMod(millis, 1000L)).substring(1);
        while (rest.endsWith("0")) rest = rest.substring(0, rest.length() - 1);
        return text + (rest.isEmpty() ? "" : "." + rest) + "Z";
    }
}
