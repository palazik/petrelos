// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.fonts;

import java.util.ArrayList;

public final class FontVariationAxis {
    private final String tag;
    private final float value;

    public FontVariationAxis(String tag, float value) {
        if (tag.length() != 4) throw new IllegalArgumentException("Illegal tag pattern: " + tag);
        this.tag = tag;
        this.value = value;
    }

    public String getTag() { return tag; }
    public float getStyleValue() { return value; }
    public String toString() { return "'" + tag + "' " + value; }

    /** Like `'wght' 500, 'wdth' 100`. */
    public static FontVariationAxis[] fromFontVariationSettings(String text) {
        if (text == null || text.isEmpty()) return null;
        ArrayList<FontVariationAxis> out = new ArrayList<>();
        for (String one : text.split(",")) {
            one = one.trim();
            if (one.length() < 8 || one.charAt(0) != '\'' && one.charAt(0) != '"') throw new IllegalArgumentException("Tag should be wrapped with double or single quote: " + text);
            out.add(new FontVariationAxis(one.substring(1, 5), Float.parseFloat(one.substring(6).trim())));
        }
        return out.toArray(new FontVariationAxis[0]);
    }

    public static String toFontVariationSettings(FontVariationAxis[] axes) {
        if (axes == null) return "";
        StringBuilder out = new StringBuilder();
        for (FontVariationAxis one : axes) out.append(out.length() == 0 ? "" : ",").append(one);
        return out.toString();
    }
}
