// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.text;

import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import java.util.Arrays;

/** Signs of a text, and where each of them goes. A sign's number is the code of its letter: there is one font here, and only the machine looks into it. */
public final class PositionedGlyphs {
    public static final float NO_OVERRIDE = Float.MIN_VALUE;
    private final int[] signs;
    private final float[] places;
    private final Font font;
    private final float x, y, advance, ascent, descent;

    PositionedGlyphs(String text, boolean rtl, float x, float y, Paint paint) {
        this.x = x;
        this.y = y;
        Typeface face = paint.getTypeface();
        font = Font.petrelOwn(face != null && face.isBold(), face != null && face.isItalic());
        ascent = paint.ascent();
        descent = paint.descent();
        advance = paint.measureText(text);
        signs = new int[text.codePointCount(0, text.length())];
        places = new float[signs.length];
        for (int i = 0, at = 0; i < signs.length; i++) {
            int sign = text.codePointAt(at), next = at + Character.charCount(sign);
            // From right to left the last letter is the first one in the row.
            int to = rtl ? signs.length - 1 - i : i;
            signs[to] = sign;
            places[to] = rtl ? advance - paint.measureText(text, 0, next) : paint.measureText(text, 0, at);
            at = next;
        }
    }

    public float getAdvance() { return advance; }
    public float getAscent() { return ascent; }
    public float getDescent() { return descent; }
    public float getOffsetX() { return x; }
    public float getOffsetY() { return y; }
    public int glyphCount() { return signs.length; }
    public Font getFont(int index) { check(index); return font; }
    public int getGlyphId(int index) { check(index); return signs[index]; }
    public float getGlyphX(int index) { check(index); return places[index] + x; }
    public float getGlyphY(int index) { check(index); return y; }
    public boolean getFakeBold(int index) { check(index); return false; }
    public boolean getFakeItalic(int index) { check(index); return false; }
    public float getWeightOverride(int index) { check(index); return NO_OVERRIDE; }
    public float getItalicOverride(int index) { check(index); return NO_OVERRIDE; }
    private void check(int index) { if (index < 0 || index >= signs.length) throw new IllegalArgumentException("index is out of range of [0, " + (signs.length - 1) + "]"); }

    public boolean equals(Object other) {
        if (!(other instanceof PositionedGlyphs)) return false;
        PositionedGlyphs o = (PositionedGlyphs) other;
        return o.x == x && o.y == y && o.font == font && Arrays.equals(o.signs, signs) && Arrays.equals(o.places, places);
    }

    public int hashCode() { return java.util.Objects.hash(x, y, Arrays.hashCode(signs), Arrays.hashCode(places)); }
}
