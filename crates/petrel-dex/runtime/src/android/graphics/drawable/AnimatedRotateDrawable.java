// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.TypedValue;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Goes around and around as long as it is seen. */
public class AnimatedRotateDrawable extends DrawableWrapper implements Animatable, Runnable {
    private static final int[] LOOK = {android.R.attr.pivotX, android.R.attr.pivotY};
    private static final int ROUND = 1000;

    private float pivotX = 0.5f, pivotY = 0.5f;
    private boolean partX = true, partY = true, running;
    private long begun;

    public AnimatedRotateDrawable() {
        super(null);
    }

    DrawableWrapper around(Drawable inner) {
        AnimatedRotateDrawable out = new AnimatedRotateDrawable();
        out.pivotX = pivotX;
        out.pivotY = pivotY;
        out.partX = partX;
        out.partY = partY;
        out.setDrawable(inner);
        return out;
    }

    public void setFramesCount(int count) {}
    public void setFramesDuration(int milliseconds) {}

    public void draw(Canvas canvas) {
        Drawable inner = getDrawable();
        if (inner == null) return;
        Rect box = inner.getBounds();
        float x = partX ? box.width() * pivotX : pivotX, y = partY ? box.height() * pivotY : pivotY;
        canvas.save();
        if (running) canvas.rotate((SystemClock.uptimeMillis() - begun) % ROUND * 360f / ROUND, x + box.left, y + box.top);
        inner.draw(canvas);
        canvas.restore();
    }

    public void start() {
        if (running) return;
        running = true;
        begun = SystemClock.uptimeMillis();
        run();
    }

    public void stop() {
        running = false;
        unscheduleSelf(this);
    }

    public boolean isRunning() { return running; }

    public void run() {
        if (!running) return;
        invalidateSelf();
        scheduleSelf(this, SystemClock.uptimeMillis() + 16);
    }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (!visible) stop();
        else if (changed || restart) start();
        return changed;
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        TypedValue x = a.peekValue(0), y = a.peekValue(1);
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
    }
}
