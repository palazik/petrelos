// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;

public class ViewAnimator extends FrameLayout {
    private static final int[] LOOK = {android.R.attr.inAnimation, android.R.attr.outAnimation, android.R.attr.animateFirstView, android.R.attr.measureAllChildren};

    private int which;
    private boolean first = true, animatesFirst = true;
    private Animation in, out;

    public ViewAnimator(Context context) { this(context, null); }

    public ViewAnimator(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        int come = a.getResourceId(0, 0), go = a.getResourceId(1, 0);
        animatesFirst = a.getBoolean(2, true);
        // The size is that of the largest child if nothing else is said.
        setMeasureAllChildren(a.getBoolean(3, true));
        a.recycle();
        if (come > 0) setInAnimation(context, come);
        if (go > 0) setOutAnimation(context, go);
    }

    public void setDisplayedChild(int whichChild) {
        which = whichChild >= getChildCount() ? 0 : whichChild < 0 ? getChildCount() - 1 : whichChild;
        boolean focused = getFocusedChild() != null;
        showOnly(which);
        if (focused) requestFocus(FOCUS_FORWARD);
    }

    public int getDisplayedChild() { return which; }
    public void showNext() { setDisplayedChild(which + 1); }
    public void showPrevious() { setDisplayedChild(which - 1); }
    void showOnly(int childIndex) { showOnly(childIndex, !first || animatesFirst); }

    void showOnly(int childIndex, boolean animate) {
        for (int i = 0, count = getChildCount(); i < count; i++) {
            View child = getChildAt(i);
            if (i == childIndex) {
                if (animate && in != null) child.startAnimation(in);
                child.setVisibility(VISIBLE);
                first = false;
            } else {
                if (animate && out != null && child.getVisibility() == VISIBLE) child.startAnimation(out);
                else if (child.getAnimation() == in) child.clearAnimation();
                child.setVisibility(GONE);
            }
        }
    }

    @Override public void addView(View child, int index, ViewGroup.LayoutParams params) {
        super.addView(child, index, params);
        child.setVisibility(getChildCount() == 1 ? VISIBLE : GONE);
        if (index >= 0 && which >= index) setDisplayedChild(which + 1);
    }

    @Override public void removeAllViews() {
        super.removeAllViews();
        which = 0;
        first = true;
    }

    @Override public void removeView(View view) {
        int index = indexOfChild(view);
        if (index >= 0) removeViewAt(index);
    }

    @Override public void removeViewAt(int index) {
        super.removeViewAt(index);
        int count = getChildCount();
        if (count == 0) {
            which = 0;
            first = true;
        } else if (which >= count) {
            setDisplayedChild(count - 1);
        } else if (which == index) {
            setDisplayedChild(which);
        }
    }

    @Override public void removeViewInLayout(View view) { removeView(view); }

    @Override public void removeViews(int start, int count) {
        super.removeViews(start, count);
        if (getChildCount() == 0) {
            which = 0;
            first = true;
        } else if (which >= start && which < start + count) {
            setDisplayedChild(which);
        }
    }

    @Override public void removeViewsInLayout(int start, int count) { removeViews(start, count); }
    public View getCurrentView() { return getChildAt(which); }
    public Animation getInAnimation() { return in; }
    public void setInAnimation(Animation inAnimation) { in = inAnimation; }
    public Animation getOutAnimation() { return out; }
    public void setOutAnimation(Animation outAnimation) { out = outAnimation; }
    public void setInAnimation(Context context, int resourceID) { setInAnimation(AnimationUtils.loadAnimation(context, resourceID)); }
    public void setOutAnimation(Context context, int resourceID) { setOutAnimation(AnimationUtils.loadAnimation(context, resourceID)); }
    public boolean getAnimateFirstView() { return animatesFirst; }
    public void setAnimateFirstView(boolean animate) { animatesFirst = animate; }
    @Override public int getBaseline() { return getCurrentView() != null ? getCurrentView().getBaseline() : super.getBaseline(); }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.ViewAnimator"; }
}
