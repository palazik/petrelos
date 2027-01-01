// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Insets;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.util.TypedValue;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public class InsetDrawable extends DrawableWrapper {
    private static final int[] LOOK = {android.R.attr.inset, android.R.attr.insetLeft, android.R.attr.insetTop, android.R.attr.insetRight, android.R.attr.insetBottom};

    /** Left, top, right, bottom: in pixels, or as a part of the whole. */
    private final int[] pixels = new int[4];
    private final float[] parts = new float[4];

    InsetDrawable() {
        super(null);
    }

    public InsetDrawable(Drawable inner, int inset) {
        this(inner, inset, inset, inset, inset);
    }

    public InsetDrawable(Drawable inner, float inset) {
        this(inner, inset, inset, inset, inset);
    }

    public InsetDrawable(Drawable inner, int left, int top, int right, int bottom) {
        super(inner);
        pixels[0] = left;
        pixels[1] = top;
        pixels[2] = right;
        pixels[3] = bottom;
    }

    public InsetDrawable(Drawable inner, float left, float top, float right, float bottom) {
        super(inner);
        parts[0] = left;
        parts[1] = top;
        parts[2] = right;
        parts[3] = bottom;
    }

    DrawableWrapper around(Drawable inner) {
        InsetDrawable out = new InsetDrawable();
        System.arraycopy(pixels, 0, out.pixels, 0, 4);
        System.arraycopy(parts, 0, out.parts, 0, 4);
        out.setDrawable(inner);
        return out;
    }

    private int inset(int side) {
        // Made before the fields are there: the one above asks for the bounds already.
        if (pixels == null) return 0;
        Rect box = getBounds();
        return pixels[side] + (int) (parts[side] * (side % 2 == 0 ? box.width() : box.height()));
    }

    public boolean getPadding(Rect out) {
        boolean some = super.getPadding(out);
        out.left += inset(0);
        out.top += inset(1);
        out.right += inset(2);
        out.bottom += inset(3);
        return some || (out.left | out.top | out.right | out.bottom) != 0;
    }

    public Insets getOpticalInsets() {
        Insets in = super.getOpticalInsets();
        return Insets.of(in.left + inset(0), in.top + inset(1), in.right + inset(2), in.bottom + inset(3));
    }

    public int getOpacity() {
        boolean bare = (inset(0) | inset(1) | inset(2) | inset(3)) != 0;
        return super.getOpacity() == PixelFormat.OPAQUE && bare ? PixelFormat.TRANSLUCENT : super.getOpacity();
    }

    protected void onBoundsChange(Rect b) {
        if (getDrawable() != null) getDrawable().setBounds(b.left + inset(0), b.top + inset(1), b.right - inset(2), b.bottom - inset(3));
    }

    private int whole(int size, int side) {
        float part = parts[side] + parts[side + 2];
        return size < 0 || part >= 1 ? -1 : (int) (size / (1 - part)) + pixels[side] + pixels[side + 2];
    }

    public int getIntrinsicWidth() { return whole(super.getIntrinsicWidth(), 0); }
    public int getIntrinsicHeight() { return whole(super.getIntrinsicHeight(), 1); }
    public void getOutline(Outline outline) { if (getDrawable() != null) getDrawable().getOutline(outline); }

    private void side(TypedArray a, int index, int from, int to) {
        TypedValue value = a.peekValue(index);
        if (value == null) return;
        for (int i = from; i <= to; i++) {
            if (value.type == TypedValue.TYPE_FRACTION) parts[i] = value.getFraction(1, 1);
            else pixels[i] = a.getDimensionPixelOffset(index, 0);
        }
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        side(a, 0, 0, 3);
        for (int i = 0; i < 4; i++) side(a, i + 1, i, i);
        a.recycle();
        super.inflate(res, parser, set, theme);
    }
}
