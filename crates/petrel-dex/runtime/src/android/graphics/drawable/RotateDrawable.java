// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.util.TypedValue;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public class RotateDrawable extends DrawableWrapper {
    private static final int[] LOOK = {android.R.attr.fromDegrees, android.R.attr.toDegrees, android.R.attr.pivotX, android.R.attr.pivotY};

    private float from, to = 360, pivotX = 0.5f, pivotY = 0.5f;
    private boolean partX = true, partY = true;
    private float now;

    public RotateDrawable() {
        super(null);
    }

    DrawableWrapper around(Drawable inner) {
        RotateDrawable out = new RotateDrawable();
        out.from = from;
        out.to = to;
        out.pivotX = pivotX;
        out.pivotY = pivotY;
        out.partX = partX;
        out.partY = partY;
        out.setDrawable(inner);
        out.turn();
        return out;
    }

    private void turn() {
        now = from + (to - from) * getLevel() / 10000f;
        own();
        invalidateSelf();
    }

    public void draw(Canvas canvas) {
        Drawable inner = getDrawable();
        if (inner == null) return;
        Rect box = inner.getBounds();
        float x = partX ? box.width() * pivotX : pivotX, y = partY ? box.height() * pivotY : pivotY;
        canvas.save();
        canvas.rotate(now, x + box.left, y + box.top);
        inner.draw(canvas);
        canvas.restore();
    }

    public void setFromDegrees(float degrees) { from = degrees; turn(); }
    public float getFromDegrees() { return from; }
    public void setToDegrees(float degrees) { to = degrees; turn(); }
    public float getToDegrees() { return to; }
    public void setPivotX(float x) { pivotX = x; turn(); }
    public float getPivotX() { return pivotX; }
    public void setPivotXRelative(boolean on) { partX = on; turn(); }
    public boolean isPivotXRelative() { return partX; }
    public void setPivotY(float y) { pivotY = y; turn(); }
    public float getPivotY() { return pivotY; }
    public void setPivotYRelative(boolean on) { partY = on; turn(); }
    public boolean isPivotYRelative() { return partY; }

    protected boolean onLevelChange(int level) {
        super.onLevelChange(level);
        now = from + (to - from) * level / 10000f;
        invalidateSelf();
        return true;
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        from = a.getFloat(0, from);
        to = a.getFloat(1, to);
        TypedValue x = a.peekValue(2), y = a.peekValue(3);
        if (x != null) {
            partX = x.type == TypedValue.TYPE_FRACTION;
            pivotX = partX ? x.getFraction(1, 1) : x.getFloat();
        }
        if (y != null) {
            partY = y.type == TypedValue.TYPE_FRACTION;
            pivotY = partY ? y.getFraction(1, 1) : y.getFloat();
        }
        a.recycle();
        super.inflate(res, parser, set, theme);
        turn();
    }
}
