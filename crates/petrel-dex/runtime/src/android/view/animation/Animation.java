// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.RectF;
import android.os.Handler;
import android.util.AttributeSet;
import android.util.TypedValue;

/** Moves only what is seen of a view, as long as the view draws itself. */
public abstract class Animation implements Cloneable {
    public static final int INFINITE = -1, RESTART = 1, REVERSE = 2, START_ON_FIRST_FRAME = -1, ABSOLUTE = 0, RELATIVE_TO_SELF = 1,
        RELATIVE_TO_PARENT = 2, ZORDER_NORMAL = 0, ZORDER_TOP = 1, ZORDER_BOTTOM = -1;

    public interface AnimationListener {
        void onAnimationStart(Animation animation);
        void onAnimationEnd(Animation animation);
        void onAnimationRepeat(Animation animation);
    }

    /** A number, and what it is a part of. */
    protected static class Description {
        public int type;
        public float value;

        static Description parseValue(TypedValue value, Context context) {
            Description out = new Description();
            if (value == null) return out;
            if (value.type == TypedValue.TYPE_FRACTION) {
                out.type = value.getComplexUnit() == TypedValue.COMPLEX_UNIT_FRACTION_PARENT ? RELATIVE_TO_PARENT : RELATIVE_TO_SELF;
                out.value = TypedValue.complexToFloat(value.data);
            } else if (value.type == TypedValue.TYPE_FLOAT) {
                out.value = value.getFloat();
            } else if (value.type == TypedValue.TYPE_DIMENSION) {
                out.value = TypedValue.complexToDimension(value.data, context.getResources().getDisplayMetrics());
            } else if (value.type >= TypedValue.TYPE_FIRST_INT && value.type <= TypedValue.TYPE_LAST_INT) {
                out.value = value.data;
            }
            return out;
        }
    }

    private static final int[] LOOK = {android.R.attr.interpolator, android.R.attr.duration, android.R.attr.startOffset, android.R.attr.fillEnabled,
        android.R.attr.fillBefore, android.R.attr.fillAfter, android.R.attr.repeatCount, android.R.attr.repeatMode, android.R.attr.zAdjustment,
        android.R.attr.background, android.R.attr.detachWallpaper};

    private AnimationListener listener;
    private Handler handler;
    private Interpolator pace;
    private long startTime = -1, offset, duration;
    private int repeat, mode = RESTART, round, order, color;
    private boolean fills, before = true, after, backwards, started, ended, initialized, more = true, once = true, wallpaper, corners;
    private float scale = 1;

    public Animation() {
        ensureInterpolator();
    }

    public Animation(Context context, AttributeSet set) {
        TypedArray a = context.obtainStyledAttributes(set, LOOK);
        duration = a.getInt(1, 0);
        offset = a.getInt(2, 0);
        fills = a.getBoolean(3, fills);
        before = a.getBoolean(4, before);
        after = a.getBoolean(5, after);
        repeat = a.getInt(6, repeat);
        mode = a.getInt(7, RESTART);
        order = a.getInt(8, ZORDER_NORMAL);
        TypedValue back = a.peekValue(9);
        if (back != null && back.type >= TypedValue.TYPE_FIRST_COLOR_INT && back.type <= TypedValue.TYPE_LAST_COLOR_INT) color = back.data;
        wallpaper = a.getBoolean(10, false);
        int id = a.getResourceId(0, 0);
        a.recycle();
        if (id > 0) setInterpolator(context, id);
        ensureInterpolator();
    }

    protected Animation clone() throws CloneNotSupportedException { return (Animation) super.clone(); }

    public void reset() {
        initialized = backwards = started = ended = false;
        round = 0;
        more = once = true;
    }

    public void cancel() {
        if (started && !ended) {
            tell(1);
            ended = true;
        }
        startTime = Long.MIN_VALUE;
        more = once = false;
    }

    public void detach() {
        if (!started || ended) return;
        ended = true;
        tell(1);
    }

    public boolean isInitialized() { return initialized; }
    public void initialize(int width, int height, int parentWidth, int parentHeight) { reset(); initialized = true; }
    public void setListenerHandler(Handler handler) { this.handler = handler; }
    public void setInterpolator(Context context, int id) { setInterpolator(AnimationUtils.loadInterpolator(context, id)); }
    public void setInterpolator(Interpolator pace) { this.pace = pace; }
    public void setStartOffset(long offset) { this.offset = offset; }

    public void setDuration(long duration) {
        if (duration < 0) throw new IllegalArgumentException("Animation duration cannot be negative");
        this.duration = duration;
    }

    public void restrictDuration(long most) {
        if (offset > most) {
            offset = most;
            duration = 0;
            repeat = 0;
            return;
        }
        if (duration <= 0) return;
        if (duration + offset > most) duration = most - offset;
        if (duration <= 0) repeat = 0;
        else if (repeat < 0 || repeat * duration + offset + duration > most) repeat = (int) Math.max(0, (most - offset) / duration - 1);
    }

    public void scaleCurrentDuration(float scale) {
        duration = (long) (duration * scale);
        offset = (long) (offset * scale);
    }

    public void setStartTime(long time) {
        startTime = time;
        started = ended = backwards = false;
        round = 0;
        more = true;
    }

    public void start() { setStartTime(-1); }
    public void startNow() { setStartTime(AnimationUtils.currentAnimationTimeMillis()); }
    public void setRepeatMode(int mode) { this.mode = mode; }
    public void setRepeatCount(int count) { repeat = count < 0 ? INFINITE : count; }
    public boolean isFillEnabled() { return fills; }
    public void setFillEnabled(boolean on) { fills = on; }
    public void setFillBefore(boolean on) { before = on; }
    public void setFillAfter(boolean on) { after = on; }
    public void setZAdjustment(int order) { this.order = order; }
    public void setBackgroundColor(int color) { this.color = color; }
    protected float getScaleFactor() { return scale; }
    public void setDetachWallpaper(boolean on) { wallpaper = on; }
    public void setShowWallpaper(boolean on) {}
    public boolean getShowWallpaper() { return false; }
    public void setHasRoundedCorners(boolean on) { corners = on; }
    public boolean hasRoundedCorners() { return corners; }
    public void setShowBackdrop(boolean on) {}
    public boolean getShowBackdrop() { return false; }
    public void setBackdropColor(int color) {}
    public int getBackdropColor() { return 0; }
    public int getExtensionEdges() { return 0; }
    public Interpolator getInterpolator() { return pace; }
    public long getStartTime() { return startTime; }
    public long getDuration() { return duration; }
    public long getStartOffset() { return offset; }
    public int getRepeatMode() { return mode; }
    public int getRepeatCount() { return repeat; }
    public boolean getFillBefore() { return before; }
    public boolean getFillAfter() { return after; }
    public int getZAdjustment() { return order; }
    public int getBackgroundColor() { return color; }
    public boolean getDetachWallpaper() { return wallpaper; }
    public boolean willChangeTransformationMatrix() { return true; }
    public boolean willChangeBounds() { return true; }
    public void setAnimationListener(AnimationListener listener) { this.listener = listener; }
    protected void ensureInterpolator() { if (pace == null) pace = new AccelerateDecelerateInterpolator(); }
    public long computeDurationHint() { return (getStartOffset() + getDuration()) * (getRepeatCount() + 1); }

    private void tell(int what) {
        if (listener == null) return;
        AnimationListener to = listener;
        Runnable run = () -> {
            if (what == 0) to.onAnimationStart(this);
            else if (what == 1) to.onAnimationEnd(this);
            else to.onAnimationRepeat(this);
        };
        if (handler != null) handler.postAtFrontOfQueue(run);
        else run.run();
    }

    /** For a set: what its animations are at is said for all of them once. */
    final void say(boolean begun, boolean over) {
        if (begun && !started) {
            started = true;
            tell(0);
        }
        if (over && !ended) {
            ended = true;
            tell(1);
        }
    }

    public void getTransformationAt(float time, Transformation out) { applyTransformation(pace.getInterpolation(time), out); }

    public boolean getTransformation(long now, Transformation out, float scale) {
        this.scale = scale;
        return getTransformation(now, out);
    }

    /** How it is at this time. False once it is over. */
    public boolean getTransformation(long now, Transformation out) {
        if (startTime == -1) startTime = now;
        long offset = getStartOffset(), duration = this.duration;
        float part = duration != 0 ? (float) (now - (startTime + offset)) / duration : now < startTime ? 0 : 1;
        boolean over = part >= 1 || startTime == Long.MIN_VALUE;
        more = !over;
        if (!fills) part = Math.max(0, Math.min(1, part));
        if ((part >= 0 || before) && (part <= 1 || after)) {
            if (!started) {
                started = true;
                tell(0);
            }
            part = Math.max(0, Math.min(1, part));
            if (backwards) part = 1 - part;
            getTransformationAt(part, out);
        }
        if (over) {
            if (repeat == round || startTime == Long.MIN_VALUE) {
                if (!ended) {
                    ended = true;
                    tell(1);
                }
            } else {
                if (repeat > 0) round++;
                if (mode == REVERSE) backwards = !backwards;
                startTime = -1;
                more = true;
                tell(2);
            }
        }
        if (!more && once) {
            // The last picture is still to be drawn.
            once = false;
            return true;
        }
        return more;
    }

    public boolean hasStarted() { return started; }
    public boolean hasEnded() { return ended; }
    protected void applyTransformation(float time, Transformation out) {}

    protected float resolveSize(int type, float value, int size, int parentSize) {
        return type == RELATIVE_TO_SELF ? size * value : type == RELATIVE_TO_PARENT ? parentSize * value : value;
    }

    /** What has to be drawn again: where it is now, and where it was before. */
    public void getInvalidateRegion(int left, int top, int right, int bottom, RectF out, Transformation now) {
        out.set(left, top, right, bottom);
        now.getMatrix().mapRect(out);
        out.inset(-1, -1);
        RectF here = new RectF(out);
        out.union(previous);
        previous.set(here);
    }

    private RectF previous = new RectF();

    public void initializeInvalidateRegion(int left, int top, int right, int bottom) {
        previous = new RectF(left, top, right, bottom);
        previous.inset(-1, -1);
    }

    public boolean hasAlpha() { return false; }
}
