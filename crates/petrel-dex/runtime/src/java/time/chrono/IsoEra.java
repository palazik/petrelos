// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.chrono;

public enum IsoEra implements Era {
    BCE, CE;

    public static IsoEra of(int era) {
        if (era == 0) return BCE;
        if (era == 1) return CE;
        throw new java.time.DateTimeException("Invalid era: " + era);
    }

    public int getValue() { return ordinal(); }
}
