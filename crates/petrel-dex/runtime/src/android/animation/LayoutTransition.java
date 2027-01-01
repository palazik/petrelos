// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** Animates what comes into a group and what goes, and how the others make room. */
public class LayoutTransition {
    public static final int CHANGE_APPEARING = 0, CHANGE_DISAPPEARING = 1, APPEARING = 2, DISAPPEARING = 3, CHANGING = 4;

    public interface TransitionListener {
        void startTransition(LayoutTransition transition, ViewGroup container, View view, int transitionType);
        void endTransition(LayoutTransition transition, ViewGroup container, View view, int transitionType);
    }

    private static final long TIME = 300;

    private final Animator[] animators = new Animator[5];
    private final long[] durations = {TIME, TIME, TIME, TIME, TIME}, delays = {0, TIME, TIME, 0, 0}, staggers = new long[5];
    private final TimeInterpolator[] paces = new TimeInterpolator[5];
    private final HashMap<View, Animator> coming = new HashMap<>(), going = new HashMap<>(), changing = new HashMap<>();
    private final HashMap<View, View.OnLayoutChangeListener> waiting = new HashMap<>();
    private ArrayList<TransitionListener> listeners;
    private int types = 1 << CHANGE_APPEARING | 1 << CHANGE_DISAPPEARING | 1 << APPEARING | 1 << DISAPPEARING;
    private long stagger;
    private boolean parents = true;

    public LayoutTransition() {
        Animator change = ObjectAnimator.ofPropertyValuesHolder((Object) null, PropertyValuesHolder.ofInt("left", 0, 1), PropertyValuesHolder.ofInt("top", 0, 1),
            PropertyValuesHolder.ofInt("right", 0, 1), PropertyValuesHolder.ofInt("bottom", 0, 1), PropertyValuesHolder.ofInt("scrollX", 0, 1),
            PropertyValuesHolder.ofInt("scrollY", 0, 1));
        animators[CHANGE_APPEARING] = animators[CHANGE_DISAPPEARING] = animators[CHANGING] = change;
        animators[APPEARING] = ObjectAnimator.ofFloat(null, "alpha", 0, 1);
        animators[DISAPPEARING] = ObjectAnimator.ofFloat(null, "alpha", 1, 0);
        for (int i = 0; i < 5; i++) paces[i] = i == APPEARING || i == DISAPPEARING ? new AccelerateDecelerateInterpolator() : new DecelerateInterpolator();
    }

    public void setDuration(long duration) { for (int i = 0; i < 5; i++) durations[i] = duration; }
    public void enableTransitionType(int type) { types |= 1 << type; }
    public void disableTransitionType(int type) { types &= ~(1 << type); }
    public boolean isTransitionTypeEnabled(int type) { return (types & 1 << type) != 0; }
    public void setStartDelay(int type, long delay) { delays[type] = delay; }
    public long getStartDelay(int type) { return delays[type]; }
    public void setDuration(int type, long duration) { durations[type] = duration; }
    public long getDuration(int type) { return durations[type]; }
    public void setStagger(int type, long time) { if (type != APPEARING && type != DISAPPEARING) staggers[type] = time; }
    public long getStagger(int type) { return staggers[type]; }
    public void setInterpolator(int type, TimeInterpolator pace) { paces[type] = pace; }
    public TimeInterpolator getInterpolator(int type) { return paces[type]; }
    public void setAnimator(int type, Animator animator) { animators[type] = animator; }
    public Animator getAnimator(int type) { return animators[type]; }
    public void setAnimateParentHierarchy(boolean on) { parents = on; }

    private void say(boolean begin, ViewGroup parent, View view, int type) {
        if (listeners == null) return;
        for (TransitionListener one : new ArrayList<>(listeners)) {
            if (begin) one.startTransition(this, parent, view, type);
            else one.endTransition(this, parent, view, type);
        }
    }

    /** Remembers where all the others are, and lets them move from there once they have got their new places. */
    private void change(ViewGroup parent, View not, int type) {
        if (animators[type] == null || parent.getWindowVisibility() != View.VISIBLE) return;
        stagger = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child != not) watch(parent, child, type);
        }
        if (parents) {
            ViewGroup of = parent;
            while (of.getParent() instanceof ViewGroup) {
                View inside = of;
                of = (ViewGroup) of.getParent();
                if (of.getLayoutTransition() != null) break;
                if (inside.isLaidOut()) watch(of, inside, type);
            }
        }
        ViewTreeObserver tree = parent.getViewTreeObserver();
        if (!tree.isAlive()) return;
        tree.addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            public boolean onPreDraw() {
                parent.getViewTreeObserver().removeOnPreDrawListener(this);
                // Who did not get another place by now will not move.
                for (HashMap.Entry<View, View.OnLayoutChangeListener> one : waiting.entrySet()) one.getKey().removeOnLayoutChangeListener(one.getValue());
                waiting.clear();
                return true;
            }
        });
    }

    private void watch(ViewGroup parent, View child, int type) {
        if (waiting.containsKey(child) || child.getWidth() == 0 && child.getHeight() == 0) return;
        Animator move = animators[type].clone();
        move.setTarget(child);
        move.setupStartValues();
        View.OnLayoutChangeListener listener = new View.OnLayoutChangeListener() {
            public void onLayoutChange(View view, int l, int t, int r, int b, int wasL, int wasT, int wasR, int wasB) {
                move.setupEndValues();
                if (same(move)) return;
                view.removeOnLayoutChangeListener(this);
                waiting.remove(child);
                go(parent, child, move, type);
            }
        };
        child.addOnLayoutChangeListener(listener);
        waiting.put(child, listener);
    }

    private static boolean same(Animator move) {
        if (!(move instanceof ValueAnimator)) return false;
        for (PropertyValuesHolder one : ((ValueAnimator) move).getValues()) {
            one.go(0);
            Object from = one.value();
            one.go(1);
            if (!java.util.Objects.equals(from, one.value())) return false;
        }
        return true;
    }

    private void go(ViewGroup parent, View child, Animator move, int type) {
        Animator before = changing.get(child);
        if (before != null) before.cancel();
        move.setStartDelay(delays[type] + stagger);
        stagger += staggers[type];
        move.setDuration(durations[type]);
        if (paces[type] != null) move.setInterpolator(paces[type]);
        // Until it begins it stays where it was.
        if (move instanceof ValueAnimator) ((ValueAnimator) move).animateValue(0);
        changing.put(child, move);
        move.addListener(new AnimatorListenerAdapter() {
            public void onAnimationStart(Animator animation) { say(true, parent, child, type); }

            public void onAnimationEnd(Animator animation) {
                if (changing.get(child) == move) changing.remove(child);
                say(false, parent, child, type);
            }
        });
        move.start();
    }

    private void come(ViewGroup parent, View child) {
        Animator out = going.get(child);
        if (out != null) out.cancel();
        if (animators[APPEARING] == null) {
            say(true, parent, child, APPEARING);
            say(false, parent, child, APPEARING);
            return;
        }
        run(parent, child, APPEARING, coming);
    }

    private void leave(ViewGroup parent, View child) {
        Animator in = coming.get(child);
        if (in != null) in.cancel();
        if (animators[DISAPPEARING] == null) {
            say(true, parent, child, DISAPPEARING);
            say(false, parent, child, DISAPPEARING);
            return;
        }
        run(parent, child, DISAPPEARING, going);
    }

    private void run(ViewGroup parent, View child, int type, HashMap<View, Animator> all) {
        Animator move = animators[type].clone();
        move.setTarget(child);
        move.setStartDelay(delays[type]);
        move.setDuration(durations[type]);
        if (paces[type] != null) move.setInterpolator(paces[type]);
        float alpha = child.getAlpha();
        move.seek(0, false);
        move.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) {
                all.remove(child);
                // What is gone looks as before when it comes back.
                if (type == DISAPPEARING) child.setAlpha(alpha);
                say(false, parent, child, type);
            }
        });
        all.put(child, move);
        say(true, parent, child, type);
        move.start();
    }

    public void startChangingAnimations() { for (Animator one : new ArrayList<>(changing.values())) one.start(); }
    public void endChangingAnimations() { for (Animator one : new ArrayList<>(changing.values())) one.end(); }
    public boolean isChangingLayout() { return !changing.isEmpty(); }
    public boolean isRunning() { return !changing.isEmpty() || !coming.isEmpty() || !going.isEmpty(); }

    public void cancel() {
        cancel(CHANGING);
        cancel(APPEARING);
        cancel(DISAPPEARING);
    }

    public void cancel(int type) {
        HashMap<View, Animator> all = type == APPEARING ? coming : type == DISAPPEARING ? going : changing;
        for (Animator one : new ArrayList<>(all.values())) {
            if (type == APPEARING || type == DISAPPEARING) one.end();
            else one.cancel();
        }
        all.clear();
    }

    /** Called when the group gets a new layout for another reason than a child. */
    public void layoutChange(ViewGroup parent) {
        if (parent.getWindowVisibility() == View.VISIBLE && isTransitionTypeEnabled(CHANGING) && !isRunning()) change(parent, null, CHANGING);
    }

    public void addChild(ViewGroup parent, View child) { add(parent, child, true); }
    @Deprecated
    public void showChild(ViewGroup parent, View child) { add(parent, child, true); }
    public void showChild(ViewGroup parent, View child, int oldVisibility) { add(parent, child, oldVisibility == View.GONE); }

    private void add(ViewGroup parent, View child, boolean changes) {
        if (parent.getWindowVisibility() != View.VISIBLE) return;
        if (isTransitionTypeEnabled(APPEARING)) cancel(DISAPPEARING);
        if (changes && isTransitionTypeEnabled(CHANGE_APPEARING)) {
            cancel(CHANGE_APPEARING);
            change(parent, child, CHANGE_APPEARING);
        }
        if (isTransitionTypeEnabled(APPEARING)) come(parent, child);
    }

    public void removeChild(ViewGroup parent, View child) { remove(parent, child, true); }
    @Deprecated
    public void hideChild(ViewGroup parent, View child) { remove(parent, child, true); }
    public void hideChild(ViewGroup parent, View child, int newVisibility) { remove(parent, child, newVisibility == View.GONE); }

    private void remove(ViewGroup parent, View child, boolean changes) {
        if (parent.getWindowVisibility() != View.VISIBLE) return;
        if (isTransitionTypeEnabled(DISAPPEARING)) cancel(APPEARING);
        if (changes && isTransitionTypeEnabled(CHANGE_DISAPPEARING)) {
            cancel(CHANGE_DISAPPEARING);
            change(parent, child, CHANGE_DISAPPEARING);
        }
        if (isTransitionTypeEnabled(DISAPPEARING)) leave(parent, child);
    }

    public void addTransitionListener(TransitionListener listener) {
        if (listeners == null) listeners = new ArrayList<>();
        listeners.add(listener);
    }

    public void removeTransitionListener(TransitionListener listener) { if (listeners != null) listeners.remove(listener); }
    public List<TransitionListener> getTransitionListeners() { return listeners; }
}
