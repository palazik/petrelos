// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.io.IOException;
import java.util.ArrayList;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Only the first picture of it: nothing here reads the others. */
public class AnimatedImageDrawable extends Drawable implements Animatable2, Drawable.Callback {
    public static final int REPEAT_INFINITE = -1, LOOP_INFINITE = -1;
    private static final int[] LOOK = {android.R.attr.src, android.R.attr.autoMirrored, android.R.attr.repeatCount, android.R.attr.autoStart};

    private Drawable picture;
    private int count = REPEAT_INFINITE;
    private boolean running, mirrored;
    private ArrayList<AnimationCallback> heard;

    public AnimatedImageDrawable() {}

    /** Not for apps: around a picture that was read already. */
    public AnimatedImageDrawable(Drawable picture) {
        show(picture);
    }

    private void show(Drawable picture) {
        this.picture = picture;
        if (picture != null) picture.setCallback(this);
    }

    public void setRepeatCount(int count) { this.count = count; }
    public int getRepeatCount() { return count; }
    public void setLoopCount(int count) { this.count = count; }
    public int getLoopCount(int or) { return count; }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        show(a.hasValue(0) ? a.getDrawable(0) : null);
        setAutoMirrored(a.getBoolean(1, false));
        count = a.getInt(2, count);
        running = a.getBoolean(3, false);
        a.recycle();
    }

    public int getIntrinsicWidth() { return picture == null ? -1 : picture.getIntrinsicWidth(); }
    public int getIntrinsicHeight() { return picture == null ? -1 : picture.getIntrinsicHeight(); }
    public void draw(Canvas canvas) { if (picture != null) picture.draw(canvas); }
    public void setAlpha(int alpha) { if (picture != null) picture.setAlpha(alpha); }
    public int getAlpha() { return picture == null ? 255 : picture.getAlpha(); }
    public void setColorFilter(ColorFilter filter) { if (picture != null) picture.setColorFilter(filter); }
    public ColorFilter getColorFilter() { return picture == null ? null : picture.getColorFilter(); }
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    public void setAutoMirrored(boolean on) {
        mirrored = on;
        if (picture != null) picture.setAutoMirrored(on);
    }

    public final boolean isAutoMirrored() { return mirrored; }
    public boolean onLayoutDirectionChanged(int direction) { return picture != null && picture.setLayoutDirection(direction); }
    public boolean isRunning() { return running; }

    public void start() {
        if (running) return;
        running = true;
        if (heard != null) for (AnimationCallback one : new ArrayList<>(heard)) one.onAnimationStart(this);
    }

    public void stop() {
        if (!running) return;
        running = false;
        if (heard != null) for (AnimationCallback one : new ArrayList<>(heard)) one.onAnimationEnd(this);
    }

    public void registerAnimationCallback(AnimationCallback callback) {
        if (heard == null) heard = new ArrayList<>();
        if (!heard.contains(callback)) heard.add(callback);
    }

    public boolean unregisterAnimationCallback(AnimationCallback callback) { return heard != null && heard.remove(callback); }
    public void clearAnimationCallbacks() { heard = null; }
    public void setFilterBitmap(boolean on) { if (picture != null) picture.setFilterBitmap(on); }
    public boolean isFilterBitmap() { return picture != null && picture.isFilterBitmap(); }
    protected void onBoundsChange(Rect bounds) { if (picture != null) picture.setBounds(bounds); }
    public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }
}
