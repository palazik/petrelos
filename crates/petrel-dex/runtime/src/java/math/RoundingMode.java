// SPDX-License-Identifier: GPL-3.0-or-later
package java.math;

public enum RoundingMode { UP, DOWN, CEILING, FLOOR, HALF_UP, HALF_DOWN, HALF_EVEN, UNNECESSARY;
    public static RoundingMode valueOf(int old) {
        if (old < 0 || old > 7) throw new IllegalArgumentException("argument out of range");
        return values()[old];
    }
}
