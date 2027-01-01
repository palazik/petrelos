// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.Xfermode;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public class ColorDrawable extends Drawable {
    private static final int[] LOOK = {android.R.attr.color};

    private final Paint paint = new Paint();
    private int base, now;
    private ColorStateList tint;
    private PorterDuff.Mode mode = PorterDuff.Mode.SRC_IN;
    private PorterDuffColorFilter tinted;
    private ColorFilter filter;

    public ColorDrawable() {}

    public ColorDrawable(int color) {
        base = now = color;
    }

    Drawable copy(Resources res) {
        ColorDrawable out = new ColorDrawable(base);
        out.now = now;
        out.tint = tint;
        out.mode = mode;
        out.filter = filter;
        out.tinted = tint(tint, mode, getState());
        return out;
    }

    public ConstantState getConstantState() { return kept(); }

    public void draw(Canvas canvas) {
        ColorFilter over = filter != null ? filter : tinted;
        if (now >>> 24 == 0 && over == null) return;
        paint.setColor(now);
        if (paint.getColorFilter() != over) paint.setColorFilter(over);
        Rect box = getBounds();
        canvas.drawRect(box.left, box.top, box.right, box.bottom, paint);
    }

    public int getColor() { return now; }

    public void setColor(int color) {
        if (base == color && now == color) return;
        own();
        base = now = color;
        invalidateSelf();
    }

    public int getAlpha() { return now >>> 24; }

    /** A part of what the colour itself has. */
    public void setAlpha(int alpha) {
        alpha += alpha >> 7;
        int color = base << 8 >>> 8 | (base >>> 24) * alpha >> 8 << 24;
        if (now == color) return;
        own();
        now = color;
        invalidateSelf();
    }

    public ColorFilter getColorFilter() { return filter; }

    public void setColorFilter(ColorFilter filter) {
        own();
        this.filter = filter;
        invalidateSelf();
    }

    public void setTintList(ColorStateList tint) {
        own();
        this.tint = tint;
        tinted = tint(tint, mode, getState());
        invalidateSelf();
    }

    public void setTintMode(PorterDuff.Mode mode) {
        own();
        this.mode = mode;
        tinted = tint(tint, mode, getState());
        invalidateSelf();
    }

    protected boolean onStateChange(int[] state) {
        if (tint == null || !tint.isStateful()) return false;
        tinted = tint(tint, mode, state);
        return true;
    }

    public boolean isStateful() { return tint != null && tint.isStateful(); }
    public void setXfermode(Xfermode mode) { paint.setXfermode(mode); invalidateSelf(); }
    public int getOpacity() { return tint != null || filter != null ? android.graphics.PixelFormat.TRANSLUCENT : opacity(now >>> 24); }

    public void getOutline(Outline outline) {
        outline.setRect(getBounds());
        outline.setAlpha(getAlpha() / 255f);
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        base = now = a.getColor(0, base);
        a.recycle();
    }
}
