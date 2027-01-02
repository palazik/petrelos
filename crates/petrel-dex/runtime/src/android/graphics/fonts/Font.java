// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.fonts;

import android.content.res.AssetManager;
import android.content.res.Resources;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.IOException;

/** Of a font of an app, only how heavy and how slanted it is counts: letters are drawn with the one of PetrelOS. */
public final class Font {
    public static final class Builder {
        private int weight = -1, slant = -1, index;
        private FontVariationAxis[] axes;

        public Builder(File file) {}
        public Builder(ParcelFileDescriptor file) {}
        public Builder(ParcelFileDescriptor file, long offset, long size) {}
        public Builder(java.nio.ByteBuffer buffer) {}
        public Builder(AssetManager assets, String path) {}
        public Builder(Resources resources, int id) {}
        public Builder(Font font) { weight = font.style.getWeight(); slant = font.style.getSlant(); }
        public Builder setWeight(int weight) { this.weight = weight; return this; }
        public Builder setSlant(int slant) { this.slant = slant; return this; }
        public Builder setTtcIndex(int index) { this.index = index; return this; }
        public Builder setFontVariationSettings(String text) { axes = FontVariationAxis.fromFontVariationSettings(text); return this; }
        public Builder setFontVariationSettings(FontVariationAxis[] axes) { this.axes = axes; return this; }
        public Font build() throws IOException { return new Font(new FontStyle(weight < 1 ? 400 : Math.min(1000, weight), Math.max(0, slant)), index, axes); }
    }

    private static final Font[] OWN = new Font[4];
    private final FontStyle style;
    private final int index;
    private final FontVariationAxis[] axes;

    private Font(FontStyle style, int index, FontVariationAxis[] axes) {
        this.style = style;
        this.index = index;
        this.axes = axes;
    }

    public FontStyle getStyle() { return style; }
    public int getTtcIndex() { return index; }
    public FontVariationAxis[] getAxes() { return axes; }
    public File getFile() { return null; }
    public android.os.LocaleList getLocaleList() { return android.os.LocaleList.getEmptyLocaleList(); }

    /** Not for apps: the font of PetrelOS, which is what every text has. */
    public static synchronized Font petrelOwn(boolean bold, boolean italic) {
        int which = (bold ? 1 : 0) + (italic ? 2 : 0);
        if (OWN[which] == null) OWN[which] = new Font(new FontStyle(bold ? 700 : 400, italic ? 1 : 0), 0, null);
        return OWN[which];
    }
}
