// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.R.attr;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.EdgeEffect;
import android.widget.FrameLayout;
import android.widget.OverScroller;

/** What scrolls in one direction, and has one child that may be longer than itself. */
public abstract class Scrolls extends FrameLayout {
    private static final int[] LOOK = {attr.fillViewport};
    private final boolean down;
    private final OverScroller scroller;
    private final EdgeEffect before, after;
    private final int slop, slow, fast;
    private boolean fill, smooth = true, moving;
    private float last, start;
    private int finger = -1;
    private VelocityTracker speed;
    private View shownAfter;
    private final int[] used = new int[2], shift = new int[2];

    protected Scrolls(Context context, AttributeSet attrs, int style, int otherwise, boolean down) {
        super(context, attrs, style, otherwise);
        this.down = down;
        scroller = new OverScroller(context);
        before = new EdgeEffect(context);
        after = new EdgeEffect(context);
        ViewConfiguration rules = ViewConfiguration.get(context);
        slop = rules.getScaledTouchSlop();
        slow = rules.getScaledMinimumFlingVelocity();
        fast = rules.getScaledMaximumFlingVelocity();
        setFocusable(true);
        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
        setWillNotDraw(false);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        fill = a.getBoolean(0, false);
        a.recycle();
    }

    public boolean shouldDelayChildPressedState() { return true; }
    public boolean isFillViewport() { return fill; }
    public void setFillViewport(boolean on) { if (fill == on) return; fill = on; requestLayout(); }
    public boolean isSmoothScrollingEnabled() { return smooth; }
    public void setSmoothScrollingEnabled(boolean on) { smooth = on; }
    public void setEdgeEffectColor(int color) { before.setColor(color); after.setColor(color); }
    private int at() { return down ? getScrollY() : getScrollX(); }
    private int room() { return down ? getHeight() - getPaddingTop() - getPaddingBottom() : getWidth() - getPaddingLeft() - getPaddingRight(); }
    public int getMaxScrollAmount() { return room() / 2; }

    /** How far it can be scrolled. */
    private int range() {
        if (getChildCount() == 0) return 0;
        View child = getChildAt(0);
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        int size = down ? child.getHeight() + lp.topMargin + lp.bottomMargin : child.getWidth() + lp.leftMargin + lp.rightMargin;
        return Math.max(0, size - room());
    }

    protected void measureChild(View child, int width, int height) {
        ViewGroup.LayoutParams lp = child.getLayoutParams();
        int across = down ? getChildMeasureSpec(width, getPaddingLeft() + getPaddingRight(), lp.width) : getChildMeasureSpec(height, getPaddingTop() + getPaddingBottom(), lp.height);
        int along = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        child.measure(down ? across : along, down ? along : across);
    }

    protected void measureChildWithMargins(View child, int width, int usedWidth, int height, int usedHeight) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        int across = down ? getChildMeasureSpec(width, getPaddingLeft() + getPaddingRight() + lp.leftMargin + lp.rightMargin + usedWidth, lp.width)
            : getChildMeasureSpec(height, getPaddingTop() + getPaddingBottom() + lp.topMargin + lp.bottomMargin + usedHeight, lp.height);
        int along = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        child.measure(down ? across : along, down ? along : across);
    }

    protected void onMeasure(int width, int height) {
        super.onMeasure(width, height);
        if (!fill || MeasureSpec.getMode(down ? height : width) == MeasureSpec.UNSPECIFIED || getChildCount() == 0) return;
        View child = getChildAt(0);
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        int acrossPadding = getPaddingLeft() + getPaddingRight() + lp.leftMargin + lp.rightMargin, alongPadding = getPaddingTop() + getPaddingBottom() + lp.topMargin + lp.bottomMargin;
        int least = down ? getMeasuredHeight() - alongPadding : getMeasuredWidth() - acrossPadding;
        if ((down ? child.getMeasuredHeight() : child.getMeasuredWidth()) >= least) return;
        int along = MeasureSpec.makeMeasureSpec(least, MeasureSpec.EXACTLY);
        child.measure(down ? getChildMeasureSpec(width, acrossPadding, lp.width) : along, down ? along : getChildMeasureSpec(height, alongPadding, lp.height));
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        // What is longer than the view begins at its start, and not in the middle.
        if (getChildCount() > 0) {
            View child = getChildAt(0);
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            if (range() > 0) {
                if (down) child.offsetTopAndBottom(getPaddingTop() + lp.topMargin - child.getTop());
                else child.offsetLeftAndRight(getPaddingLeft() + lp.leftMargin - child.getLeft());
            }
        }
        if (shownAfter != null && shownAfter.getParent() != null) show(shownAfter, false);
        shownAfter = null;
        scrollTo(getScrollX(), getScrollY());
    }

    public void scrollTo(int x, int y) {
        int to = Math.max(0, Math.min(range(), down ? y : x));
        super.scrollTo(down ? Math.max(0, x) : to, down ? to : Math.max(0, y));
    }

    // ---- Fingers

    private void begin() { if (speed == null) speed = VelocityTracker.obtain(); else speed.clear(); }

    private void end() {
        moving = false;
        finger = -1;
        if (speed != null) speed.recycle();
        speed = null;
        before.onRelease();
        after.onRelease();
        stopNestedScroll();
    }

    private float place(MotionEvent event, int index) { return down ? event.getY(index) : event.getX(index); }

    public boolean onInterceptTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE && moving) return true;
        if (!canMove()) return false;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                start = last = place(event, 0);
                finger = event.getPointerId(0);
                begin();
                speed.addMovement(event);
                scroller.computeScrollOffset();
                moving = !scroller.isFinished();
                startNestedScroll(down ? SCROLL_AXIS_VERTICAL : SCROLL_AXIS_HORIZONTAL);
                break;
            case MotionEvent.ACTION_MOVE:
                int index = event.findPointerIndex(finger);
                if (index < 0) break;
                float now = place(event, index);
                if (speed != null) speed.addMovement(event);
                if (Math.abs(now - start) > slop && (getNestedScrollAxes() & (down ? SCROLL_AXIS_VERTICAL : SCROLL_AXIS_HORIZONTAL)) == 0) {
                    moving = true;
                    last = now;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                end();
                break;
        }
        return moving;
    }

    private boolean canMove() { return at() != 0 || range() > 0; }

    public boolean onTouchEvent(MotionEvent event) {
        if (speed == null) begin();
        speed.addMovement(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getChildCount() == 0) return false;
                if (!scroller.isFinished()) {
                    moving = true;
                    scroller.abortAnimation();
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                start = last = place(event, 0);
                finger = event.getPointerId(0);
                startNestedScroll(down ? SCROLL_AXIS_VERTICAL : SCROLL_AXIS_HORIZONTAL);
                break;
            case MotionEvent.ACTION_MOVE:
                int index = event.findPointerIndex(finger);
                if (index < 0) break;
                float now = place(event, index);
                if (!moving && Math.abs(now - start) > slop) {
                    moving = true;
                    last = start + Math.copySign(slop, now - start);
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (!moving) break;
                drag(Math.round(last - now), down ? event.getX(index) : event.getY(index));
                last = now + (down ? shift[1] : shift[0]);
                break;
            case MotionEvent.ACTION_UP:
                if (moving) {
                    speed.computeCurrentVelocity(1000, fast);
                    int v = -Math.round(down ? speed.getYVelocity(finger) : speed.getXVelocity(finger));
                    if (Math.abs(v) > slow) throwIt(v);
                }
                end();
                break;
            case MotionEvent.ACTION_CANCEL:
                end();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                finger = event.getPointerId(event.getActionIndex());
                last = place(event, event.getActionIndex());
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) == finger) {
                    int other = event.getActionIndex() == 0 ? 1 : 0;
                    finger = event.getPointerId(other);
                    last = start = place(event, other);
                    speed.clear();
                }
                break;
        }
        return true;
    }

    private void drag(int by, float side) {
        shift[0] = shift[1] = used[0] = used[1] = 0;
        if (dispatchNestedPreScroll(down ? 0 : by, down ? by : 0, used, shift)) by -= used[down ? 1 : 0];
        int from = at(), range = range(), to = Math.max(0, Math.min(range, from + by)), rest = from + by - to;
        if (to != from) {
            if (down) super.scrollTo(getScrollX(), to);
            else super.scrollTo(to, getScrollY());
        }
        int oldX = shift[0], oldY = shift[1];
        if (dispatchNestedScroll(down ? 0 : to - from, down ? to - from : 0, down ? 0 : rest, down ? rest : 0, shift)) {
            shift[0] += oldX;
            shift[1] += oldY;
        } else if (rest != 0 && getOverScrollMode() != OVER_SCROLL_NEVER && (range > 0 || getOverScrollMode() == OVER_SCROLL_ALWAYS)) {
            float part = side / Math.max(1, down ? getWidth() : getHeight());
            if (rest < 0) before.onPull((float) rest / Math.max(1, room()), down ? part : 1 - part);
            else after.onPull((float) rest / Math.max(1, room()), down ? 1 - part : part);
            postInvalidateOnAnimation();
        }
    }

    private void throwIt(int v) {
        boolean can = (at() > 0 || v > 0) && (at() < range() || v < 0);
        float x = down ? 0 : v, y = down ? v : 0;
        if (dispatchNestedPreFling(x, y)) return;
        dispatchNestedFling(x, y, can);
        if (can) fling(v);
    }

    public void fling(int v) {
        if (getChildCount() == 0) return;
        if (down) scroller.fling(getScrollX(), getScrollY(), 0, v, 0, 0, 0, range());
        else scroller.fling(getScrollX(), getScrollY(), v, 0, 0, range(), 0, 0);
        postInvalidateOnAnimation();
    }

    public void computeScroll() {
        if (!scroller.computeScrollOffset()) return;
        int from = at(), to = down ? scroller.getCurrY() : scroller.getCurrX(), range = range();
        if (to != from) {
            if (down) super.scrollTo(getScrollX(), Math.max(0, Math.min(range, to)));
            else super.scrollTo(Math.max(0, Math.min(range, to)), getScrollY());
            if (getOverScrollMode() != OVER_SCROLL_NEVER && range > 0) {
                if (to <= 0 && from > 0) before.onAbsorb((int) scroller.getCurrVelocity());
                else if (to >= range && from < range) after.onAbsorb((int) scroller.getCurrVelocity());
            }
        }
        postInvalidateOnAnimation();
    }

    public void draw(Canvas canvas) {
        super.draw(canvas);
        if (before.isFinished() && after.isFinished()) return;
        int width = getWidth(), height = getHeight();
        boolean again = false;
        int count = canvas.save();
        canvas.translate(getScrollX(), getScrollY());
        if (!before.isFinished()) {
            int inner = canvas.save();
            if (!down) {
                canvas.rotate(270);
                canvas.translate(-height, 0);
            }
            before.setSize(down ? width : height, down ? height : width);
            again |= before.draw(canvas);
            canvas.restoreToCount(inner);
        }
        if (!after.isFinished()) {
            if (down) {
                canvas.translate(0, height);
                canvas.rotate(180, width / 2f, 0);
            } else {
                canvas.rotate(90);
                canvas.translate(0, -width);
            }
            after.setSize(down ? width : height, down ? height : width);
            again |= after.draw(canvas);
        }
        canvas.restoreToCount(count);
        if (again) postInvalidateOnAnimation();
    }

    public void requestDisallowInterceptTouchEvent(boolean disallow) {
        if (disallow && speed != null) {
            speed.recycle();
            speed = null;
        }
        super.requestDisallowInterceptTouchEvent(disallow);
    }

    // ---- Others who move it

    public final void smoothScrollBy(int dx, int dy) {
        if (getChildCount() == 0) return;
        scroller.abortAnimation();
        int from = at(), by = Math.max(0, Math.min(range(), from + (down ? dy : dx))) - from;
        if (by == 0) return;
        scroller.startScroll(getScrollX(), getScrollY(), down ? 0 : by, down ? by : 0, 300);
        postInvalidateOnAnimation();
    }

    public final void smoothScrollTo(int x, int y) { smoothScrollBy(x - getScrollX(), y - getScrollY()); }
    private void go(int by) { if (by != 0) if (smooth) smoothScrollBy(down ? 0 : by, down ? by : 0); else scrollBy(down ? 0 : by, down ? by : 0); }

    protected boolean toEnd(boolean end) { go(end ? range() - at() : -at()); return true; }

    /** A page or half of one, as keys do. */
    protected boolean page(boolean forward, boolean whole) {
        int by = whole ? room() : room() / 2;
        go(forward ? Math.min(by, range() - at()) : -Math.min(by, at()));
        return true;
    }

    /** How far it has to go so that an area is seen. */
    protected int distance(Rect area) {
        if (getChildCount() == 0) return 0;
        int start = down ? area.top : area.left, end = down ? area.bottom : area.right, from = at(), to = from + room();
        int by = end > to && start > from ? end - start > room() ? start - from : end - to : start < from && end < to ? end - start > room() ? end - to : start - from : 0;
        return Math.max(-from, Math.min(range() - from, by));
    }

    private void show(View view, boolean smoothly) {
        Rect area = new Rect();
        view.getDrawingRect(area);
        offsetDescendantRectToMyCoords(view, area);
        area.offset(down ? 0 : -getPaddingLeft(), down ? -getPaddingTop() : 0);
        int by = distance(area);
        if (by == 0) return;
        if (smoothly) go(by);
        else scrollBy(down ? 0 : by, down ? by : 0);
    }

    public void requestChildFocus(View child, View focused) {
        if (focused != null && focused.getRevealOnFocusHint()) {
            if (isLayoutRequested()) shownAfter = focused;
            else show(focused, true);
        }
        super.requestChildFocus(child, focused);
    }

    public boolean requestChildRectangleOnScreen(View child, Rect area, boolean immediate) {
        area.offset(child.getLeft() - child.getScrollX(), child.getTop() - child.getScrollY());
        int by = distance(area);
        if (by == 0) return false;
        if (immediate) scrollBy(down ? 0 : by, down ? by : 0);
        else go(by);
        return true;
    }

    protected int computeVerticalScrollRange() { return down ? range() + room() : super.computeVerticalScrollRange(); }
    protected int computeVerticalScrollExtent() { return down ? room() : super.computeVerticalScrollExtent(); }
    protected int computeVerticalScrollOffset() { return Math.max(0, super.computeVerticalScrollOffset()); }
    protected int computeHorizontalScrollRange() { return down ? super.computeHorizontalScrollRange() : range() + room(); }
    protected int computeHorizontalScrollExtent() { return down ? super.computeHorizontalScrollExtent() : room(); }
    public boolean onStartNestedScroll(View child, View target, int axes) { return down && (axes & SCROLL_AXIS_VERTICAL) != 0; }

    public void onNestedScroll(View target, int dx, int dy, int restX, int restY) {
        int from = getScrollY();
        scrollBy(0, restY);
        int moved = getScrollY() - from;
        dispatchNestedScroll(0, moved, 0, restY - moved, null);
    }

    public boolean onNestedFling(View target, float vx, float vy, boolean used) {
        if (used) return false;
        throwIt((int) vy);
        return true;
    }

    private void one() { if (getChildCount() > 0) throw new IllegalStateException(getClass().getSimpleName() + " can host only one direct child"); }
    public void addView(View child) { one(); super.addView(child); }
    public void addView(View child, int index) { one(); super.addView(child, index); }
    public void addView(View child, ViewGroup.LayoutParams params) { one(); super.addView(child, params); }
    public void addView(View child, int index, ViewGroup.LayoutParams params) { one(); super.addView(child, index, params); }
}
