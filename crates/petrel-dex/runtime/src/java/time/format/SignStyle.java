// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.format;

public enum SignStyle {
    NORMAL, ALWAYS, NEVER, NOT_NEGATIVE, EXCEEDS_PAD;

    /** Whether a sign may be there when a number is read. */
    boolean allows(boolean plus, boolean strict, boolean fixed) {
        if (this == NORMAL) return !plus || !strict;
        return this == ALWAYS || this == EXCEEDS_PAD || !strict && !fixed;
    }
}
