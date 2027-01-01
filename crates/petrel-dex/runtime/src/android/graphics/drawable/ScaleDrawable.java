// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.Gravity;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Smaller the lower its level is. */
public class ScaleDrawable extends DrawableWrapper {
    private static final int[] LOOK = {android.R.attr.scaleWidth, android.R.attr.scaleHeight, android.R.attr.scaleGravity,
        android.R.attr.useIntrinsicSizeAsMinimum, android.R.attr.level};

    private final Rect place = new Rect();
    private float scaleX = -1, scaleY = -1;
    private int gravity = Gravity.LEFT;
    private boolean least;

    ScaleDrawable() {
        super(null);
    }

    public ScaleDrawable(Drawable inner, int gravity, float scaleWidth, float scaleHeight) {
        super(inner);
        this.gravity = gravity;
        scaleX = scaleWidth;
        scaleY = scaleHeight;
    }

    DrawableWrapper around(Drawable inner) {
        ScaleDrawable out = new ScaleDrawable(inner, gravity, scaleX, scaleY);
        out.least = least;
        return out;
    }

    public void draw(Canvas canvas) {
        Drawable inner = getDrawable();
        if (inner != null && inner.getLevel() != 0) inner.draw(canvas);
    }

    public int getOpacity() {
        Drawable inner = getDrawable();
        return inner == null || inner.getLevel() == 0 ? PixelFormat.TRANSPARENT : getLevel() < 10000 ? PixelFormat.TRANSLUCENT : inner.getOpacity();
    }

    protected boolean onLevelChange(int level) {
        super.onLevelChange(level);
        onBoundsChange(getBounds());
        invalidateSelf();
        return true;
    }

    protected void onBoundsChange(Rect b) {
        Drawable inner = getDrawable();
        if (inner == null || place == null) return;
        int w = b.width(), h = b.height(), level = getLevel();
        if (scaleX > 0) w -= (int) ((w - (least ? inner.getIntrinsicWidth() : 0)) * (10000 - level) * scaleX / 10000);
        if (scaleY > 0) h -= (int) ((h - (least ? inner.getIntrinsicHeight() : 0)) * (10000 - level) * scaleY / 10000);
        Gravity.apply(gravity, w, h, b, place, getLayoutDirection());
        if (w > 0 && h > 0) inner.setBounds(place);
    }

    /** As a part of one; written as "50%" too. */
    private static float part(TypedArray a, int index, float or) {
        String text = a.getString(index);
        if (text == null) return or;
        try {
            return text.endsWith("%") ? Float.parseFloat(text.substring(0, text.length() - 1)) / 100 : Float.parseFloat(text);
        } catch (NumberFormatException e) {
            return or;
        }
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        scaleX = part(a, 0, scaleX);
        scaleY = part(a, 1, scaleY);
        gravity = a.getInt(2, gravity);
        least = a.getBoolean(3, least);
        int level = a.getInt(4, 0);
        a.recycle();
        super.inflate(res, parser, set, theme);
        setLevel(level);
    }
}
