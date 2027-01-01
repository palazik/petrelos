// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;

/** Moves a view to where it shall be. */
public class ViewPropertyAnimator {
    private static final int X = 0, Y = 1, Z = 2, TURN = 3, TURN_X = 4, TURN_Y = 5, SCALE_X = 6, SCALE_Y = 7, ALPHA = 8, KINDS = 9;

    private static final class Run {
        final ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
        final float[] from = new float[KINDS], by = new float[KINDS];
        int which;
    }

    private final View view;
    private final float[] to = new float[KINDS];
    private int which;
    private long duration = -1, delay;
    private TimeInterpolator pace;
    private Animator.AnimatorListener listener;
    private ValueAnimator.AnimatorUpdateListener update;
    private Runnable start, end;
    private final java.util.ArrayList<Run> running = new java.util.ArrayList<>(1);
    private final Runnable begin = this::start;
    private boolean waits;

    ViewPropertyAnimator(View view) { this.view = view; }

    private float value(int kind) {
        switch (kind) {
            case X: return view.getTranslationX();
            case Y: return view.getTranslationY();
            case Z: return view.getTranslationZ();
            case TURN: return view.getRotation();
            case TURN_X: return view.getRotationX();
            case TURN_Y: return view.getRotationY();
            case SCALE_X: return view.getScaleX();
            case SCALE_Y: return view.getScaleY();
        }
        return view.getAlpha();
    }

    private void set(int kind, float value) {
        switch (kind) {
            case X: view.setTranslationX(value); break;
            case Y: view.setTranslationY(value); break;
            case Z: view.setTranslationZ(value); break;
            case TURN: view.setRotation(value); break;
            case TURN_X: view.setRotationX(value); break;
            case TURN_Y: view.setRotationY(value); break;
            case SCALE_X: view.setScaleX(value); break;
            case SCALE_Y: view.setScaleY(value); break;
            case ALPHA: view.setAlpha(value); break;
        }
    }

    private ViewPropertyAnimator go(int kind, float value) {
        to[kind] = value;
        which |= 1 << kind;
        // What moved it before does not do that any more.
        for (int i = running.size() - 1; i >= 0; i--) {
            Run run = running.get(i);
            if ((run.which & 1 << kind) == 0) continue;
            run.which &= ~(1 << kind);
            if (run.which == 0) run.animator.cancel();
        }
        if (!waits) {
            waits = true;
            view.postOnAnimation(begin);
        }
        return this;
    }

    private ViewPropertyAnimator by(int kind, float value) { return go(kind, value(kind) + value); }
    public ViewPropertyAnimator x(float x) { return go(X, x - view.getLeft()); }
    public ViewPropertyAnimator y(float y) { return go(Y, y - view.getTop()); }
    public ViewPropertyAnimator z(float z) { return go(Z, z - view.getElevation()); }
    public ViewPropertyAnimator xBy(float x) { return by(X, x); }
    public ViewPropertyAnimator yBy(float y) { return by(Y, y); }
    public ViewPropertyAnimator zBy(float z) { return by(Z, z); }
    public ViewPropertyAnimator translationX(float x) { return go(X, x); }
    public ViewPropertyAnimator translationY(float y) { return go(Y, y); }
    public ViewPropertyAnimator translationZ(float z) { return go(Z, z); }
    public ViewPropertyAnimator translationXBy(float x) { return by(X, x); }
    public ViewPropertyAnimator translationYBy(float y) { return by(Y, y); }
    public ViewPropertyAnimator translationZBy(float z) { return by(Z, z); }
    public ViewPropertyAnimator rotation(float degrees) { return go(TURN, degrees); }
    public ViewPropertyAnimator rotationBy(float degrees) { return by(TURN, degrees); }
    public ViewPropertyAnimator rotationX(float degrees) { return go(TURN_X, degrees); }
    public ViewPropertyAnimator rotationXBy(float degrees) { return by(TURN_X, degrees); }
    public ViewPropertyAnimator rotationY(float degrees) { return go(TURN_Y, degrees); }
    public ViewPropertyAnimator rotationYBy(float degrees) { return by(TURN_Y, degrees); }
    public ViewPropertyAnimator scaleX(float scale) { return go(SCALE_X, scale); }
    public ViewPropertyAnimator scaleXBy(float scale) { return by(SCALE_X, scale); }
    public ViewPropertyAnimator scaleY(float scale) { return go(SCALE_Y, scale); }
    public ViewPropertyAnimator scaleYBy(float scale) { return by(SCALE_Y, scale); }
    public ViewPropertyAnimator alpha(float alpha) { return go(ALPHA, alpha); }
    public ViewPropertyAnimator alphaBy(float alpha) { return by(ALPHA, alpha); }

    public ViewPropertyAnimator setDuration(long time) {
        if (time < 0) throw new IllegalArgumentException("Animators cannot have negative duration: " + time);
        duration = time;
        return this;
    }

    public long getDuration() { return duration < 0 ? 300 : duration; }
    public long getStartDelay() { return delay; }
    public TimeInterpolator getInterpolator() { return pace; }

    public ViewPropertyAnimator setStartDelay(long delay) {
        this.delay = delay;
        return this;
    }

    public ViewPropertyAnimator setInterpolator(TimeInterpolator pace) {
        this.pace = pace;
        return this;
    }

    public ViewPropertyAnimator setListener(Animator.AnimatorListener one) {
        listener = one;
        return this;
    }

    public ViewPropertyAnimator setUpdateListener(ValueAnimator.AnimatorUpdateListener one) {
        update = one;
        return this;
    }

    public ViewPropertyAnimator withLayer() { return this; }

    public ViewPropertyAnimator withStartAction(Runnable task) {
        start = task;
        return this;
    }

    public ViewPropertyAnimator withEndAction(Runnable task) {
        end = task;
        return this;
    }

    public void start() {
        view.removeCallbacks(begin);
        waits = false;
        Run run = new Run();
        run.which = which;
        which = 0;
        for (int i = 0; i < KINDS; i++) if ((run.which & 1 << i) != 0) {
            run.from[i] = value(i);
            run.by[i] = to[i] - run.from[i];
        }
        Runnable first = start, last = end;
        start = end = null;
        Animator.AnimatorListener listener = this.listener;
        ValueAnimator.AnimatorUpdateListener update = this.update;
        ValueAnimator animator = run.animator;
        animator.setDuration(getDuration());
        animator.setStartDelay(delay);
        if (pace != null) animator.setInterpolator(pace);
        animator.addUpdateListener(now -> {
            float part = now.getAnimatedFraction();
            for (int i = 0; i < KINDS; i++) if ((run.which & 1 << i) != 0) set(i, run.from[i] + run.by[i] * part);
            if (update != null) update.onAnimationUpdate(now);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            public void onAnimationStart(Animator one) {
                if (first != null) first.run();
                if (listener != null) listener.onAnimationStart(one);
            }

            public void onAnimationCancel(Animator one) {
                cancelled = true;
                if (listener != null) listener.onAnimationCancel(one);
            }

            public void onAnimationEnd(Animator one) {
                running.remove(run);
                if (listener != null) listener.onAnimationEnd(one);
                if (last != null && !cancelled) last.run();
            }
        });
        running.add(run);
        animator.start();
    }

    public void cancel() {
        view.removeCallbacks(begin);
        waits = false;
        which = 0;
        start = end = null;
        for (Object run : running.toArray()) ((Run) run).animator.cancel();
    }
}
