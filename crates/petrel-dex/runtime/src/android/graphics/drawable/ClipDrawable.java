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

/** Shows as much of another one as its level says. */
public class ClipDrawable extends DrawableWrapper {
    public static final int HORIZONTAL = 1, VERTICAL = 2;
    private static final int[] LOOK = {android.R.attr.clipOrientation, android.R.attr.gravity};

    private final Rect place = new Rect();
    private int way = HORIZONTAL, gravity = Gravity.LEFT;

    ClipDrawable() {
        super(null);
    }

    public ClipDrawable(Drawable inner, int gravity, int orientation) {
        super(inner);
        this.gravity = gravity;
        way = orientation;
    }

    DrawableWrapper around(Drawable inner) { return new ClipDrawable(inner, gravity, way); }

    protected boolean onLevelChange(int level) {
        super.onLevelChange(level);
        invalidateSelf();
        return true;
    }

    public int getOpacity() {
        Drawable inner = getDrawable();
        return inner == null || getLevel() == 0 ? PixelFormat.TRANSPARENT : getLevel() < 10000 ? PixelFormat.TRANSLUCENT : inner.getOpacity();
    }

    public void draw(Canvas canvas) {
        Drawable inner = getDrawable();
        int level = getLevel();
        if (inner == null || level == 0) return;
        if (level >= 10000) {
            inner.draw(canvas);
            return;
        }
        Rect box = getBounds();
        int w = box.width(), h = box.height();
        if ((way & HORIZONTAL) != 0) w -= (int) ((long) w * (10000 - level) / 10000);
        if ((way & VERTICAL) != 0) h -= (int) ((long) h * (10000 - level) / 10000);
        Gravity.apply(gravity, w, h, box, place, getLayoutDirection());
        if (w <= 0 || h <= 0) return;
        canvas.save();
        canvas.clipRect(place);
        inner.draw(canvas);
        canvas.restore();
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        way = a.getInt(0, way);
        gravity = a.getInt(1, gravity);
        a.recycle();
        super.inflate(res, parser, set, theme);
    }
}
