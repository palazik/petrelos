// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import android.graphics.fonts.FontFamily;
import android.graphics.fonts.FontStyle;

/** There is one family of letters, in two weights. */
public class Typeface {
    public static final int NORMAL = 0, BOLD = 1, ITALIC = 2, BOLD_ITALIC = 3;
    public static final Typeface DEFAULT = new Typeface(0), DEFAULT_BOLD = new Typeface(1), SANS_SERIF = new Typeface(0),
        SERIF = new Typeface(0), MONOSPACE = new Typeface(0);

    public static final class Builder {
        private boolean bold;

        public Builder(java.io.File file) {}
        public Builder(java.io.FileDescriptor file) {}
        public Builder(String path) {}
        public Builder(android.content.res.AssetManager assets, String path) {}

        public Builder setWeight(int weight) {
            bold = weight >= 600;
            return this;
        }

        public Builder setItalic(boolean on) { return this; }
        public Builder setTtcIndex(int index) { return this; }
        public Builder setFallback(String name) { return this; }
        public Typeface build() { return bold ? DEFAULT_BOLD : DEFAULT; }
    }

    /** Looks for the letters of an app. What it finds looks like the one family that there is. */
    public static final class CustomFallbackBuilder {
        private static final int MOST = 64;
        private int count = 1;
        private FontStyle style;

        public CustomFallbackBuilder(FontFamily family) { if (family == null) throw new NullPointerException(); }
        public static int getMaxCustomFallbackCount() { return MOST; }
        public CustomFallbackBuilder setSystemFallback(String name) { if (name == null) throw new NullPointerException(); return this; }
        public CustomFallbackBuilder setStyle(FontStyle style) { this.style = style; return this; }

        public CustomFallbackBuilder addCustomFallback(FontFamily family) {
            if (family == null) throw new NullPointerException();
            if (++count > MOST) throw new IllegalArgumentException("Custom fallback limit exceeded(" + MOST + ")");
            return this;
        }

        public Typeface build() { return style == null ? DEFAULT : create(DEFAULT, style.getWeight(), style.getSlant() == FontStyle.FONT_SLANT_ITALIC); }
    }

    private final int style;

    private Typeface(int style) {
        this.style = style;
    }

    public static Typeface create(Typeface family, int style) { return style == 0 && family != null && family.style == 0 ? family : new Typeface(style); }
    public static Typeface create(Typeface family, int weight, boolean italic) { return new Typeface((weight >= 600 ? 1 : 0) | (italic ? 2 : 0)); }

    public static Typeface create(String family, int style) {
        boolean strong = family != null && (family.endsWith("medium") || family.endsWith("black") || family.endsWith("bold"));
        return new Typeface(strong ? style | 1 : style);
    }

    public static Typeface defaultFromStyle(int style) { return new Typeface(style); }
    public static Typeface createFromAsset(android.content.res.AssetManager assets, String path) { return DEFAULT; }
    public static Typeface createFromFile(String path) { return DEFAULT; }
    public static Typeface createFromFile(java.io.File file) { return DEFAULT; }
    public int getStyle() { return style; }
    public int getWeight() { return isBold() ? 700 : 400; }
    public final boolean isBold() { return (style & BOLD) != 0; }
    public final boolean isItalic() { return (style & ITALIC) != 0; }
    public boolean equals(Object other) { return other instanceof Typeface && ((Typeface) other).style == style; }
    public int hashCode() { return style; }
}
