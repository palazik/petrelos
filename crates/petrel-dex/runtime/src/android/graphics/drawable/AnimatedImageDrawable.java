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
import petrel.Peer;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** A picture that moves by itself: GIF or WebP. */
public class AnimatedImageDrawable extends Drawable implements Animatable2, Drawable.Callback {
    public static final int REPEAT_INFINITE = -1, LOOP_INFINITE = -1;
    private static final int[] LOOK = {android.R.attr.src, android.R.attr.autoMirrored, android.R.attr.repeatCount, android.R.attr.autoStart};

    private Drawable picture;
    private int count = REPEAT_INFINITE;
    private boolean running, mirrored;
    private ArrayList<AnimationCallback> heard;

    private Peer film;
    private int[] times;
    /** Which picture is shown, and how often all of them still run. */
    private int shown, left;
    private long next;
    private android.graphics.Rect crop;
    private android.graphics.PostProcessor after;
    private final Runnable step = this::step;

    public AnimatedImageDrawable() {}

    /** Not for apps: made by `ImageDecoder`. */
    public AnimatedImageDrawable(Peer film, int width, int height, android.graphics.Rect crop, android.graphics.PostProcessor after) {
        this.film = film;
        this.crop = crop;
        this.after = after;
        times = petrel.Draw.filmTimes(film);
        count = times[times.length - 1];
        wide = width;
        high = height;
        turn();
    }

    private int wide, high;

    /** Takes the next picture out of the file. */
    private void turn() {
        Peer one = petrel.Draw.filmNext(film);
        if (one == null) return;
        android.graphics.Bitmap made = android.graphics.Bitmap.petrelOf(one, after != null, Resources.petrelDensity());
        if (crop != null || after != null) {
            if (made.getWidth() != wide || made.getHeight() != high) made = android.graphics.Bitmap.createScaledBitmap(made, wide, high, true);
            if (crop != null) made = android.graphics.Bitmap.createBitmap(made, crop.left, crop.top, crop.width(), crop.height());
            if (after != null) {
                if (!made.isMutable()) made = made.copy(android.graphics.Bitmap.Config.ARGB_8888, true);
                after.onPostProcess(new Canvas(made));
            }
        }
        Drawable old = picture;
        BitmapDrawable now = new BitmapDrawable(null, made);
        now.setBounds(getBounds());
        now.setAutoMirrored(mirrored);
        if (old != null) {
            now.setAlpha(old.getAlpha());
            now.setColorFilter(old.getColorFilter());
            now.setFilterBitmap(old.isFilterBitmap());
        }
        show(now);
    }

    private void step() {
        if (!running) return;
        if (++shown == times.length - 1) {
            if (count >= 0 && left-- == 0) {
                shown--;
                stop();
                return;
            }
            shown = 0;
        }
        turn();
        invalidateSelf();
        // From when this one was due, unless that is long ago.
        long now = android.os.SystemClock.uptimeMillis();
        next = Math.max(next, now - 50) + times[shown];
        scheduleSelf(step, next);
    }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (running && film != null && changed) {
            unscheduleSelf(step);
            if (visible) scheduleSelf(step, next = android.os.SystemClock.uptimeMillis() + times[shown]);
        }
        return changed;
    }

    /** Not for apps: around a picture that was read already. */
    public AnimatedImageDrawable(Drawable picture) {
        show(picture);
    }

    private void show(Drawable picture) {
        if (picture instanceof AnimatedImageDrawable && ((AnimatedImageDrawable) picture).film != null) {
            AnimatedImageDrawable other = (AnimatedImageDrawable) picture;
            film = other.film;
            times = other.times;
            count = other.count;
            wide = other.wide;
            high = other.high;
            picture = other.picture;
        }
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
        boolean starts = a.getBoolean(3, false);
        a.recycle();
        if (starts) start();
    }

    public int getIntrinsicWidth() { return film != null ? crop != null ? crop.width() : wide : picture == null ? -1 : picture.getIntrinsicWidth(); }
    public int getIntrinsicHeight() { return film != null ? crop != null ? crop.height() : high : picture == null ? -1 : picture.getIntrinsicHeight(); }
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
        if (film != null) {
            if (shown == times.length - 2 && times.length > 2) {
                shown = 0;
                turn();
                invalidateSelf();
            }
            left = count;
            scheduleSelf(step, next = android.os.SystemClock.uptimeMillis() + times[shown]);
        }
        if (heard != null) for (AnimationCallback one : new ArrayList<>(heard)) one.onAnimationStart(this);
    }

    public void stop() {
        if (!running) return;
        running = false;
        unscheduleSelf(step);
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
