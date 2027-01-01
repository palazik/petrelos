// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.Spanned;

public class DrawableMarginSpan implements LeadingMarginSpan, LineHeightSpan {
    private final Drawable picture;
    private final int padding;

    public DrawableMarginSpan(Drawable drawable) {
        this(drawable, 0);
    }

    public DrawableMarginSpan(Drawable drawable, int pad) {
        picture = drawable;
        padding = pad;
    }

    public Drawable getDrawable() { return picture; }
    public int getPadding() { return padding; }
    public int getLeadingMargin(boolean first) { return picture.getIntrinsicWidth() + padding; }

    public void drawLeadingMargin(Canvas canvas, Paint paint, int x, int dir, int top, int baseline, int bottom, CharSequence text, int start, int end,
            boolean first, Layout layout) {
        int at = layout.getLineTop(layout.getLineForOffset(((Spanned) text).getSpanStart(this)));
        int width = picture.getIntrinsicWidth(), left = dir < 0 ? x - width : x;
        picture.setBounds(left, at, left + width, at + picture.getIntrinsicHeight());
        picture.draw(canvas);
    }

    /** The last line becomes as high as the rest of the picture. */
    public void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, Paint.FontMetricsInt fm) {
        if (end != ((Spanned) text).getSpanEnd(this)) return;
        int height = picture.getIntrinsicHeight(), need = height - (lineHeight + fm.descent - fm.ascent - spanstartv);
        if (need > 0) fm.descent += need;
        need = height - (lineHeight + fm.bottom - fm.top - spanstartv);
        if (need > 0) fm.bottom += need;
    }

    public String toString() { return "DrawableMarginSpan{drawable=" + picture + ", padding=" + padding + "}"; }
}
