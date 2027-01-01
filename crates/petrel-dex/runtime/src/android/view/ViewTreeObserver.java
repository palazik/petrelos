// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Rect;
import java.util.ArrayList;
import java.util.function.Consumer;

/** Who wants to know what happens in a window. */
public final class ViewTreeObserver {
    public interface OnWindowAttachListener { void onWindowAttached(); void onWindowDetached(); }
    public interface OnWindowFocusChangeListener { void onWindowFocusChanged(boolean has); }
    public interface OnWindowVisibilityChangeListener { void onWindowVisibilityChanged(int visibility); }
    public interface OnGlobalFocusChangeListener { void onGlobalFocusChanged(View old, View now); }
    public interface OnGlobalLayoutListener { void onGlobalLayout(); }
    public interface OnPreDrawListener { boolean onPreDraw(); }
    public interface OnDrawListener { void onDraw(); }
    public interface OnTouchModeChangeListener { void onTouchModeChanged(boolean on); }
    public interface OnScrollChangedListener { void onScrollChanged(); }
    public interface OnSystemGestureExclusionRectsChangedListener extends Consumer<java.util.List<Rect>> {}

    private ArrayList<Object> all = new ArrayList<>(2);
    private ArrayList<Runnable> commits;
    private ViewTreeObserver into;
    public boolean scrolled;

    private void add(Object one) { if (into != null) into.add(one); else if (one != null) all.add(one); }
    private void remove(Object one) { if (into != null) into.remove(one); else all.remove(one); }
    public boolean isAlive() { return into == null; }

    public void petrelTake(ViewTreeObserver other) {
        all.addAll(other.all);
        other.into = this;
    }

    public void addOnWindowAttachListener(OnWindowAttachListener one) { add(one); }
    public void removeOnWindowAttachListener(OnWindowAttachListener one) { remove(one); }
    public void addOnWindowFocusChangeListener(OnWindowFocusChangeListener one) { add(one); }
    public void removeOnWindowFocusChangeListener(OnWindowFocusChangeListener one) { remove(one); }
    public void addOnWindowVisibilityChangeListener(OnWindowVisibilityChangeListener one) { add(one); }
    public void removeOnWindowVisibilityChangeListener(OnWindowVisibilityChangeListener one) { remove(one); }
    public void addOnGlobalFocusChangeListener(OnGlobalFocusChangeListener one) { add(one); }
    public void removeOnGlobalFocusChangeListener(OnGlobalFocusChangeListener one) { remove(one); }
    public void addOnGlobalLayoutListener(OnGlobalLayoutListener one) { add(one); }
    public void removeOnGlobalLayoutListener(OnGlobalLayoutListener one) { remove(one); }
    public void removeGlobalOnLayoutListener(OnGlobalLayoutListener one) { remove(one); }
    public void addOnPreDrawListener(OnPreDrawListener one) { add(one); }
    public void removeOnPreDrawListener(OnPreDrawListener one) { remove(one); }
    public void addOnDrawListener(OnDrawListener one) { add(one); }
    public void removeOnDrawListener(OnDrawListener one) { remove(one); }
    public void addOnTouchModeChangeListener(OnTouchModeChangeListener one) { add(one); }
    public void removeOnTouchModeChangeListener(OnTouchModeChangeListener one) { remove(one); }
    public void addOnScrollChangedListener(OnScrollChangedListener one) { add(one); }
    public void removeOnScrollChangedListener(OnScrollChangedListener one) { remove(one); }
    public void registerFrameCommitCallback(Runnable one) { if (commits == null) commits = new ArrayList<>(1); commits.add(one); }
    public boolean unregisterFrameCommitCallback(Runnable one) { return commits != null && commits.remove(one); }

    private static final Object[] NONE = new Object[0];
    private Object[] each() { return all.isEmpty() ? NONE : all.toArray(); }

    public final void dispatchOnGlobalLayout() { for (Object one : each()) if (one instanceof OnGlobalLayoutListener) ((OnGlobalLayoutListener) one).onGlobalLayout(); }

    /** True if somebody wants to wait with the next picture. */
    public final boolean dispatchOnPreDraw() {
        boolean wait = false;
        for (Object one : each()) if (one instanceof OnPreDrawListener) wait |= !((OnPreDrawListener) one).onPreDraw();
        return wait;
    }

    public final void dispatchOnDraw() {
        for (Object one : each()) if (one instanceof OnDrawListener) ((OnDrawListener) one).onDraw();
        if (commits == null) return;
        ArrayList<Runnable> told = commits;
        commits = null;
        for (Runnable one : told) one.run();
    }

    public void petrelScrolled() {
        scrolled = false;
        for (Object one : each()) if (one instanceof OnScrollChangedListener) ((OnScrollChangedListener) one).onScrollChanged();
    }

    public void petrelFocus(View old, View now) { for (Object one : each()) if (one instanceof OnGlobalFocusChangeListener) ((OnGlobalFocusChangeListener) one).onGlobalFocusChanged(old, now); }
    public void petrelWindow(boolean has) { for (Object one : each()) if (one instanceof OnWindowFocusChangeListener) ((OnWindowFocusChangeListener) one).onWindowFocusChanged(has); }

    public void petrelAttached(boolean on) {
        for (Object one : each()) if (one instanceof OnWindowAttachListener) {
            if (on) ((OnWindowAttachListener) one).onWindowAttached();
            else ((OnWindowAttachListener) one).onWindowDetached();
        }
    }
}
