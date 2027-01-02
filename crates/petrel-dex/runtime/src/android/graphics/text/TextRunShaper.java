// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.text;

import android.graphics.Paint;

/** Turns a piece of text into signs with places. */
public class TextRunShaper {
    private TextRunShaper() {}

    public static PositionedGlyphs shapeTextRun(char[] text, int start, int count, int from, int all, float x, float y, boolean rtl, Paint paint) {
        if (text == null || paint == null) throw new NullPointerException();
        return new PositionedGlyphs(new String(text, start, count), rtl, x, y, paint);
    }

    public static PositionedGlyphs shapeTextRun(CharSequence text, int start, int count, int from, int all, float x, float y, boolean rtl, Paint paint) {
        if (text == null || paint == null) throw new NullPointerException();
        return new PositionedGlyphs(text.subSequence(start, start + count).toString(), rtl, x, y, paint);
    }
}
