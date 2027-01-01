// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import java.lang.ref.WeakReference;

public abstract class DynamicDrawableSpan extends ReplacementSpan {
    public static final int ALIGN_BOTTOM = 0, ALIGN_BASELINE = 1, ALIGN_CENTER = 2;

    protected final int mVerticalAlignment;
    private WeakReference<Drawable> cache;

    public DynamicDrawableSpan() {
        this(ALIGN_BOTTOM);
    }

    protected DynamicDrawableSpan(int verticalAlignment) {
        mVerticalAlignment = verticalAlignment;
    }

    public int getVerticalAlignment() { return mVerticalAlignment; }
    public abstract Drawable getDrawable();

    private Drawable kept() {
        Drawable out = cache == null ? null : cache.get();
        if (out == null) {
            out = getDrawable();
            cache = new WeakReference<>(out);
        }
        return out;
    }

    public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
        Rect box = kept().getBounds();
        if (fm != null) {
            fm.ascent = fm.top = -box.bottom;
            fm.descent = fm.bottom = 0;
        }
        return box.right;
    }

    public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
        Drawable picture = kept();
        Rect box = picture.getBounds();
        int down = bottom - box.bottom;
        if (mVerticalAlignment == ALIGN_BASELINE) down -= paint.getFontMetricsInt().descent;
        else if (mVerticalAlignment == ALIGN_CENTER) down = top + (bottom - top) / 2 - box.height() / 2;
        canvas.save();
        canvas.translate(x, down);
        picture.draw(canvas);
        canvas.restore();
    }

    public String toString() { return getClass().getSimpleName() + "{verticalAlignment=" + mVerticalAlignment + "}"; }
}
