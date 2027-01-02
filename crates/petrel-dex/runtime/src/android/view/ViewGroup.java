// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.R.attr;
import android.animation.LayoutTransition;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.accessibility.AccessibilityEvent;
import android.view.animation.Animation;
import android.view.animation.LayoutAnimationController;
import android.view.animation.Transformation;
import java.util.ArrayList;
import petrel.ViewRoot;

public abstract class ViewGroup extends View implements ViewParent, ViewManager {
    public static final int FOCUS_BEFORE_DESCENDANTS = 131072, FOCUS_AFTER_DESCENDANTS = 262144,
        FOCUS_BLOCK_DESCENDANTS = 393216, PERSISTENT_NO_CACHE = 0, PERSISTENT_ANIMATION_CACHE = 1,
        PERSISTENT_SCROLLING_CACHE = 2, PERSISTENT_ALL_CACHES = 3, LAYOUT_MODE_CLIP_BOUNDS = 0,
        LAYOUT_MODE_OPTICAL_BOUNDS = 1;
    protected static final int FLAG_USE_CHILD_DRAWING_ORDER = 1024, FLAG_SUPPORT_STATIC_TRANSFORMATIONS = 2048,
        FLAG_DISALLOW_INTERCEPT = 524288, CLIP_TO_PADDING_MASK = 34;
    public static int LAYOUT_MODE_DEFAULT = LAYOUT_MODE_CLIP_BOUNDS;

    public interface OnHierarchyChangeListener {
        void onChildViewAdded(View parent, View child);
        void onChildViewRemoved(View parent, View child);
    }

    public static class LayoutParams {
        public static final int FILL_PARENT = -1, MATCH_PARENT = -1, WRAP_CONTENT = -2;
        private static final int[] LOOK = {attr.layout_width, attr.layout_height, attr.layoutAnimation};

        public int width, height;
        public LayoutAnimationController.AnimationParameters layoutAnimationParameters;

        public LayoutParams(Context context, AttributeSet attrs) {
            TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
            setBaseAttributes(a, 0, 1);
            a.recycle();
        }

        public LayoutParams(int width, int height) {
            this.width = width;
            this.height = height;
        }

        public LayoutParams(LayoutParams other) { this(other.width, other.height); }
        LayoutParams() {}

        protected void setBaseAttributes(TypedArray a, int width, int height) {
            this.width = a.getLayoutDimension(width, "layout_width");
            this.height = a.getLayoutDimension(height, "layout_height");
        }

        public void resolveLayoutDirection(int direction) {}
    }

    public static class MarginLayoutParams extends LayoutParams {
        private static final int[] LOOK = {attr.layout_width, attr.layout_height, attr.layout_margin, attr.layout_marginLeft, attr.layout_marginTop, attr.layout_marginRight,
            attr.layout_marginBottom, attr.layout_marginStart, attr.layout_marginEnd, attr.layout_marginHorizontal, attr.layout_marginVertical};

        public int leftMargin, topMargin, rightMargin, bottomMargin;
        private boolean start, end;

        public MarginLayoutParams(Context context, AttributeSet attrs) {
            TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
            setBaseAttributes(a, 0, 1);
            int all = a.getDimensionPixelSize(2, -1);
            if (all >= 0) {
                leftMargin = topMargin = rightMargin = bottomMargin = all;
            } else {
                int across = a.getDimensionPixelSize(9, -1), along = a.getDimensionPixelSize(10, -1);
                leftMargin = across >= 0 ? across : a.getDimensionPixelSize(3, 0);
                rightMargin = across >= 0 ? across : a.getDimensionPixelSize(5, 0);
                topMargin = along >= 0 ? along : a.getDimensionPixelSize(4, 0);
                bottomMargin = along >= 0 ? along : a.getDimensionPixelSize(6, 0);
                if (a.hasValue(7)) setMarginStart(a.getDimensionPixelSize(7, 0));
                if (a.hasValue(8)) setMarginEnd(a.getDimensionPixelSize(8, 0));
            }
            a.recycle();
        }

        public MarginLayoutParams(int width, int height) { super(width, height); }
        public MarginLayoutParams(LayoutParams other) { super(other); }

        public MarginLayoutParams(MarginLayoutParams other) {
            super(other.width, other.height);
            setMargins(other.leftMargin, other.topMargin, other.rightMargin, other.bottomMargin);
            start = other.start;
            end = other.end;
        }

        public void setMargins(int left, int top, int right, int bottom) {
            leftMargin = left;
            topMargin = top;
            rightMargin = right;
            bottomMargin = bottom;
        }

        public void setMarginsRelative(int start, int top, int end, int bottom) {
            setMargins(start, top, end, bottom);
            this.start = this.end = true;
        }

        public void setMarginStart(int start) {
            leftMargin = start;
            this.start = true;
        }

        public void setMarginEnd(int end) {
            rightMargin = end;
            this.end = true;
        }

        public int getMarginStart() { return leftMargin; }
        public int getMarginEnd() { return rightMargin; }
        public boolean isMarginRelative() { return start || end; }
        public void setLayoutDirection(int direction) {}
        public int getLayoutDirection() { return View.LAYOUT_DIRECTION_LTR; }
    }

    private static final int[] LOOK = {attr.clipChildren, attr.clipToPadding, attr.descendantFocusability, attr.animateLayoutChanges, attr.splitMotionEvents,
        attr.layoutAnimation, attr.touchscreenBlocksFocus, attr.transitionGroup};

    private View[] children = new View[4];
    private int count;
    private boolean clipChildren = true, clipToPadding = true, ordered, noIntercept, suppressed, late, transformed, group, groupSet, lifted, split = true;
    private int focusability = FOCUS_BEFORE_DESCENDANTS, axes, indicators;
    private View focused, target;
    private OnHierarchyChangeListener watcher;
    private LayoutTransition transition;
    private LayoutAnimationController entrance;
    private Animation.AnimationListener entranceWatcher;
    private ArrayList<View> leaving;

    public ViewGroup(Context context) {
        super(context);
        setWillNotDraw(true);
    }

    public ViewGroup(Context context, AttributeSet attrs) { this(context, attrs, 0, 0); }
    public ViewGroup(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public ViewGroup(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        setWillNotDraw(true);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        clipChildren = a.getBoolean(0, true);
        clipToPadding = a.getBoolean(1, true);
        focusability = new int[] {FOCUS_BEFORE_DESCENDANTS, FOCUS_AFTER_DESCENDANTS, FOCUS_BLOCK_DESCENDANTS}[a.getInt(2, 0) % 3];
        if (a.getBoolean(3, false)) setLayoutTransition(new LayoutTransition());
        split = a.getBoolean(4, true);
        int motion = a.getResourceId(5, 0);
        if (motion != 0) setLayoutAnimation(android.view.animation.AnimationUtils.loadLayoutAnimation(context, motion));
        if (a.hasValue(7)) setTransitionGroup(a.getBoolean(7, false));
        a.recycle();
    }

    // ---- Children

    public int getChildCount() { return count; }
    public View getChildAt(int index) { return index < 0 || index >= count ? null : children[index]; }

    public int indexOfChild(View child) {
        for (int i = 0; i < count; i++) if (children[i] == child) return i;
        return -1;
    }

    public void addView(View child) { addView(child, -1); }

    public void addView(View child, int index) {
        if (child == null) throw new IllegalArgumentException("Cannot add a null child view to a ViewGroup");
        LayoutParams params = child.getLayoutParams();
        if (params == null) {
            params = generateDefaultLayoutParams();
            if (params == null) throw new IllegalArgumentException("generateDefaultLayoutParams() cannot return null");
        }
        addView(child, index, params);
    }

    public void addView(View child, int width, int height) {
        LayoutParams params = generateDefaultLayoutParams();
        params.width = width;
        params.height = height;
        addView(child, -1, params);
    }

    public void addView(View child, LayoutParams params) { addView(child, -1, params); }

    public void addView(View child, int index, LayoutParams params) {
        if (child == null) throw new IllegalArgumentException("Cannot add a null child view to a ViewGroup");
        requestLayout();
        invalidate();
        add(child, index, params, false);
    }

    protected boolean addViewInLayout(View child, int index, LayoutParams params) { return addViewInLayout(child, index, params, false); }

    protected boolean addViewInLayout(View child, int index, LayoutParams params, boolean quiet) {
        add(child, index, params, quiet);
        return true;
    }

    protected void cleanupLayoutState(View child) {}

    private void add(View child, int index, LayoutParams params, boolean quiet) {
        if (child.getParent() != null) {
            throw new IllegalStateException("The specified child already has a parent. You must call removeView() on the child's parent first.");
        }
        if (child == this) throw new IllegalArgumentException("a view cannot hold itself");
        if (!checkLayoutParams(params)) params = generateLayoutParams(params);
        child.params = params;
        attach(child, index);
        if (!quiet) child.requestLayout();
        if (child.hasFocus()) requestChildFocus(child, child.findFocus());
        ViewRoot root = this.root;
        if (root != null) child.dispatchAttachedToWindow(root);
        childHasTransientStateChanged(child, child.hasTransientState());
        petrelDirty();
        onViewAdded(child);
        if (watcher != null) watcher.onChildViewAdded(this, child);
        if (transition != null) transition.addChild(this, child);
    }

    private void attach(View child, int index) {
        if (index < 0 || index > count) {
            if (index > count) throw new IndexOutOfBoundsException("index=" + index + " count=" + count);
            index = count;
        }
        if (count == children.length) children = java.util.Arrays.copyOf(children, count * 2);
        if (index < count) System.arraycopy(children, index, children, index + 1, count - index);
        children[index] = child;
        count++;
        child.parent = this;
    }

    private View detach(int index) {
        View child = children[index];
        System.arraycopy(children, index + 1, children, index, count - index - 1);
        children[--count] = null;
        child.parent = null;
        if (target == child) target = null;
        return child;
    }

    public void onViewAdded(View child) {}
    public void onViewRemoved(View child) {}
    public void setOnHierarchyChangeListener(OnHierarchyChangeListener one) { watcher = one; }

    public void updateViewLayout(View child, LayoutParams params) {
        if (!checkLayoutParams(params)) throw new IllegalArgumentException("Invalid LayoutParams supplied to " + this);
        if (child.getParent() != this) throw new IllegalArgumentException("Given view not a child of " + this);
        child.setLayoutParams(params);
    }

    public void removeView(View child) {
        int index = indexOfChild(child);
        if (index >= 0) remove(index);
        requestLayout();
        invalidate();
    }

    public void removeViewInLayout(View child) { if (indexOfChild(child) >= 0) remove(indexOfChild(child)); }

    public void removeViewAt(int index) {
        remove(index);
        requestLayout();
        invalidate();
    }

    public void removeViews(int start, int number) {
        removeViewsInLayout(start, number);
        requestLayout();
        invalidate();
    }

    public void removeViewsInLayout(int start, int number) {
        if (start < 0 || number < 0 || start + number > count) throw new IndexOutOfBoundsException("start=" + start + " count=" + number + " size=" + count);
        for (int i = 0; i < number; i++) remove(start);
    }

    public void removeAllViews() {
        removeAllViewsInLayout();
        requestLayout();
        invalidate();
    }

    public void removeAllViewsInLayout() { while (count > 0) remove(count - 1); }

    private void remove(int index) {
        if (index < 0 || index >= count) throw new IndexOutOfBoundsException("index=" + index + " count=" + count);
        View child = children[index];
        if (transition != null) transition.removeChild(this, child);
        boolean had = child.hasFocus();
        if (child == focused) {
            child.unFocus(null);
            focused = null;
            if (had && parent != null) parent.clearChildFocus(this);
        }
        if (child.getAnimation() != null) child.setAnimation(null);
        if (child.root != null) child.dispatchDetachedFromWindow();
        if (child.hasTransientState()) childHasTransientStateChanged(child, false);
        detach(index);
        petrelDirty();
        onViewRemoved(child);
        if (watcher != null) watcher.onChildViewRemoved(this, child);
        if (had && root != null) root.focusMoved(child, null);
    }

    protected void removeDetachedView(View child, boolean animate) {
        if (child == focused) child.clearFocus();
        if (child.root != null) child.dispatchDetachedFromWindow();
        onViewRemoved(child);
        if (watcher != null) watcher.onChildViewRemoved(this, child);
    }

    protected void attachViewToParent(View child, int index, LayoutParams params) {
        child.params = params;
        attach(child, index);
        petrelDirty();
        if (child.hasFocus()) requestChildFocus(child, child.findFocus());
    }

    protected void detachViewFromParent(View child) { detachViewFromParent(indexOfChild(child)); }
    protected void detachViewFromParent(int index) { if (index >= 0) { detach(index); petrelDirty(); } }
    protected void detachViewsFromParent(int start, int number) { for (int i = 0; i < number; i++) detachViewFromParent(start); }
    protected void detachAllViewsFromParent() { while (count > 0) detach(count - 1); petrelDirty(); }

    public void bringChildToFront(View child) {
        int index = indexOfChild(child);
        if (index < 0) return;
        detach(index);
        attach(child, count);
        requestLayout();
        invalidate();
    }

    public void startViewTransition(View child) {
        if (child.parent != this) return;
        if (leaving == null) leaving = new ArrayList<>();
        leaving.add(child);
    }

    public void endViewTransition(View child) { if (leaving != null && leaving.remove(child)) petrelDirty(); }

    protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT); }
    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    protected LayoutParams generateLayoutParams(LayoutParams params) { return params; }
    protected boolean checkLayoutParams(LayoutParams params) { return params != null; }
    protected void onSetLayoutParams(View child, LayoutParams params) {}

    protected View petrelFind(int id) {
        if (getId() == id) return this;
        for (int i = 0; i < count; i++) {
            View found = children[i].petrelFind(id);
            if (found != null) return found;
        }
        return null;
    }

    protected View petrelFindTag(Object tag) {
        if (super.petrelFindTag(tag) != null) return this;
        for (int i = 0; i < count; i++) {
            View found = children[i].petrelFindTag(tag);
            if (found != null) return found;
        }
        return null;
    }

    public void findViewsWithText(ArrayList<View> out, CharSequence text, int flags) {
        super.findViewsWithText(out, text, flags);
        for (int i = 0; i < count; i++) children[i].findViewsWithText(out, text, flags);
    }

    void petrelSeen(View child, int old, int now) {
        if (transition == null) return;
        if (now == VISIBLE) transition.showChild(this, child, old);
        else transition.hideChild(this, child, now);
    }

    public LayoutTransition getLayoutTransition() { return transition; }
    public void setLayoutTransition(LayoutTransition transition) { this.transition = transition; }
    public LayoutAnimationController getLayoutAnimation() { return entrance; }
    public void setLayoutAnimation(LayoutAnimationController one) { entrance = one; starting = one != null; }
    public void startLayoutAnimation() { if (entrance != null) { starting = true; requestLayout(); } }
    public void scheduleLayoutAnimation() { starting = entrance != null; }
    public Animation.AnimationListener getLayoutAnimationListener() { return entranceWatcher; }
    public void setLayoutAnimationListener(Animation.AnimationListener one) { entranceWatcher = one; }
    protected boolean canAnimate() { return entrance != null; }
    private boolean starting;

    protected void attachLayoutAnimationParameters(View child, LayoutParams params, int index, int count) {
        LayoutAnimationController.AnimationParameters one = params.layoutAnimationParameters;
        if (one == null) params.layoutAnimationParameters = one = new LayoutAnimationController.AnimationParameters();
        one.index = index;
        one.count = count;
    }

    private void enter() {
        starting = false;
        for (int i = 0; i < count; i++) attachLayoutAnimationParameters(children[i], children[i].params, i, count);
        entrance.start();
        for (int i = 0; i < count; i++) {
            children[i].setAnimation(entrance.getAnimationForView(children[i]));
            children[i].animateStart();
        }
        if (entranceWatcher != null) post(() -> entranceWatcher.onAnimationStart(entrance.getAnimation()));
    }

    // ---- Measuring

    protected void measureChildren(int width, int height) { for (int i = 0; i < count; i++) if (children[i].getVisibility() != GONE) measureChild(children[i], width, height); }

    protected void measureChild(View child, int width, int height) {
        LayoutParams p = child.params;
        child.measure(getChildMeasureSpec(width, getPaddingLeft() + getPaddingRight(), p.width), getChildMeasureSpec(height, getPaddingTop() + getPaddingBottom(), p.height));
    }

    protected void measureChildWithMargins(View child, int width, int usedWidth, int height, int usedHeight) {
        MarginLayoutParams p = (MarginLayoutParams) child.params;
        child.measure(getChildMeasureSpec(width, getPaddingLeft() + getPaddingRight() + p.leftMargin + p.rightMargin + usedWidth, p.width),
            getChildMeasureSpec(height, getPaddingTop() + getPaddingBottom() + p.topMargin + p.bottomMargin + usedHeight, p.height));
    }

    public static int getChildMeasureSpec(int spec, int padding, int wanted) {
        int mode = spec & 0xc0000000, room = Math.max(0, (spec & 0x3fffffff) - padding);
        if (wanted >= 0) return wanted | MeasureSpec.EXACTLY;
        if (mode == MeasureSpec.UNSPECIFIED) return room;
        return wanted == LayoutParams.MATCH_PARENT && mode == MeasureSpec.EXACTLY ? room | MeasureSpec.EXACTLY : room | MeasureSpec.AT_MOST;
    }

    public final void layout(int l, int t, int r, int b) {
        if (suppressed) {
            late = true;
            return;
        }
        super.layout(l, t, r, b);
        if (starting && entrance != null && count > 0) enter();
    }

    public void suppressLayout(boolean on) {
        suppressed = on;
        if (!on && late) {
            late = false;
            requestLayout();
        }
    }

    public boolean isLayoutSuppressed() { return suppressed; }
    protected abstract void onLayout(boolean changed, int left, int top, int right, int bottom);
    public boolean shouldDelayChildPressedState() { return true; }
    public int getLayoutMode() { return LAYOUT_MODE_CLIP_BOUNDS; }
    public void setLayoutMode(int mode) {}

    public void offsetDescendantRectToMyCoords(View child, Rect area) { offset(child, area, 1); }
    public final void offsetRectIntoDescendantCoords(View child, Rect area) { offset(child, area, -1); }

    private void offset(View child, Rect area, int way) {
        if (child == this) return;
        View view = child;
        for (; view.parent instanceof View && view.parent != this; view = (View) view.parent) {
            View up = (View) view.parent;
            area.offset(way * (view.getLeft() - up.getScrollX()), way * (view.getTop() - up.getScrollY()));
        }
        if (view.parent != this) throw new IllegalArgumentException("parameter must be a descendant of this view");
        area.offset(way * (view.getLeft() - getScrollX()), way * (view.getTop() - getScrollY()));
    }

    // ---- Drawing

    public boolean getClipChildren() { return clipChildren; }
    public void setClipChildren(boolean on) { clipChildren = on; petrelDirty(); }
    public boolean getClipToPadding() { return clipToPadding; }
    public void setClipToPadding(boolean on) { clipToPadding = on; petrelDirty(); }
    protected void setChildrenDrawingOrderEnabled(boolean on) { ordered = on; }
    protected boolean isChildrenDrawingOrderEnabled() { return ordered; }
    protected int getChildDrawingOrder(int count, int i) { return i; }
    public final int getChildDrawingOrder(int i) { return getChildDrawingOrder(count, i); }
    protected void setStaticTransformationsEnabled(boolean on) { transformed = on; }
    protected boolean getChildStaticTransformation(View child, Transformation out) { return false; }
    protected void setChildrenDrawingCacheEnabled(boolean on) {}
    protected void setChildrenDrawnWithCacheEnabled(boolean on) {}
    protected boolean isChildrenDrawnWithCacheEnabled() { return false; }
    public void setAnimationCacheEnabled(boolean on) {}
    public boolean isAnimationCacheEnabled() { return true; }
    public void setAlwaysDrawnWithCacheEnabled(boolean on) {}
    public boolean isAlwaysDrawnWithCacheEnabled() { return true; }
    public int getPersistentDrawingCache() { return 0; }
    public void setPersistentDrawingCache(int kind) {}

    protected boolean petrelKeeps() { return true; }

    protected void dispatchDraw(Canvas canvas) {
        long now = getDrawingTime();
        int count = this.count, saved = -1;
        if (clipToPadding && (getPaddingLeft() | getPaddingTop() | getPaddingRight() | getPaddingBottom()) != 0) {
            saved = canvas.save();
            int x = getScrollX(), y = getScrollY();
            canvas.clipRect(x + getPaddingLeft(), y + getPaddingTop(), x + getWidth() - getPaddingRight(), y + getHeight() - getPaddingBottom());
        }
        boolean again = false, high = false;
        if (ordered) {
            for (int i = 0; i < count; i++) {
                View child = children[getChildDrawingOrder(count, i)];
                if (child.getVisibility() == VISIBLE || child.getAnimation() != null) again |= drawChild(canvas, child, now);
            }
        } else {
            for (int i = 0; i < count; i++) {
                View child = children[i];
                if (child.place != null && child.getZ() != 0) high = true;
                else if (child.getVisibility() == VISIBLE || child.getAnimation() != null) again |= drawChild(canvas, child, now);
            }
            if (high) again |= drawHigh(canvas, now);
        }
        if (leaving != null) for (int i = 0; i < leaving.size(); i++) if (leaving.get(i).parent == null) again |= drawChild(canvas, leaving.get(i), now);
        if (saved >= 0) canvas.restoreToCount(saved);
        if (overlay != null) overlay.draw(canvas);
        if (again) postInvalidateOnAnimation();
    }

    /** Children that float above the others are drawn after them, the highest last. */
    private boolean drawHigh(Canvas canvas, long now) {
        ArrayList<View> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            View child = children[i];
            float z = child.place == null ? 0 : child.getZ();
            if (z == 0 || child.getVisibility() != VISIBLE && child.getAnimation() == null) continue;
            int at = list.size();
            while (at > 0 && list.get(at - 1).getZ() > z) at--;
            list.add(at, child);
        }
        boolean again = false;
        for (int i = 0; i < list.size(); i++) again |= drawChild(canvas, list.get(i), now);
        return again;
    }

    public long getDrawingTime() { return root == null ? android.os.SystemClock.uptimeMillis() : root.time; }

    protected boolean drawChild(Canvas canvas, View child, long time) {
        if (transformed) {
            Transformation step = new Transformation();
            if (getChildStaticTransformation(child, step)) {
                int saved = canvas.save();
                canvas.translate(child.getLeft(), child.getTop());
                canvas.concat(step.getMatrix());
                canvas.translate(-child.getLeft(), -child.getTop());
                if (step.getAlpha() < 1) canvas.saveLayerAlpha(null, Math.round(step.getAlpha() * 255));
                boolean again = child.petrelDraw(canvas, this, time);
                canvas.restoreToCount(saved);
                return again;
            }
        }
        return child.petrelDraw(canvas, this, time);
    }

    public ViewGroupOverlay getOverlay() {
        if (overlay == null) overlay = new ViewGroupOverlay(this);
        return (ViewGroupOverlay) overlay;
    }

    public void invalidateChild(View child, Rect area) { petrelDirty(); }

    public ViewParent invalidateChildInParent(int[] location, Rect area) {
        petrelDirty();
        return parent;
    }

    public void requestTransparentRegion(View child) {}
    public boolean gatherTransparentRegion(Region region) { return true; }
    public void recomputeViewAttributes(View child) {}
    public boolean getTouchscreenBlocksFocus() { return false; }
    public void setTouchscreenBlocksFocus(boolean on) {}
    public boolean isTransitionGroup() { return groupSet ? group : getBackground() != null || getTransitionName() != null; }

    public void setTransitionGroup(boolean on) {
        groupSet = true;
        group = on;
    }

    // ---- What goes to everybody below

    void dispatchAttachedToWindow(ViewRoot root) {
        super.dispatchAttachedToWindow(root);
        for (int i = 0; i < count; i++) if (children[i].root == null) children[i].dispatchAttachedToWindow(root);
    }

    void dispatchDetachedFromWindow() {
        target = null;
        for (int i = count - 1; i >= 0; i--) if (i < count) children[i].dispatchDetachedFromWindow();
        super.dispatchDetachedFromWindow();
    }

    protected void dispatchSetPressed(boolean on) { for (int i = 0; i < count; i++) if (!on || !children[i].isClickable() && !children[i].isLongClickable()) children[i].setPressed(on); }
    protected void dispatchSetSelected(boolean on) { for (int i = 0; i < count; i++) children[i].setSelected(on); }
    protected void dispatchSetActivated(boolean on) { for (int i = 0; i < count; i++) children[i].setActivated(on); }

    public void dispatchDrawableHotspotChanged(float x, float y) {
        for (int i = 0; i < count; i++) {
            View child = children[i];
            if (!child.isClickable() && !child.isLongClickable()) child.drawableHotspotChanged(x - child.getLeft() + getScrollX(), y - child.getTop() + getScrollY());
        }
    }

    protected void dispatchVisibilityChanged(View changed, int visibility) {
        super.dispatchVisibilityChanged(changed, visibility);
        for (int i = 0; i < count; i++) children[i].dispatchVisibilityChanged(changed, visibility);
    }

    boolean petrelAggregated(boolean on) {
        on = super.petrelAggregated(on);
        for (int i = 0; i < count; i++) if (children[i].getVisibility() == VISIBLE) children[i].petrelAggregated(on);
        return on;
    }

    @Override
    public void dispatchWindowVisibilityChanged(int visibility) {
        super.dispatchWindowVisibilityChanged(visibility);
        for (int i = 0; i < count; i++) children[i].dispatchWindowVisibilityChanged(visibility);
    }

    public void dispatchWindowFocusChanged(boolean has) {
        super.dispatchWindowFocusChanged(has);
        for (int i = 0; i < count; i++) children[i].dispatchWindowFocusChanged(has);
    }

    public void dispatchConfigurationChanged(Configuration now) {
        super.dispatchConfigurationChanged(now);
        for (int i = 0; i < count; i++) children[i].dispatchConfigurationChanged(now);
    }

    public void dispatchDisplayHint(int hint) {
        super.dispatchDisplayHint(hint);
        for (int i = 0; i < count; i++) children[i].dispatchDisplayHint(hint);
    }

    protected void dispatchSaveInstanceState(SparseArray<Parcelable> out) {
        super.dispatchSaveInstanceState(out);
        for (int i = 0; i < count; i++) if (children[i].isSaveFromParentEnabled()) children[i].dispatchSaveInstanceState(out);
    }

    protected void dispatchRestoreInstanceState(SparseArray<Parcelable> in) {
        super.dispatchRestoreInstanceState(in);
        for (int i = 0; i < count; i++) if (children[i].isSaveFromParentEnabled()) children[i].dispatchRestoreInstanceState(in);
    }

    protected void dispatchFreezeSelfOnly(SparseArray<Parcelable> out) { super.dispatchSaveInstanceState(out); }
    protected void dispatchThawSelfOnly(SparseArray<Parcelable> in) { super.dispatchRestoreInstanceState(in); }

    public WindowInsets dispatchApplyWindowInsets(WindowInsets insets) {
        insets = super.dispatchApplyWindowInsets(insets);
        for (int i = 0; i < count && !insets.isConsumed(); i++) insets = children[i].dispatchApplyWindowInsets(insets);
        return insets;
    }

    public void childHasTransientStateChanged(View child, boolean has) {
        boolean old = hasTransientState();
        transients = Math.max(0, transients + (has ? 1 : child.hasTransientState() || transients == 0 ? 0 : -1));
        if (old != hasTransientState() && parent != null) parent.childHasTransientStateChanged(this, !old);
    }

    private int transients;
    public boolean hasTransientState() { return transients > 0 || super.hasTransientState(); }

    protected int[] onCreateDrawableState(int extra) {
        if (!lifted) return super.onCreateDrawableState(extra);
        int[] base = super.onCreateDrawableState(extra + 20);
        int n = 0;
        while (n < base.length && base[n] != 0) n++;
        for (int i = 0; i < count; i++) {
            for (int one : children[i].getDrawableState()) {
                boolean known = false;
                for (int k = 0; k < n; k++) known |= base[k] == one;
                if (!known && n < base.length - extra) base[n++] = one;
            }
        }
        return base;
    }

    public void setAddStatesFromChildren(boolean on) { lifted = on; refreshDrawableState(); }
    public boolean addStatesFromChildren() { return lifted; }
    public void childDrawableStateChanged(View child) { if (lifted) refreshDrawableState(); }

    protected void drawableStateChanged() {
        super.drawableStateChanged();
        for (int i = 0; i < count; i++) if (children[i].isDuplicateParentStateEnabled()) children[i].refreshDrawableState();
    }

    public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        for (int i = 0; i < count; i++) children[i].jumpDrawablesToCurrentState();
    }

    public void onCancelPendingInputEvents() {
        super.onCancelPendingInputEvents();
        for (int i = 0; i < count; i++) children[i].onCancelPendingInputEvents();
    }

    // ---- Touches

    public void requestDisallowInterceptTouchEvent(boolean disallow) {
        if (disallow == noIntercept) return;
        noIntercept = disallow;
        if (parent != null) parent.requestDisallowInterceptTouchEvent(disallow);
    }

    public boolean onInterceptTouchEvent(MotionEvent event) { return false; }
    public void setMotionEventSplittingEnabled(boolean on) { split = on; }
    public boolean isMotionEventSplittingEnabled() { return split; }

    /** Gives an event to a child with places as it counts them. */
    private boolean give(MotionEvent event, View child, boolean cancel) {
        int action = event.getAction();
        if (cancel) event.setAction(MotionEvent.ACTION_CANCEL);
        float dx = getScrollX() - child.getLeft(), dy = getScrollY() - child.getTop();
        boolean done;
        if (child.place != null && (child.turned() || child.place.x != 0 || child.place.y != 0)) {
            MotionEvent own = MotionEvent.obtain(event);
            own.offsetLocation(dx, dy);
            own.transform(child.back());
            done = child.dispatchTouchEvent(own);
            own.recycle();
        } else {
            event.offsetLocation(dx, dy);
            done = child.dispatchTouchEvent(event);
            event.offsetLocation(-dx, -dy);
        }
        if (cancel) event.setAction(action);
        return done;
    }

    private static final float[] POINT = new float[2];

    /** Whether a point of this lies in a child. */
    final boolean isOn(View child, float x, float y) {
        x += getScrollX() - child.getLeft();
        y += getScrollY() - child.getTop();
        if (child.place != null) {
            POINT[0] = x;
            POINT[1] = y;
            child.back().mapPoints(POINT);
            x = POINT[0];
            y = POINT[1];
        }
        return x >= 0 && y >= 0 && x < child.getWidth() && y < child.getHeight();
    }

    public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        boolean down = action == MotionEvent.ACTION_DOWN, done = false;
        if (down) {
            if (target != null) give(event, target, true);
            target = null;
            noIntercept = false;
            stopNestedScroll();
        }
        boolean mine = false;
        if (down || target != null) {
            if (!noIntercept) mine = onInterceptTouchEvent(event);
        } else {
            mine = true;
        }
        if (down && !mine) {
            float x = event.getX(), y = event.getY();
            ArrayList<View> high = null;
            for (int i = count - 1; i >= 0 && target == null; i--) if (children[i].place != null && children[i].getZ() > 0) {
                if (high == null) high = new ArrayList<>();
                high.add(children[i]);
            }
            if (high != null) {
                java.util.Collections.sort(high, (a, b) -> Float.compare(b.getZ(), a.getZ()));
                for (int i = 0; i < high.size() && target == null; i++) offer(event, high.get(i), x, y);
            }
            for (int i = count - 1; i >= 0 && target == null; i--) {
                if (i >= count) continue;
                View child = ordered ? children[getChildDrawingOrder(count, i)] : children[i];
                if (high != null && high.contains(child)) continue;
                offer(event, child, x, y);
            }
            if (target != null) done = true;
        } else if (target != null) {
            View child = target;
            boolean cancel = mine || action == MotionEvent.ACTION_CANCEL;
            done = give(event, child, cancel);
            if (mine) target = null;
        }
        if (target == null && !done) done = super.dispatchTouchEvent(event);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            target = null;
            noIntercept = false;
        }
        return done;
    }

    private void offer(MotionEvent event, View child, float x, float y) {
        if (child.getVisibility() != VISIBLE && child.getAnimation() == null || !isOn(child, x, y)) return;
        target = child;
        if (!give(event, child, false)) target = null;
    }

    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        for (int i = count - 1; i >= 0; i--) if (children[i].getVisibility() == VISIBLE && isOn(children[i], event.getX(), event.getY())) {
            View child = children[i];
            float dx = getScrollX() - child.getLeft(), dy = getScrollY() - child.getTop();
            event.offsetLocation(dx, dy);
            boolean done = child.dispatchGenericMotionEvent(event);
            event.offsetLocation(-dx, -dy);
            if (done) return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    public boolean onInterceptHoverEvent(MotionEvent event) { return false; }
    public PointerIcon onResolvePointerIcon(MotionEvent event, int index) { return super.onResolvePointerIcon(event, index); }

    public boolean dispatchDragEvent(DragEvent event) {
        boolean done = false;
        int action = event.getAction();
        for (int i = count - 1; i >= 0; i--) {
            View child = children[i];
            if (child.getVisibility() != VISIBLE) continue;
            if (action == DragEvent.ACTION_DRAG_STARTED || action == DragEvent.ACTION_DRAG_ENDED) done |= child.dispatchDragEvent(event);
            else if (isOn(child, event.getX(), event.getY())) {
                float dx = getScrollX() - child.getLeft(), dy = getScrollY() - child.getTop();
                event.petrelMove(dx, dy);
                done = child.dispatchDragEvent(event);
                event.petrelMove(-dx, -dy);
                if (done) return true;
            }
        }
        return super.dispatchDragEvent(event) | done;
    }

    public void addTouchables(ArrayList<View> out) {
        super.addTouchables(out);
        for (int i = 0; i < count; i++) if (children[i].getVisibility() == VISIBLE) children[i].addTouchables(out);
    }

    // ---- Keys and the focus

    public boolean dispatchKeyEvent(KeyEvent event) { return !isFocused() && focused != null && focused.dispatchKeyEvent(event) || (focused == null || isFocused()) && super.dispatchKeyEvent(event); }
    public boolean dispatchKeyEventPreIme(KeyEvent event) { return isFocused() ? super.dispatchKeyEventPreIme(event) : focused != null && focused.dispatchKeyEventPreIme(event); }
    public boolean dispatchKeyShortcutEvent(KeyEvent event) { return isFocused() ? super.dispatchKeyShortcutEvent(event) : focused != null && focused.dispatchKeyShortcutEvent(event); }
    public boolean dispatchUnhandledMove(View focused, int direction) { return this.focused != null && this.focused.dispatchUnhandledMove(focused, direction); }

    public int getDescendantFocusability() { return focusability; }

    public void setDescendantFocusability(int how) {
        if (how != FOCUS_BEFORE_DESCENDANTS && how != FOCUS_AFTER_DESCENDANTS && how != FOCUS_BLOCK_DESCENDANTS) {
            throw new IllegalArgumentException("must be one of FOCUS_BEFORE_DESCENDANTS, FOCUS_AFTER_DESCENDANTS, FOCUS_BLOCK_DESCENDANTS");
        }
        focusability = how;
    }

    public View getFocusedChild() { return focused; }
    public boolean hasFocus() { return isFocused() || focused != null; }
    public View findFocus() { return isFocused() ? this : focused == null ? null : focused.findFocus(); }

    public void requestChildFocus(View child, View view) {
        if (focusability == FOCUS_BLOCK_DESCENDANTS) return;
        super.unFocus(view);
        if (focused != child) {
            if (focused != null) focused.unFocus(view);
            focused = child;
        }
        if (parent != null) parent.requestChildFocus(this, view);
    }

    public void clearChildFocus(View child) {
        focused = null;
        if (parent != null) parent.clearChildFocus(this);
    }

    public void clearFocus() {
        if (focused == null) {
            super.clearFocus();
            return;
        }
        View child = focused;
        focused = null;
        child.clearFocus();
    }

    void unFocus(View now) {
        if (focused == null) super.unFocus(now);
        else {
            focused.unFocus(now);
            focused = null;
        }
    }

    public boolean requestFocus(int direction, Rect before) {
        switch (focusability) {
            case FOCUS_BLOCK_DESCENDANTS: return super.requestFocus(direction, before);
            case FOCUS_AFTER_DESCENDANTS: return onRequestFocusInDescendants(direction, before) || super.requestFocus(direction, before);
        }
        return super.requestFocus(direction, before) || onRequestFocusInDescendants(direction, before);
    }

    protected boolean onRequestFocusInDescendants(int direction, Rect before) {
        boolean forward = (direction & FOCUS_FORWARD) != 0;
        for (int k = 0; k < count; k++) {
            View child = children[forward ? k : count - 1 - k];
            if (child.getVisibility() == VISIBLE && child.requestFocus(direction, before)) return true;
        }
        return false;
    }

    public void focusableViewAvailable(View view) { if (parent != null && focusability != FOCUS_BLOCK_DESCENDANTS) parent.focusableViewAvailable(view); }

    public void addFocusables(ArrayList<View> out, int direction, int mode) {
        if (focusability == FOCUS_BEFORE_DESCENDANTS || focusability == FOCUS_BLOCK_DESCENDANTS) super.addFocusables(out, direction, mode);
        if (focusability == FOCUS_BLOCK_DESCENDANTS) return;
        int before = out.size();
        for (int i = 0; i < count; i++) if (children[i].getVisibility() == VISIBLE) children[i].addFocusables(out, direction, mode);
        if (focusability == FOCUS_AFTER_DESCENDANTS && out.size() == before) super.addFocusables(out, direction, mode);
    }

    public boolean hasFocusable() {
        if (getVisibility() != VISIBLE) return false;
        if (super.hasFocusable()) return true;
        if (focusability != FOCUS_BLOCK_DESCENDANTS) for (int i = 0; i < count; i++) if (children[i].hasFocusable()) return true;
        return false;
    }

    public View focusSearch(View from, int direction) {
        return parent instanceof View ? parent.focusSearch(from, direction) : FocusFinder.getInstance().findNextFocus(this, from, direction);
    }

    public boolean requestChildRectangleOnScreen(View child, Rect area, boolean immediate) { return false; }

    public boolean getChildVisibleRect(View child, Rect area, Point offset) {
        RectF box = new RectF(area);
        child.getMatrix().mapRect(box);
        int dx = child.getLeft() - getScrollX(), dy = child.getTop() - getScrollY();
        box.offset(dx, dy);
        if (offset != null) {
            offset.x += dx + Math.round(child.getTranslationX());
            offset.y += dy + Math.round(child.getTranslationY());
        }
        boolean seen = !clipChildren && !(parent instanceof ScrollingEdge) || box.intersect(0, 0, getWidth(), getHeight());
        area.set((int) Math.floor(box.left), (int) Math.floor(box.top), (int) Math.ceil(box.right), (int) Math.ceil(box.bottom));
        return seen && (parent == null || parent.getChildVisibleRect(this, area, offset));
    }

    private interface ScrollingEdge {}

    // ---- What children ask their parents for

    public boolean showContextMenuForChild(View view) { return parent != null && parent.showContextMenuForChild(view); }
    public boolean showContextMenuForChild(View view, float x, float y) { return parent != null && parent.showContextMenuForChild(view, x, y); }
    public ActionMode startActionModeForChild(View view, ActionMode.Callback callback) { return parent == null ? null : parent.startActionModeForChild(view, callback); }
    public ActionMode startActionModeForChild(View view, ActionMode.Callback callback, int type) { return parent == null ? null : parent.startActionModeForChild(view, callback, type); }
    public boolean requestSendAccessibilityEvent(View child, AccessibilityEvent event) { return false; }
    public boolean onRequestSendAccessibilityEvent(View child, AccessibilityEvent event) { return true; }
    public void notifySubtreeAccessibilityStateChanged(View child, View source, int type) {}
    public CharSequence getAccessibilityClassName() { return ViewGroup.class.getName(); }
    public void addExtraDataToAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info, String key, Bundle arguments) {}

    public int getNestedScrollAxes() { return axes; }
    public boolean onStartNestedScroll(View child, View target, int axes) { return false; }
    public void onNestedScrollAccepted(View child, View target, int axes) { this.axes = axes; }

    public void onStopNestedScroll(View child) {
        stopNestedScroll();
        axes = 0;
    }

    public void onNestedScroll(View target, int dx, int dy, int restX, int restY) { dispatchNestedScroll(dx, dy, restX, restY, null); }
    public void onNestedPreScroll(View target, int dx, int dy, int[] used) { dispatchNestedPreScroll(dx, dy, used, null); }
    public boolean onNestedFling(View target, float vx, float vy, boolean used) { return dispatchNestedFling(vx, vy, used); }
    public boolean onNestedPreFling(View target, float vx, float vy) { return dispatchNestedPreFling(vx, vy); }
    public boolean onNestedPrePerformAccessibilityAction(View target, int action, Bundle arguments) { return false; }
}
