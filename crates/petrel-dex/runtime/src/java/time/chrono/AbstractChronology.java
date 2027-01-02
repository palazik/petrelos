// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.chrono;

public abstract class AbstractChronology implements Chronology {
    protected AbstractChronology() {}
    public int compareTo(Chronology other) { return getId().compareTo(other.getId()); }
    public boolean equals(Object other) { return other instanceof AbstractChronology && compareTo((Chronology) other) == 0; }
    public int hashCode() { return getClass().hashCode() ^ getId().hashCode(); }
    public String toString() { return getId(); }
}
