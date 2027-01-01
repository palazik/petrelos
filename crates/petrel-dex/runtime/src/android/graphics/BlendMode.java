// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public enum BlendMode {
    CLEAR(0), SRC(1), DST(2), SRC_OVER(3), DST_OVER(4), SRC_IN(5), DST_IN(6), SRC_OUT(7), DST_OUT(8), SRC_ATOP(9),
    DST_ATOP(10), XOR(11), PLUS(12), MODULATE(13), SCREEN(14), OVERLAY(15), DARKEN(16), LIGHTEN(17), COLOR_DODGE(18),
    COLOR_BURN(19), HARD_LIGHT(20), SOFT_LIGHT(21), DIFFERENCE(22), EXCLUSION(23), MULTIPLY(24), HUE(25), SATURATION(26),
    COLOR(27), LUMINOSITY(28);

    private final int number;

    BlendMode(int number) {
        this.number = number;
    }

    /** Not for apps: the old name of the same, or what is there instead. */
    public PorterDuff.Mode petrelMode() { return mode(); }

    PorterDuff.Mode mode() {
        for (PorterDuff.Mode mode : PorterDuff.Mode.values()) {
            if (mode.petrel == (this == MULTIPLY ? 13 : number)) return mode;
        }
        return PorterDuff.Mode.SRC_OVER;
    }
}
