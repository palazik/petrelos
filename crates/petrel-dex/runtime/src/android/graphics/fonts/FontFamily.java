// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.fonts;

import java.util.ArrayList;

public final class FontFamily {
    public static final class Builder {
        private final ArrayList<Font> fonts = new ArrayList<>();

        public Builder(Font font) { fonts.add(font); }

        public Builder addFont(Font font) {
            for (Font one : fonts) if (one.getStyle().equals(font.getStyle())) throw new IllegalArgumentException(font + " has already been added");
            fonts.add(font);
            return this;
        }

        public FontFamily build() { return new FontFamily(fonts); }
    }

    private final ArrayList<Font> fonts;

    private FontFamily(ArrayList<Font> fonts) { this.fonts = fonts; }
    public Font getFont(int index) { return fonts.get(index); }
    public int getSize() { return fonts.size(); }
}
