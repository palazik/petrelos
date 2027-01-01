// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Context;
import android.util.AttributeSet;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import petrel.Looks;

/** Cards behind each other. The front one is pushed down to see the next, and pulled back from there. */
public class StackView extends AdapterViewAnimator {
    private static final int SEEN = 4;

    private float downX, downY, dragged;
    private boolean drags;
    private VelocityTracker speed;
    private final int slop;

    public StackView(Context context) { this(context, null); }
    public StackView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.stackViewStyle); }
    public StackView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public StackView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mActive = SEEN;
        mLoops = true;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    private static float size(int place) { return 1 - 0.07f * place; }
    private static float seen(int place) { return place >= SEEN - 1 ? 0.5f : 1; }

    private float up(int place) { return -place * getRoom() / (float) (SEEN - 1); }
    private int getRoom() { return Looks.dp(36); }
    private float far() { return getHeight() > 0 ? getHeight() : Looks.dp(400); }

    @Override Animator animator(View view, int from, int to, boolean leaves, boolean animate) {
        // Ahead of the front is below the screen; behind the last is small and clear.
        boolean below = leaves && to < 0;
        float size = leaves ? below ? 1 : size(SEEN) : size(to), y = leaves ? below ? far() : up(SEEN) : up(to), alpha = leaves ? 0 : seen(to);
        if (from == NO_PLACE) {
            boolean front = to == 0;
            view.setScaleX(front ? 1 : size(SEEN));
            view.setScaleY(front ? 1 : size(SEEN));
            view.setTranslationY(front ? far() : up(SEEN));
            view.setAlpha(0);
        }
        if (!animate || getWidth() == 0) {
            view.setScaleX(size);
            view.setScaleY(size);
            view.setTranslationY(y);
            view.setAlpha(alpha);
            return null;
        }
        ObjectAnimator out = ObjectAnimator.ofPropertyValuesHolder(view, PropertyValuesHolder.ofFloat("scaleX", size), PropertyValuesHolder.ofFloat("scaleY", size),
            PropertyValuesHolder.ofFloat("translationY", y), PropertyValuesHolder.ofFloat("alpha", alpha));
        out.setInterpolator(new DecelerateInterpolator(1.5f));
        return out.setDuration(260);
    }

    @Override public void showNext() { super.showNext(); }
    @Override public void showPrevious() { super.showPrevious(); }
    @Override public void advance() { if (getAdapter() != null && getAdapter().getCount() > 1) showNext(); }

    @Override public boolean onGenericMotionEvent(MotionEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_CLASS_POINTER) != 0 && event.getAction() == MotionEvent.ACTION_SCROLL) {
            float way = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if (way != 0) {
                if (way < 0) showNext();
                else showPrevious();
                return true;
            }
        }
        return super.onGenericMotionEvent(event);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            drags = false;
        }
        return ev.getActionMasked() == MotionEvent.ACTION_MOVE && begins(ev);
    }

    private boolean begins(MotionEvent ev) {
        float x = Math.abs(ev.getX() - downX), y = Math.abs(ev.getY() - downY);
        if (drags || y <= slop || y <= x || mShown.size() < 2) return drags;
        drags = true;
        dragged = 0;
        downY = ev.getY();
        lift();
        if (speed == null) speed = VelocityTracker.obtain();
        speed.clear();
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            drags = false;
            super.onTouchEvent(ev);
            return true;
        }
        if (!drags && !(action == MotionEvent.ACTION_MOVE && begins(ev))) return super.onTouchEvent(ev);
        speed.addMovement(ev);
        View front = getCurrentView();
        if (action == MotionEvent.ACTION_MOVE) {
            dragged = ev.getY() - downY;
            // Upwards there is nothing to push it to: it only gives way a little.
            if (front != null) front.setTranslationY(dragged > 0 ? dragged : dragged / 4);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            drags = false;
            speed.computeCurrentVelocity(1000);
            float way = speed.getYVelocity(), fast = ViewConfiguration.get(getContext()).getScaledMinimumFlingVelocity() * 4;
            boolean up = action == MotionEvent.ACTION_UP;
            if (up && dragged > 0 && (way > fast || way > -fast && dragged > getHeight() / 3f)) {
                showNext();
            } else {
                if (front != null) front.animate().translationY(0).setDuration(200).start();
                if (up && dragged < 0 && (way < -fast || -dragged > getHeight() / 3f)) showPrevious();
            }
        }
        return true;
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int wide = Math.max(0, getMeasuredWidth() - getPaddingLeft() - getPaddingRight());
        int high = getMeasuredHeight() - getPaddingTop() - getPaddingBottom();
        if (MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.EXACTLY) {
            int full = getMeasuredHeight() + getRoom();
            if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST) full = Math.min(full, MeasureSpec.getSize(heightMeasureSpec));
            setMeasuredDimension(getMeasuredWidth(), full);
            high = full - getPaddingTop() - getPaddingBottom();
        }
        high = Math.max(0, high - getRoom());
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(wide, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(high, MeasureSpec.EXACTLY));
        }
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.offsetTopAndBottom(getRoom());
            child.setPivotX(child.getWidth() / 2f);
            child.setPivotY(0);
        }
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.StackView"; }
}
