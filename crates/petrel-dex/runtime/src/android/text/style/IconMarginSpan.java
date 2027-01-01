// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.Spanned;

public class IconMarginSpan implements LeadingMarginSpan, LineHeightSpan {
    private final Bitmap bitmap;
    private final int padding;

    public IconMarginSpan(Bitmap bitmap) {
        this(bitmap, 0);
    }

    public IconMarginSpan(Bitmap bitmap, int pad) {
        this.bitmap = bitmap;
        padding = pad;
    }

    public Bitmap getBitmap() { return bitmap; }
    public int getPadding() { return padding; }
    public int getLeadingMargin(boolean first) { return bitmap.getWidth() + padding; }

    public void drawLeadingMargin(Canvas canvas, Paint paint, int x, int dir, int top, int baseline, int bottom, CharSequence text, int start, int end,
            boolean first, Layout layout) {
        int at = layout.getLineTop(layout.getLineForOffset(((Spanned) text).getSpanStart(this)));
        canvas.drawBitmap(bitmap, dir < 0 ? x - bitmap.getWidth() : x, at, paint);
    }

    public void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, Paint.FontMetricsInt fm) {
        if (end != ((Spanned) text).getSpanEnd(this)) return;
        int height = bitmap.getHeight(), need = height - (lineHeight + fm.descent - fm.ascent - spanstartv);
        if (need > 0) fm.descent += need;
        need = height - (lineHeight + fm.bottom - fm.top - spanstartv);
        if (need > 0) fm.bottom += need;
    }

    public String toString() { return "IconMarginSpan{bitmap=" + bitmap + ", padding=" + padding + "}"; }
}
