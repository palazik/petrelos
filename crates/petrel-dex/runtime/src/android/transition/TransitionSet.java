// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.TimeInterpolator;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AndroidRuntimeException;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;

public class TransitionSet extends Transition {
    public static final int ORDERING_TOGETHER = 0, ORDERING_SEQUENTIAL = 1;
    private static final int[] LOOK = {android.R.attr.transitionOrdering};

    private ArrayList<Transition> all = new ArrayList<>();
    private boolean together = true, begun;
    private int left;

    public TransitionSet() {}

    public TransitionSet(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        setOrdering(a.getInt(0, ORDERING_TOGETHER));
        a.recycle();
    }

    public TransitionSet setOrdering(int ordering) {
        if (ordering != ORDERING_TOGETHER && ordering != ORDERING_SEQUENTIAL) throw new AndroidRuntimeException("Invalid parameter for TransitionSet ordering: " + ordering);
        together = ordering == ORDERING_TOGETHER;
        return this;
    }

    public int getOrdering() { return together ? ORDERING_TOGETHER : ORDERING_SEQUENTIAL; }

    /** What the set was told before holds for those that come later too. */
    public TransitionSet addTransition(Transition one) {
        if (one == null) return this;
        all.add(one);
        one.parent = this;
        if (getDuration() >= 0) one.setDuration(getDuration());
        if (getInterpolator() != null) one.setInterpolator(getInterpolator());
        if (getPropagation() != null) one.setPropagation(getPropagation());
        if (moved) one.setPathMotion(getPathMotion());
        if (getEpicenterCallback() != null) one.setEpicenterCallback(getEpicenterCallback());
        return this;
    }

    private boolean moved;

    public int getTransitionCount() { return all.size(); }
    public Transition getTransitionAt(int index) { return index < 0 || index >= all.size() ? null : all.get(index); }

    public TransitionSet setDuration(long duration) {
        super.setDuration(duration);
        if (duration >= 0) for (Transition one : all) one.setDuration(duration);
        return this;
    }

    public TransitionSet setStartDelay(long delay) { super.setStartDelay(delay); return this; }

    public TransitionSet setInterpolator(TimeInterpolator interpolator) {
        super.setInterpolator(interpolator);
        for (Transition one : all) one.setInterpolator(interpolator);
        return this;
    }

    public TransitionSet addTarget(View target) { for (Transition one : all) one.addTarget(target); super.addTarget(target); return this; }
    public TransitionSet addTarget(int target) { for (Transition one : all) one.addTarget(target); super.addTarget(target); return this; }
    public TransitionSet addTarget(String target) { for (Transition one : all) one.addTarget(target); super.addTarget(target); return this; }
    public TransitionSet addTarget(Class target) { for (Transition one : all) one.addTarget(target); super.addTarget(target); return this; }
    public TransitionSet removeTarget(View target) { for (Transition one : all) one.removeTarget(target); super.removeTarget(target); return this; }
    public TransitionSet removeTarget(int target) { for (Transition one : all) one.removeTarget(target); super.removeTarget(target); return this; }
    public TransitionSet removeTarget(String target) { for (Transition one : all) one.removeTarget(target); super.removeTarget(target); return this; }
    public TransitionSet removeTarget(Class target) { for (Transition one : all) one.removeTarget(target); super.removeTarget(target); return this; }
    public Transition excludeTarget(View target, boolean exclude) { for (Transition one : all) one.excludeTarget(target, exclude); return super.excludeTarget(target, exclude); }
    public Transition excludeTarget(String target, boolean exclude) { for (Transition one : all) one.excludeTarget(target, exclude); return super.excludeTarget(target, exclude); }
    public Transition excludeTarget(int target, boolean exclude) { for (Transition one : all) one.excludeTarget(target, exclude); return super.excludeTarget(target, exclude); }
    public Transition excludeTarget(Class target, boolean exclude) { for (Transition one : all) one.excludeTarget(target, exclude); return super.excludeTarget(target, exclude); }
    public TransitionSet addListener(TransitionListener listener) { super.addListener(listener); return this; }
    public TransitionSet removeListener(TransitionListener listener) { super.removeListener(listener); return this; }

    public void setPathMotion(PathMotion motion) {
        super.setPathMotion(motion);
        moved = true;
        for (Transition one : all) one.setPathMotion(motion);
    }

    public TransitionSet removeTransition(Transition one) {
        if (all.remove(one)) one.parent = null;
        return this;
    }

    void see(TransitionValues values, boolean start) {
        values.by.add(this);
        for (Transition one : all) if (one.isValidTarget(values.view)) one.see(values, start);
    }

    public void captureStartValues(TransitionValues values) { for (Transition one : all) if (one.isValidTarget(values.view)) one.see(values, true); }
    public void captureEndValues(TransitionValues values) { for (Transition one : all) if (one.isValidTarget(values.view)) one.see(values, false); }

    void createAnimators(ViewGroup root, ArrayList<TransitionValues> starts, ArrayList<TransitionValues> ends) {
        long delay = getStartDelay();
        for (int i = 0; i < all.size(); i++) {
            Transition one = all.get(i);
            // One after the other: only the first has to wait.
            if (delay > 0 && (together || i == 0)) one.setStartDelay(Math.max(0, one.getStartDelay()) + delay);
            one.createAnimators(root, starts, ends);
        }
    }

    /** The set begins with the first of them, and ends with the last. */
    protected void runAnimators() {
        if (all.isEmpty()) {
            start();
            end();
            return;
        }
        begun = false;
        left = all.size();
        TransitionListenerAdapter count = new TransitionListenerAdapter() {
            public void onTransitionStart(Transition transition) {
                if (begun) return;
                begun = true;
                TransitionSet.this.start();
            }

            public void onTransitionEnd(Transition transition) {
                transition.removeListener(this);
                if (--left > 0) return;
                begun = false;
                TransitionSet.this.end();
            }
        };
        for (Transition one : all) one.addListener(count);
        if (together) {
            for (Transition one : all.toArray(new Transition[0])) one.runAnimators();
            return;
        }
        for (int i = 1; i < all.size(); i++) {
            Transition next = all.get(i);
            all.get(i - 1).addListener(new TransitionListenerAdapter() {
                public void onTransitionEnd(Transition transition) {
                    transition.removeListener(this);
                    next.runAnimators();
                }
            });
        }
        all.get(0).runAnimators();
    }

    public void pause(View root) { super.pause(root); for (Transition one : all) one.pause(root); }
    public void resume(View root) { super.resume(root); for (Transition one : all) one.resume(root); }
    protected void cancel() { super.cancel(); for (Transition one : all) one.cancel(); }
    void finish(ViewGroup root) { super.finish(root); for (Transition one : all.toArray(new Transition[0])) one.finish(root); }
    public void setPropagation(TransitionPropagation propagation) { super.setPropagation(propagation); for (Transition one : all) one.setPropagation(propagation); }
    public void setEpicenterCallback(EpicenterCallback callback) { super.setEpicenterCallback(callback); for (Transition one : all) one.setEpicenterCallback(callback); }

    public TransitionSet clone() {
        TransitionSet out = (TransitionSet) super.clone();
        out.all = new ArrayList<>();
        for (Transition one : all) {
            Transition copy = one.clone();
            copy.parent = out;
            out.all.add(copy);
        }
        return out;
    }

    public String toString() {
        StringBuilder out = new StringBuilder(super.toString());
        for (Transition one : all) out.append("\n  ").append(one);
        return out.toString();
    }
}
