// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.ContextMenu;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.Transformation;

/** A row of things, with the chosen one always in the middle. */
@Deprecated
public class Gallery extends AbsSpinner implements GestureDetector.OnGestureListener {
    public static class LayoutParams extends ViewGroup.LayoutParams {
        public LayoutParams(Context c, AttributeSet attrs) { super(c, attrs); }
        public LayoutParams(int w, int h) { super(w, h); }
        public LayoutParams(ViewGroup.LayoutParams source) { super(source); }
    }

    private static final int[] LOOK = {android.R.attr.gravity, android.R.attr.animationDuration, android.R.attr.spacing, android.R.attr.unselectedAlpha};

    private final GestureDetector gestures;
    private final Scroller scroller;
    private int gravity = Gravity.TOP, time = 400, gap, lastX, touched = INVALID_POSITION;
    private float alpha = 0.5f;
    private boolean tellsWhileFlying = true, tellsOther = true, silent, moved, okDown;
    private View held;
    private AdapterContextMenuInfo menuInfo;
    private final Runnable step = this::step;
    private final Runnable speak = () -> {
        silent = false;
        selectionChanged();
    };

    public Gallery(Context context) { this(context, null); }
    public Gallery(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.galleryStyle); }
    public Gallery(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public Gallery(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        scroller = new Scroller(context);
        gestures = new GestureDetector(context, this);
        gestures.setIsLongpressEnabled(true);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        int where = a.getInt(0, -1);
        if (where >= 0) setGravity(where);
        int lasts = a.getInt(1, -1);
        if (lasts > 0) setAnimationDuration(lasts);
        gap = a.getDimensionPixelOffset(2, 0);
        alpha = a.getFloat(3, 0.5f);
        a.recycle();
        setChildrenDrawingOrderEnabled(true);
        setStaticTransformationsEnabled(true);
    }

    public void setCallbackDuringFling(boolean shouldCallback) { tellsWhileFlying = shouldCallback; }
    public void setCallbackOnUnselectedItemClick(boolean shouldCallback) { tellsOther = shouldCallback; }
    public void setAnimationDuration(int animationDurationMillis) { time = animationDurationMillis; }
    public void setSpacing(int spacing) { gap = spacing; }
    public void setUnselectedAlpha(float unselectedAlpha) { alpha = unselectedAlpha; }

    public void setGravity(int gravity) {
        if (this.gravity == gravity) return;
        this.gravity = gravity;
        requestLayout();
    }

    @Override protected boolean getChildStaticTransformation(View child, Transformation t) {
        t.clear();
        t.setAlpha(child == getSelectedView() ? 1 : alpha);
        return true;
    }

    @Override protected int computeHorizontalScrollExtent() { return 1; }
    @Override protected int computeHorizontalScrollOffset() { return mSelectedPosition; }
    @Override protected int computeHorizontalScrollRange() { return mItemCount; }
    @Override protected boolean checkLayoutParams(ViewGroup.LayoutParams p) { return p instanceof LayoutParams; }
    @Override protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) { return new LayoutParams(p); }
    @Override public ViewGroup.LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    @Override protected ViewGroup.LayoutParams generateDefaultLayoutParams() { return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT); }

    // ---- Placing

    private int middle() { return (getWidth() - getPaddingLeft() - getPaddingRight()) / 2 + getPaddingLeft(); }
    private static int middle(View view) { return view.getLeft() + view.getWidth() / 2; }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        mInLayout = true;
        layout(0, false);
        mInLayout = false;
    }

    @Override void layout(int delta, boolean animate) {
        if (animate && !mDataChanged && mItemCount > 0) {
            View target = getChildAt(mNextSelectedPosition - mFirstPosition);
            if (target != null) {
                slide(middle() - middle(target));
                return;
            }
        }
        if (mDataChanged) handleDataChanged();
        if (mItemCount == 0) {
            resetList();
            return;
        }
        if (mNextSelectedPosition >= 0) setSelectedPositionInt(mNextSelectedPosition);
        // What can still be used is taken again from here.
        if (!mDataChanged) for (int i = getChildCount() - 1; i >= 0; i--) made.put(mFirstPosition + i, getChildAt(i));
        detachAllViewsFromParent();
        mFirstPosition = mSelectedPosition;
        View chosen = put(mSelectedPosition, 0, true);
        chosen.offsetLeftAndRight(middle() - middle(chosen));
        fill();
        for (int i = made.size() - 1; i >= 0; i--) if (made.valueAt(i).getParent() == this) removeDetachedView(made.valueAt(i), false);
        made.clear();
        invalidate();
        checkSelectionChanged();
        mDataChanged = mNeedSync = false;
        setNextSelectedPositionInt(mSelectedPosition);
        mark();
    }

    private View put(int position, int x, boolean right) {
        View view = made.get(position);
        boolean known = view != null && view.getParent() == this;
        if (view == null) view = mAdapter.getView(position, null, this);
        made.remove(position);
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp == null) lp = generateDefaultLayoutParams();
        else if (!checkLayoutParams(lp)) lp = generateLayoutParams(lp);
        if (known) attachViewToParent(view, right ? -1 : 0, lp);
        else addViewInLayout(view, right ? -1 : 0, lp, true);
        view.setSelected(position == mSelectedPosition);
        if (!known || view.isLayoutRequested() || mInLayout) {
            view.measure(getChildMeasureSpec(MeasureSpec.makeMeasureSpec(getWidth(), MeasureSpec.UNSPECIFIED), getPaddingLeft() + getPaddingRight(), lp.width),
                getChildMeasureSpec(mHeightMeasureSpec, getPaddingTop() + getPaddingBottom(), lp.height));
        }
        int wide = view.getMeasuredWidth(), high = view.getMeasuredHeight(), left = right ? x : x - wide;
        int room = getHeight() - getPaddingBottom() - getPaddingTop() - high, top = getPaddingTop();
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.CENTER_VERTICAL) top += room / 2;
        else if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM) top += room;
        view.layout(left, top, left + wide, top + high);
        return view;
    }

    private void fill() {
        mBlockLayoutRequests = true;
        int from = getPaddingLeft(), to = getWidth() - getPaddingRight();
        while (mFirstPosition > 0 && getChildAt(0).getLeft() - gap > from) {
            put(mFirstPosition - 1, getChildAt(0).getLeft() - gap, false);
            mFirstPosition--;
        }
        for (int next = mFirstPosition + getChildCount(); next < mItemCount; next++) {
            int x = getChildAt(getChildCount() - 1).getRight() + gap;
            if (x >= to) break;
            put(next, x, true);
        }
        mBlockLayoutRequests = false;
    }

    /** Moves all by so much, but not past the first or the last. Returns whether it came to an end. */
    private boolean move(int by) {
        if (getChildCount() == 0) return true;
        int edge = by < 0 ? mItemCount - 1 : 0;
        View last = getChildAt(edge - mFirstPosition);
        boolean stop = false;
        if (last != null) {
            int room = middle() - middle(last);
            if (by < 0 ? by <= room : by >= room) {
                by = by < 0 ? Math.min(0, room) : Math.max(0, room);
                stop = true;
            }
        }
        for (int i = getChildCount() - 1; i >= 0; i--) getChildAt(i).offsetLeftAndRight(by);
        int from = getPaddingLeft(), to = getWidth() - getPaddingRight();
        while (getChildCount() > 1 && getChildAt(getChildCount() - 1).getLeft() > to) removeViewsInLayout(getChildCount() - 1, 1);
        while (getChildCount() > 1 && getChildAt(0).getRight() < from) {
            removeViewsInLayout(0, 1);
            mFirstPosition++;
        }
        fill();
        nearest();
        onScrollChanged(0, 0, 0, 0);
        invalidate();
        return stop;
    }

    private void nearest() {
        int center = middle(), best = 0, least = Integer.MAX_VALUE;
        for (int i = getChildCount() - 1; i >= 0; i--) {
            int away = Math.abs(middle(getChildAt(i)) - center);
            if (away > least) continue;
            least = away;
            best = i;
        }
        int position = mFirstPosition + best;
        if (position == mSelectedPosition) return;
        setSelectedPositionInt(position);
        setNextSelectedPositionInt(position);
        mark();
        checkSelectionChanged();
    }

    private void mark() {
        View chosen = getSelectedView();
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View child = getChildAt(i);
            child.setSelected(child == chosen);
            child.setFocusable(child == chosen);
        }
        if (chosen != null && hasFocus()) chosen.requestFocus();
    }

    @Override void selectionChanged() { if (!silent) super.selectionChanged(); }

    private void slide(int by) {
        if (by == 0) return;
        removeCallbacks(step);
        lastX = 0;
        scroller.startScroll(0, 0, by, 0, time);
        postOnAnimation(step);
    }

    private void step() {
        if (mItemCount == 0) {
            scroller.forceFinished(true);
            return;
        }
        boolean more = scroller.computeScrollOffset();
        int x = scroller.getCurrX(), most = Math.max(1, getWidth() - getPaddingLeft() - getPaddingRight() - 1);
        boolean end = move(Math.max(-most, Math.min(most, x - lastX)));
        lastX = x;
        if (more && !end) {
            postOnAnimation(step);
            return;
        }
        scroller.forceFinished(true);
        settle();
    }

    /** The nearest one goes to the middle. */
    private void settle() {
        View chosen = getSelectedView();
        if (chosen == null) return;
        int by = middle() - middle(chosen);
        if (by != 0) {
            slide(by);
        } else if (silent) {
            silent = false;
            super.selectionChanged();
        }
    }

    // ---- Touches

    @Override public boolean onTouchEvent(MotionEvent event) {
        boolean handled = gestures.onTouchEvent(event);
        if (event.getAction() == MotionEvent.ACTION_UP) up();
        else if (event.getAction() == MotionEvent.ACTION_CANCEL) up();
        return handled;
    }

    private void up() {
        if (scroller.isFinished()) settle();
        release();
    }

    private void release() {
        if (held != null) held.setPressed(false);
        held = null;
        setPressed(false);
    }

    @Override public boolean onDown(MotionEvent e) {
        removeCallbacks(step);
        scroller.forceFinished(true);
        touched = pointToPosition((int) e.getX(), (int) e.getY());
        held = touched >= 0 ? getChildAt(touched - mFirstPosition) : null;
        if (held != null) held.setPressed(true);
        moved = false;
        return true;
    }

    @Override public boolean onSingleTapUp(MotionEvent e) {
        if (touched < 0) return false;
        to(touched);
        if (tellsOther || touched == mSelectedPosition) performItemClick(getChildAt(touched - mFirstPosition), touched, mAdapter.getItemId(touched));
        return true;
    }

    private boolean to(int position) {
        View child = getChildAt(position - mFirstPosition);
        if (child == null) return false;
        slide(middle() - middle(child));
        return true;
    }

    @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
        if (!tellsWhileFlying) {
            removeCallbacks(speak);
            silent = true;
        }
        removeCallbacks(step);
        lastX = 0;
        scroller.fling(0, 0, (int) velocityX, 0, -Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2, 0, 0);
        postOnAnimation(step);
        return true;
    }

    @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        if (!tellsWhileFlying) {
            silent = true;
            // Who holds still for a moment wants to see it all the same.
            removeCallbacks(speak);
            if (!moved) postDelayed(speak, 250);
        }
        if (!moved) release();
        move(-(int) distanceX);
        moved = true;
        return true;
    }

    @Override public void onShowPress(MotionEvent e) {}

    @Override public void onLongPress(MotionEvent e) {
        if (touched < 0) return;
        longPress(getChildAt(touched - mFirstPosition), touched, e.getX(), e.getY(), true);
    }

    private boolean longPress(View view, int position, float x, float y, boolean placed) {
        if (view == null) return false;
        long id = mAdapter.getItemId(position);
        boolean handled = getOnItemLongClickListener() != null && getOnItemLongClickListener().onItemLongClick(this, view, position, id);
        if (!handled) {
            menuInfo = new AdapterContextMenuInfo(view, position, id);
            handled = placed ? super.showContextMenuForChild(view, x - view.getLeft(), y - view.getTop()) : super.showContextMenuForChild(view);
        }
        if (handled) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        return handled;
    }

    @Override protected ContextMenu.ContextMenuInfo getContextMenuInfo() { return menuInfo; }

    @Override public boolean showContextMenuForChild(View originalView) {
        int position = getPositionForView(originalView);
        return position >= 0 && longPress(originalView, position, 0, 0, false);
    }

    @Override public boolean showContextMenuForChild(View originalView, float x, float y) {
        int position = getPositionForView(originalView);
        return position >= 0 && longPress(originalView, position, x + originalView.getLeft(), y + originalView.getTop(), true);
    }

    @Override public boolean showContextMenu() { return isPressed() && mSelectedPosition >= 0 && longPress(getSelectedView(), mSelectedPosition, 0, 0, false); }

    @Override public boolean showContextMenu(float x, float y) {
        return isPressed() && mSelectedPosition >= 0 && longPress(getSelectedView(), mSelectedPosition, x, y, true);
    }

    // Only the chosen one shows such a state, not all of them.
    @Override public void dispatchSetSelected(boolean selected) {}
    @Override protected void dispatchSetPressed(boolean pressed) { if (getSelectedView() != null) getSelectedView().setPressed(pressed); }

    // ---- Keys

    @Override public boolean dispatchKeyEvent(KeyEvent event) { return event.dispatch(this, null, null); }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT: {
                int next = mSelectedPosition + (keyCode == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
                if (next < 0 || next >= mItemCount || !to(next)) break;
                playSoundEffect(keyCode == KeyEvent.KEYCODE_DPAD_LEFT ? SoundEffectConstants.NAVIGATION_LEFT : SoundEffectConstants.NAVIGATION_RIGHT);
                return true;
            }
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: okDown = true; break;
            default:
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (!KeyEvent.isConfirmKey(keyCode)) return super.onKeyUp(keyCode, event);
        if (okDown && mItemCount > 0) {
            dispatchSetPressed(true);
            postDelayed(() -> dispatchSetPressed(false), ViewConfiguration.getPressedStateDuration());
            performItemClick(getSelectedView(), mSelectedPosition, mAdapter.getItemId(mSelectedPosition));
        }
        okDown = false;
        return true;
    }

    /** The chosen one over its neighbours. */
    @Override protected int getChildDrawingOrder(int childCount, int i) {
        int chosen = mSelectedPosition - mFirstPosition;
        if (chosen < 0 || chosen >= childCount) return i;
        return i == childCount - 1 ? chosen : i >= chosen ? childCount - 1 - (i - chosen) : i;
    }

    @Override protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        View chosen = getSelectedView();
        if (!gainFocus || chosen == null) return;
        chosen.requestFocus(direction);
        chosen.setSelected(true);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(step);
        removeCallbacks(speak);
        scroller.forceFinished(true);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.Gallery"; }
}
