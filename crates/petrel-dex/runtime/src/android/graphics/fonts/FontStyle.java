// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.fonts;

public final class FontStyle {
    public static final int FONT_WEIGHT_UNSPECIFIED = -1, FONT_WEIGHT_MIN = 1, FONT_WEIGHT_THIN = 100, FONT_WEIGHT_EXTRA_LIGHT = 200, FONT_WEIGHT_LIGHT = 300, FONT_WEIGHT_NORMAL = 400, FONT_WEIGHT_MEDIUM = 500,
        FONT_WEIGHT_SEMI_BOLD = 600, FONT_WEIGHT_BOLD = 700, FONT_WEIGHT_EXTRA_BOLD = 800, FONT_WEIGHT_BLACK = 900, FONT_WEIGHT_MAX = 1000, FONT_SLANT_UPRIGHT = 0, FONT_SLANT_ITALIC = 1;
    private final int weight, slant;

    public FontStyle() { this(FONT_WEIGHT_NORMAL, FONT_SLANT_UPRIGHT); }

    public FontStyle(int weight, int slant) {
        if (weight < 1 || weight > 1000) throw new IllegalArgumentException("weight value must be between 1 and 1000");
        this.weight = weight;
        this.slant = slant;
    }

    public int getWeight() { return weight; }
    public int getSlant() { return slant; }
    public boolean equals(Object other) { return other instanceof FontStyle && ((FontStyle) other).weight == weight && ((FontStyle) other).slant == slant; }
    public int hashCode() { return weight * 2 + slant; }
}
