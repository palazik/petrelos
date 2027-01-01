// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.util.StateSet;
import android.view.View;
import java.util.ArrayList;

/** An animation for each state that something may have. */
public class StateListAnimator implements Cloneable {
    /** Not for apps: one of them. */
    public static class Tuple {
        final int[] specs;
        final Animator animator;

        private Tuple(int[] specs, Animator animator) {
            this.specs = specs;
            this.animator = animator;
        }

        public int[] getSpecs() { return specs; }
        public Animator getAnimator() { return animator; }
    }

    private ArrayList<Tuple> all = new ArrayList<>();
    private Tuple last;
    private Animator running;
    private View target;
    private int changes;
    private AnimatorListenerAdapter end;

    public StateListAnimator() {
        listen();
    }

    private void listen() {
        end = new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) { if (running == animation) running = null; }
        };
    }

    public void addState(int[] specs, Animator animator) {
        Tuple one = new Tuple(specs, animator);
        animator.addListener(end);
        if (target != null) animator.setTarget(target);
        all.add(one);
    }

    public Animator getRunningAnimator() { return running; }
    public View getTarget() { return target; }

    public void setTarget(View view) {
        if (target == view) return;
        if (target != null) {
            for (Tuple one : all) one.animator.setTarget(null);
            last = null;
            running = null;
        }
        target = view;
        if (view != null) for (Tuple one : all) one.animator.setTarget(view);
    }

    public StateListAnimator clone() {
        try {
            StateListAnimator out = (StateListAnimator) super.clone();
            out.all = new ArrayList<>();
            out.last = null;
            out.running = null;
            out.target = null;
            out.listen();
            for (Tuple one : all) {
                Animator animator = one.animator.clone();
                animator.removeListener(end);
                out.addState(one.specs, animator);
            }
            return out;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    public void setState(int[] state) {
        Tuple next = null;
        for (int i = 0; i < all.size() && next == null; i++) if (StateSet.stateSetMatches(all.get(i).specs, state)) next = all.get(i);
        if (next == last) return;
        if (running != null) running.cancel();
        running = null;
        last = next;
        if (next == null) return;
        running = next.animator;
        running.start();
    }

    public ArrayList<Tuple> getTuples() { return all; }
    public void jumpToCurrentState() { if (running != null) running.end(); }
    public int getChangingConfigurations() { return changes; }
    public void setChangingConfigurations(int configs) { changes = configs; }
    public void appendChangingConfigurations(int configs) { changes |= configs; }
}
