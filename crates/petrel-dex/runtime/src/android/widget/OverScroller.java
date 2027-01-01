// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.view.animation.AnimationUtils;
import android.view.animation.Interpolator;
import petrel.Glide;

public class OverScroller {
    private final Glide horizontal = new Glide(), vertical = new Glide();
    private final boolean flywheel;
    private Interpolator interpolator;
    /** Whether this is a way with an interpolator, and not a throw. */
    private boolean way, finished = true;
    private int duration;
    private long begin;

    public OverScroller(Context context) { this(context, null); }
    public OverScroller(Context context, Interpolator interpolator) { this(context, interpolator, true); }

    public OverScroller(Context context, Interpolator interpolator, boolean flywheel) {
        this.interpolator = interpolator;
        this.flywheel = flywheel;
    }

    @Deprecated
    public OverScroller(Context context, Interpolator interpolator, float bounceX, float bounceY) { this(context, interpolator, true); }
    @Deprecated
    public OverScroller(Context context, Interpolator interpolator, float bounceX, float bounceY, boolean flywheel) {
        this(context, interpolator, flywheel);
    }

    void setInterpolator(Interpolator interpolator) { this.interpolator = interpolator; }

    public final void setFriction(float friction) {
        horizontal.friction(friction);
        vertical.friction(friction);
    }

    public final boolean isFinished() { return finished; }
    public final void forceFinished(boolean finished) { this.finished = finished; }
    public final int getCurrX() { return horizontal.now(); }
    public final int getCurrY() { return vertical.now(); }
    public float getCurrVelocity() { return (float) Math.hypot(horizontal.velocity(), vertical.velocity()); }
    public final int getStartX() { return horizontal.start(); }
    public final int getStartY() { return vertical.start(); }
    public final int getFinalX() { return horizontal.end(); }
    public final int getFinalY() { return vertical.end(); }
    public final int getDuration() { return way ? duration : Math.max(horizontal.duration(), vertical.duration()); }
    public int timePassed() { return (int) (AnimationUtils.currentAnimationTimeMillis() - begin); }

    @Deprecated
    public void extendDuration(int extend) {
        duration = timePassed() + extend;
        horizontal.extend(extend);
        vertical.extend(extend);
        finished = false;
    }

    @Deprecated
    public void setFinalX(int x) {
        horizontal.end(x);
        finished = false;
    }

    @Deprecated
    public void setFinalY(int y) {
        vertical.end(y);
        finished = false;
    }

    public boolean computeScrollOffset() {
        if (finished) return false;
        long time = AnimationUtils.currentAnimationTimeMillis();
        if (way) {
            int passed = (int) (time - begin);
            if (passed < duration) {
                float part = Scroller.ease(interpolator, Math.max(0, passed) / (float) duration);
                horizontal.at(part);
                vertical.at(part);
            } else {
                abortAnimation();
            }
            return true;
        }
        boolean moves = horizontal.move(time) | vertical.move(time);
        // The last step still counts: the caller has to go there.
        if (!moves) finished = true;
        return true;
    }

    public void startScroll(int startX, int startY, int dx, int dy) { startScroll(startX, startY, dx, dy, 250); }

    public void startScroll(int startX, int startY, int dx, int dy, int duration) {
        way = true;
        finished = false;
        this.duration = duration;
        begin = AnimationUtils.currentAnimationTimeMillis();
        horizontal.way(startX, dx, begin, duration);
        vertical.way(startY, dy, begin, duration);
    }

    public boolean springBack(int startX, int startY, int minX, int maxX, int minY, int maxY) {
        way = false;
        begin = AnimationUtils.currentAnimationTimeMillis();
        boolean back = horizontal.back(startX, minX, maxX, begin) | vertical.back(startY, minY, maxY, begin);
        finished = !back;
        return back;
    }

    public void fling(int startX, int startY, int velocityX, int velocityY, int minX, int maxX, int minY, int maxY) {
        fling(startX, startY, velocityX, velocityY, minX, maxX, minY, maxY, 0, 0);
    }

    public void fling(int startX, int startY, int velocityX, int velocityY, int minX, int maxX, int minY, int maxY, int overX, int overY) {
        if (flywheel && !finished && !way) {
            float oldX = horizontal.velocity(), oldY = vertical.velocity();
            if (Math.signum(velocityX) == Math.signum(oldX) && Math.signum(velocityY) == Math.signum(oldY)) {
                velocityX += oldX;
                velocityY += oldY;
            }
        }
        way = false;
        finished = false;
        begin = AnimationUtils.currentAnimationTimeMillis();
        horizontal.fling(startX, velocityX, minX, maxX, overX, begin);
        vertical.fling(startY, velocityY, minY, maxY, overY, begin);
    }

    public void notifyHorizontalEdgeReached(int startX, int finalX, int overX) {
        if (!way) horizontal.reached(startX, finalX, overX, AnimationUtils.currentAnimationTimeMillis());
    }

    public void notifyVerticalEdgeReached(int startY, int finalY, int overY) {
        if (!way) vertical.reached(startY, finalY, overY, AnimationUtils.currentAnimationTimeMillis());
    }

    public boolean isOverScrolled() { return !finished && (horizontal.outside() || vertical.outside()); }

    public void abortAnimation() {
        horizontal.finish();
        vertical.finish();
        finished = true;
    }

    public boolean isScrollingInDirection(float xvel, float yvel) {
        return !finished && Math.signum(xvel) == Math.signum(getFinalX() - getStartX())
            && Math.signum(yvel) == Math.signum(getFinalY() - getStartY());
    }
}
