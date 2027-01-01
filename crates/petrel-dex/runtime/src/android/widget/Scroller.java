// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.view.ViewConfiguration;
import android.view.animation.AnimationUtils;
import android.view.animation.Interpolator;
import petrel.Glide;

public class Scroller {
    private final Interpolator interpolator;
    private final boolean flywheel;
    private boolean fling, finished = true;
    private int startX, startY, finalX, finalY, x, y, duration, minX, maxX, minY, maxY;
    private double wayX, wayY;
    private long begin;
    private float friction = ViewConfiguration.getScrollFriction(), velocity, speed;

    public Scroller(Context context) { this(context, null); }
    public Scroller(Context context, Interpolator interpolator) { this(context, interpolator, true); }

    public Scroller(Context context, Interpolator interpolator, boolean flywheel) {
        this.interpolator = interpolator;
        this.flywheel = flywheel;
    }

    public final void setFriction(float friction) { this.friction = friction; }
    public final boolean isFinished() { return finished; }
    public final void forceFinished(boolean finished) { this.finished = finished; }
    public final int getDuration() { return duration; }
    public final int getCurrX() { return x; }
    public final int getCurrY() { return y; }
    public final int getStartX() { return startX; }
    public final int getStartY() { return startY; }
    public final int getFinalX() { return finalX; }
    public final int getFinalY() { return finalY; }
    public int timePassed() { return (int) (AnimationUtils.currentAnimationTimeMillis() - begin); }

    public float getCurrVelocity() {
        if (fling) return speed;
        // A way slows down evenly, more or less.
        return duration == 0 ? 0 : Math.max(0, velocity - velocity * timePassed() / duration);
    }

    public boolean computeScrollOffset() {
        if (finished) return false;
        int passed = timePassed();
        if (passed >= duration) {
            x = finalX;
            y = finalY;
            speed = 0;
            finished = true;
            return true;
        }
        double t = Math.max(0, passed) / (double) duration;
        if (fling) {
            double part = Glide.part(t);
            x = Math.min(maxX, Math.max(minX, (int) Math.round(startX + part * wayX)));
            y = Math.min(maxY, Math.max(minY, (int) Math.round(startY + part * wayY)));
            speed = (float) (velocity * Glide.speed(t));
            if (x == finalX && y == finalY) finished = true;
        } else {
            float part = ease(interpolator, (float) t);
            x = startX + Math.round(part * (finalX - startX));
            y = startY + Math.round(part * (finalY - startY));
        }
        return true;
    }

    static float ease(Interpolator interpolator, float t) {
        return interpolator == null ? 1 - (1 - t) * (1 - t) * (1 - t) : interpolator.getInterpolation(t);
    }

    public void startScroll(int startX, int startY, int dx, int dy) { startScroll(startX, startY, dx, dy, 250); }

    public void startScroll(int startX, int startY, int dx, int dy, int duration) {
        fling = finished = false;
        this.duration = duration;
        begin = AnimationUtils.currentAnimationTimeMillis();
        x = this.startX = startX;
        y = this.startY = startY;
        finalX = startX + dx;
        finalY = startY + dy;
        velocity = duration == 0 ? 0 : (float) Math.hypot(dx, dy) * 2000 / duration;
    }

    public void fling(int startX, int startY, int velocityX, int velocityY, int minX, int maxX, int minY, int maxY) {
        float vx = velocityX, vy = velocityY;
        if (flywheel && !finished) {
            // A throw in the direction it already has makes it faster.
            float dx = finalX - this.startX, dy = finalY - this.startY, length = (float) Math.hypot(dx, dy), old = getCurrVelocity();
            if (length > 0) {
                float oldX = dx / length * old, oldY = dy / length * old;
                if (Math.signum(vx) == Math.signum(oldX) && Math.signum(vy) == Math.signum(oldY)) {
                    vx += oldX;
                    vy += oldY;
                }
            }
        }
        fling = true;
        finished = false;
        velocity = speed = (float) Math.hypot(vx, vy);
        duration = Glide.time(velocity, friction);
        begin = AnimationUtils.currentAnimationTimeMillis();
        x = this.startX = startX;
        y = this.startY = startY;
        this.minX = minX;
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;
        wayX = Glide.length(vx, duration);
        wayY = Glide.length(vy, duration);
        finalX = Math.max(minX, Math.min(maxX, startX + (int) Math.round(wayX)));
        finalY = Math.max(minY, Math.min(maxY, startY + (int) Math.round(wayY)));
    }

    public void abortAnimation() {
        x = finalX;
        y = finalY;
        speed = 0;
        finished = true;
    }

    public void extendDuration(int extend) {
        duration = timePassed() + extend;
        finished = false;
    }

    public void setFinalX(int value) {
        if (fling && finalX != startX) wayX *= (double) (value - startX) / (finalX - startX);
        else wayX = value - startX;
        maxX = Math.max(maxX, value);
        minX = Math.min(minX, value);
        finalX = value;
        finished = false;
    }

    public void setFinalY(int value) {
        if (fling && finalY != startY) wayY *= (double) (value - startY) / (finalY - startY);
        else wayY = value - startY;
        maxY = Math.max(maxY, value);
        minY = Math.min(minY, value);
        finalY = value;
        finished = false;
    }

    public boolean isScrollingInDirection(float xvel, float yvel) {
        return !finished && Math.signum(xvel) == Math.signum(finalX - startX) && Math.signum(yvel) == Math.signum(finalY - startY);
    }
}
