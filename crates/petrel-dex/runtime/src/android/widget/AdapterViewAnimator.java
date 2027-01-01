// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.animation.Animator;
import android.animation.AnimatorInflater;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.res.TypedArray;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import java.util.ArrayList;

/** Shows one thing of an adapter, or a few of them behind each other. */
public abstract class AdapterViewAnimator extends AdapterView<Adapter> implements Advanceable {
    private static final int[] LOOK = {android.R.attr.inAnimation, android.R.attr.outAnimation, android.R.attr.animateFirstView, android.R.attr.loopViews};

    /** A thing on the screen: which one it is, and how far behind the front, or NO_PLACE if it is leaving. */
    static final class Shown {
        View view;
        int position, place;
        Animator moves;
    }

    static final int NO_PLACE = Integer.MIN_VALUE;

    /** How many are seen at once; whether the first follows the last. */
    int mActive = 1;
    boolean mLoops;
    int mWhich;
    final ArrayList<Shown> mShown = new ArrayList<>();
    private Adapter adapter;
    private AdapterDataSetObserver observer;
    private ObjectAnimator in, out;
    private boolean first = true, animatesFirst = true, built;
    private float downX, downY;
    private boolean touched;

    public AdapterViewAnimator(Context context) { this(context, null); }
    public AdapterViewAnimator(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public AdapterViewAnimator(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public AdapterViewAnimator(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        int come = a.getResourceId(0, 0), go = a.getResourceId(1, 0);
        if (come > 0) setInAnimation(context, come);
        else setInAnimation(ObjectAnimator.ofFloat(null, "alpha", 0, 1).setDuration(200));
        if (go > 0) setOutAnimation(context, go);
        else setOutAnimation(ObjectAnimator.ofFloat(null, "alpha", 1, 0).setDuration(200));
        animatesFirst = a.getBoolean(2, true);
        mLoops = a.getBoolean(3, false);
        a.recycle();
        built = true;
    }

    public void setDisplayedChild(int whichChild) { show(whichChild, !first || animatesFirst); }

    private int count() { return adapter == null ? 0 : adapter.getCount(); }

    void show(int which, boolean animate) {
        int count = count();
        if (count == 0) {
            mWhich = 0;
            clear();
            return;
        }
        mWhich = which >= count ? mLoops ? 0 : count - 1 : which < 0 ? mLoops ? count - 1 : 0 : which;
        setNextSelectedPositionInt(mWhich);
        setSelectedPositionInt(mWhich);
        boolean focused = getFocusedChild() != null;
        for (int i = mShown.size() - 1; i >= 0; i--) {
            Shown one = mShown.get(i);
            int place = place(one.position, count);
            if (place >= 0 && place < mActive || one.place == NO_PLACE) continue;
            int from = one.place;
            one.place = NO_PLACE;
            move(one, from, place, animate);
        }
        for (int place = Math.min(mActive, count) - 1; place >= 0; place--) {
            int position = mWhich + place;
            if (position >= count) {
                if (!mLoops) continue;
                position %= count;
            }
            Shown one = find(position);
            if (one == null) {
                one = make(position);
                one.place = place;
                move(one, NO_PLACE, place, animate);
            } else {
                int from = one.place;
                one.place = place;
                if (from != place) move(one, from, place, animate);
            }
            one.view.bringToFront();
        }
        first = false;
        requestLayout();
        invalidate();
        if (focused && getCurrentView() != null) getCurrentView().requestFocus(FOCUS_FORWARD);
        checkSelectionChanged();
    }

    private int place(int position, int count) {
        int place = position - mWhich;
        return place < 0 && mLoops && place + count < mActive ? place + count : place;
    }

    private Shown find(int position) {
        for (int i = 0; i < mShown.size(); i++) if (mShown.get(i).position == position && mShown.get(i).place != NO_PLACE) return mShown.get(i);
        return null;
    }

    private Shown make(int position) {
        Shown one = new Shown();
        one.position = position;
        one.view = adapter.getView(position, null, this);
        ViewGroup.LayoutParams lp = one.view.getLayoutParams();
        if (lp == null) lp = new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mShown.add(one);
        addViewInLayout(one.view, -1, lp);
        return one;
    }

    /** From one place to another. Who leaves calls `gone` at the end. */
    private void move(Shown one, int from, int to, boolean animate) {
        if (one.moves != null) {
            Animator old = one.moves;
            one.moves = null;
            old.cancel();
        }
        Animator next = animator(one.view, from, to, one.place == NO_PLACE, animate);
        if (next == null) {
            if (one.place == NO_PLACE) gone(one);
            return;
        }
        one.moves = next;
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (one.moves != next) return;
                one.moves = null;
                if (one.place == NO_PLACE) gone(one);
            }
        });
        next.start();
    }

    private void gone(Shown one) {
        mShown.remove(one);
        if (one.view.getParent() == this) removeViewInLayout(one.view);
        invalidate();
    }

    void clear() {
        for (Shown one : mShown) {
            Animator old = one.moves;
            one.moves = null;
            if (old != null) old.cancel();
        }
        mShown.clear();
        removeAllViewsInLayout();
        requestLayout();
        invalidate();
    }

    /** The motion of a view to its new place, or null if it is there at once. */
    Animator animator(View view, int from, int to, boolean leaves, boolean animate) {
        ObjectAnimator one = leaves ? out : from == NO_PLACE ? in : null;
        if (one == null || !animate) {
            if (!leaves) view.setAlpha(1);
            return null;
        }
        one = one.clone();
        one.setTarget(view);
        return one;
    }

    public int getDisplayedChild() { return mWhich; }
    public void showNext() { setDisplayedChild(mWhich + 1); }
    public void showPrevious() { setDisplayedChild(mWhich - 1); }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                View now = getCurrentView();
                touched = now != null && ev.getX() >= now.getLeft() && ev.getX() < now.getRight() && ev.getY() >= now.getTop() && ev.getY() < now.getBottom();
                downX = ev.getX();
                downY = ev.getY();
                if (touched) now.setPressed(true);
                return touched;
            case MotionEvent.ACTION_MOVE:
                if (touched && (Math.abs(ev.getX() - downX) > slop || Math.abs(ev.getY() - downY) > slop)) lift();
                return touched;
            case MotionEvent.ACTION_UP:
                if (!touched) return false;
                View view = getCurrentView();
                lift();
                if (view != null) performItemClick(view, mWhich, adapter.getItemId(mWhich));
                return true;
            case MotionEvent.ACTION_CANCEL:
                lift();
                return true;
            default:
                return touched;
        }
    }

    void lift() {
        touched = false;
        if (getCurrentView() != null) getCurrentView().setPressed(false);
    }

    private void sync() {
        if (!mDataChanged) return;
        handleDataChanged();
        mDataChanged = false;
        if (mItemCount == 0) {
            mWhich = 0;
            clear();
            return;
        }
        int which = Math.max(0, mNextSelectedPosition);
        clear();
        show(which, false);
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        sync();
        int sides = getPaddingLeft() + getPaddingRight(), ends = getPaddingTop() + getPaddingBottom(), wide = 0, high = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            measureChild(child, widthMeasureSpec, heightMeasureSpec);
            wide = Math.max(wide, child.getMeasuredWidth());
            high = Math.max(high, child.getMeasuredHeight());
        }
        setMeasuredDimension(resolveSizeAndState(Math.max(wide + sides, getSuggestedMinimumWidth()), widthMeasureSpec, 0),
            resolveSizeAndState(Math.max(high + ends, getSuggestedMinimumHeight()), heightMeasureSpec, 0));
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        sync();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.layout(getPaddingLeft(), getPaddingTop(), getPaddingLeft() + child.getMeasuredWidth(), getPaddingTop() + child.getMeasuredHeight());
        }
    }

    static class SavedState extends BaseSavedState {
        int which;

        SavedState(Parcelable superState) { super(superState); }

        private SavedState(Parcel in) {
            super(in);
            which = in.readInt();
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(which);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    @Override public Parcelable onSaveInstanceState() {
        SavedState out = new SavedState(super.onSaveInstanceState());
        out.which = mWhich;
        return out;
    }

    @Override public void onRestoreInstanceState(Parcelable state) {
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        show(saved.which, false);
    }

    public View getCurrentView() {
        Shown one = find(mWhich);
        return one == null ? null : one.view;
    }

    public ObjectAnimator getInAnimation() { return in; }
    public void setInAnimation(ObjectAnimator inAnimation) { in = inAnimation; }
    public ObjectAnimator getOutAnimation() { return out; }
    public void setOutAnimation(ObjectAnimator outAnimation) { out = outAnimation; }
    public void setInAnimation(Context context, int resourceID) { setInAnimation((ObjectAnimator) AnimatorInflater.loadAnimator(context, resourceID)); }
    public void setOutAnimation(Context context, int resourceID) { setOutAnimation((ObjectAnimator) AnimatorInflater.loadAnimator(context, resourceID)); }
    public void setAnimateFirstView(boolean animate) { animatesFirst = animate; }
    @Override public int getBaseline() { return getCurrentView() != null ? getCurrentView().getBaseline() : super.getBaseline(); }
    @Override public Adapter getAdapter() { return adapter; }

    @Override public void setAdapter(Adapter adapter) {
        if (this.adapter != null && observer != null) this.adapter.unregisterDataSetObserver(observer);
        this.adapter = adapter;
        clear();
        first = true;
        mWhich = 0;
        mItemCount = count();
        checkFocus();
        if (adapter == null) return;
        observer = new AdapterDataSetObserver();
        adapter.registerDataSetObserver(observer);
        show(0, animatesFirst && built);
    }

    /** Things that another app makes do not exist here. */
    public void setRemoteViewsAdapter(Intent intent) {}
    @Override public void setSelection(int position) { setDisplayedChild(position); }
    @Override public View getSelectedView() { return getCurrentView(); }
    public void deferNotifyDataSetChanged() {}
    public boolean onRemoteAdapterConnected() { return false; }
    public void onRemoteAdapterDisconnected() {}
    @Override public void advance() { showNext(); }
    @Override public void fyiWillBeAdvancedByHostKThx() {}
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.AdapterViewAnimator"; }
}
