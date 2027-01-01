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
}
