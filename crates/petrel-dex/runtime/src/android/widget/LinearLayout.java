// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

/** Puts its children one after the other. */
public class LinearLayout extends ViewGroup {
    public static final int HORIZONTAL = 0, VERTICAL = 1;
    public static final int SHOW_DIVIDER_NONE = 0, SHOW_DIVIDER_BEGINNING = 1, SHOW_DIVIDER_MIDDLE = 2, SHOW_DIVIDER_END = 4;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int[] LOOK = {attr.orientation, attr.gravity, attr.baselineAligned, attr.weightSum, attr.measureWithLargestChild, attr.divider, attr.showDividers, attr.dividerPadding,
        attr.baselineAlignedChildIndex};
    private static final int[] PLACE = {attr.layout_weight, attr.layout_gravity};

    public static class LayoutParams extends MarginLayoutParams {
        public float weight;
        public int gravity = -1;

        public LayoutParams(Context context, AttributeSet attrs) {
            super(context, attrs);
            TypedArray a = context.obtainStyledAttributes(attrs, PLACE);
            weight = a.getFloat(0, 0);
            gravity = a.getInt(1, -1);
            a.recycle();
        }

        public LayoutParams(int width, int height) { super(width, height); }
        public LayoutParams(int width, int height, float weight) { super(width, height); this.weight = weight; }
        public LayoutParams(ViewGroup.LayoutParams from) { super(from); }
        public LayoutParams(MarginLayoutParams from) { super(from); }

        public LayoutParams(LayoutParams from) {
            super(from);
            weight = from.weight;
            gravity = from.gravity;
        }

        public String debug(String start) { return start + "LinearLayout.LayoutParams={width=" + width + ", height=" + height + " weight=" + weight + "}"; }
    }

    private boolean vertical, aligned, largest;
    private int gravity = Gravity.START | Gravity.TOP, dividers, dividerPadding, dividerSize, baselineChild = -1;
    private float sum;
    private Drawable divider;
    /** How long all of them are together, and how far the lowest base line is from the top. */
    private int total, ascent;

    public LinearLayout(Context context) { this(context, null); }
    public LinearLayout(Context context, AttributeSet attrs) { this(context, attrs, 0, 0); }
    public LinearLayout(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public LinearLayout(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        vertical = a.getInt(0, 0) == VERTICAL;
        setGravity(a.getInt(1, gravity));
        aligned = a.getBoolean(2, true);
        sum = a.getFloat(3, -1);
        largest = a.getBoolean(4, false);
        setDividerDrawable(a.getDrawable(5));
        dividers = a.getInt(6, 0);
        dividerPadding = a.getDimensionPixelSize(7, 0);
        baselineChild = a.getInt(8, -1);
        a.recycle();
    }

    public void setOrientation(int orientation) {
        if (vertical == (orientation == VERTICAL)) return;
        vertical = orientation == VERTICAL;
        requestLayout();
    }

    public int getOrientation() { return vertical ? VERTICAL : HORIZONTAL; }

    public void setGravity(int gravity) {
        if ((gravity & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == 0) gravity |= Gravity.START;
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == 0) gravity |= Gravity.TOP;
        if (this.gravity == gravity) return;
        this.gravity = gravity;
        requestLayout();
    }

    public int getGravity() { return gravity; }
    public void setHorizontalGravity(int across) { setGravity(gravity & ~Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK | across & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK); }
    public void setVerticalGravity(int along) { setGravity(gravity & ~Gravity.VERTICAL_GRAVITY_MASK | along & Gravity.VERTICAL_GRAVITY_MASK); }
    public boolean isBaselineAligned() { return aligned; }
    public void setBaselineAligned(boolean on) { aligned = on; requestLayout(); }
    public int getBaselineAlignedChildIndex() { return baselineChild; }
    public void setBaselineAlignedChildIndex(int index) { baselineChild = index; }
    public boolean isMeasureWithLargestChildEnabled() { return largest; }
    public void setMeasureWithLargestChildEnabled(boolean on) { largest = on; requestLayout(); }
    public float getWeightSum() { return sum; }
    public void setWeightSum(float sum) { this.sum = Math.max(0, sum); requestLayout(); }
    public int getShowDividers() { return dividers; }
    public void setShowDividers(int which) { if (dividers == which) return; dividers = which; setWillNotDraw(divider == null || which == 0); requestLayout(); }
    public Drawable getDividerDrawable() { return divider; }
    public int getDividerPadding() { return dividerPadding; }
    public void setDividerPadding(int padding) { dividerPadding = padding; invalidate(); }
    public int getDividerWidth() { return divider == null ? 0 : Math.max(0, divider.getIntrinsicWidth()); }

    public void setDividerDrawable(Drawable one) {
        if (divider == one) return;
        divider = one;
        setWillNotDraw(one == null);
        requestLayout();
    }

    public int getBaseline() {
        if (baselineChild < 0) return vertical || ascent <= 0 ? super.getBaseline() : ascent + baseTop();
        View child = getChildAt(baselineChild);
        int base = child == null ? -1 : child.getBaseline();
        return base < 0 ? -1 : child.getTop() + base;
    }

    private int baseTop() {
        int along = gravity & Gravity.VERTICAL_GRAVITY_MASK;
        return along == Gravity.TOP || getChildCount() == 0 ? getPaddingTop() : 0;
    }

    private static boolean isGone(View child) { return child == null || child.getVisibility() == GONE; }

    private boolean dividerBefore(int index) {
        if (divider == null || dividers == 0) return false;
        boolean some = false;
        for (int i = index - 1; i >= 0 && !some; i--) some = !isGone(getChildAt(i));
        return (dividers & (some ? SHOW_DIVIDER_MIDDLE : SHOW_DIVIDER_BEGINNING)) != 0;
    }

    private boolean dividerAtEnd() {
        if (divider == null || (dividers & SHOW_DIVIDER_END) == 0) return false;
        for (int i = 0; i < getChildCount(); i++) if (!isGone(getChildAt(i))) return true;
        return false;
    }

    private int dividerLength() { return divider == null ? 0 : Math.max(0, vertical ? divider.getIntrinsicHeight() : divider.getIntrinsicWidth()); }

    private static int main(boolean vertical, View child) { return vertical ? child.getMeasuredHeight() : child.getMeasuredWidth(); }
    private static int cross(boolean vertical, View child) { return vertical ? child.getMeasuredWidth() : child.getMeasuredHeight(); }
    private static int margins(boolean along, LayoutParams lp) { return along ? lp.topMargin + lp.bottomMargin : lp.leftMargin + lp.rightMargin; }

    /** Both directions are the same work: along the line there is a length, and across it a thickness. */
    protected void onMeasure(int width, int height) {
        boolean v = vertical;
        int along = v ? height : width, across = v ? width : height, n = getChildCount();
        int mode = MeasureSpec.getMode(along), crossMode = MeasureSpec.getMode(across);
        boolean exact = mode == MeasureSpec.EXACTLY;
        int padding = v ? getPaddingTop() + getPaddingBottom() : getPaddingLeft() + getPaddingRight(), crossPadding = v ? getPaddingLeft() + getPaddingRight() : getPaddingTop() + getPaddingBottom();
        int used = 0, thick = 0, state = 0, biggest = 0, above = -1, below = -1;
        float weights = 0;
        boolean matches = false, skipped = false, lines = !v && aligned;
        dividerSize = dividerLength();
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            if (isGone(child)) continue;
            if (dividerBefore(i)) used += dividerSize;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            weights += lp.weight;
            int size = v ? lp.height : lp.width;
            boolean shares = size == 0 && lp.weight > 0;
            if (shares && exact) {
                // It gets what is left, and nobody has to know now what it would like.
                used += margins(v, lp);
                skipped = true;
                if (!lines) continue;
                if (crossMode == MeasureSpec.EXACTLY) continue;
            }
            if (shares) {
                if (v) lp.height = WRAP;
                else lp.width = WRAP;
            }
            int taken = weights == 0 ? used : 0;
            if (v) measureChildWithMargins(child, width, 0, height, taken);
            else measureChildWithMargins(child, width, taken, height, 0);
            if (shares) {
                if (v) lp.height = 0;
                else lp.width = 0;
                if (exact) continue;
            }
            int length = main(v, child);
            used = Math.max(used, used + length + margins(v, lp));
            if (largest) biggest = Math.max(biggest, length);
        }
        if (dividerAtEnd()) used += dividerSize;
        if (largest && !exact) {
            used = 0;
            for (int i = 0; i < n; i++) {
                View child = getChildAt(i);
                if (!isGone(child)) used += biggest + margins(v, (LayoutParams) child.getLayoutParams()) + (dividerBefore(i) ? dividerSize : 0);
            }
            if (dividerAtEnd()) used += dividerSize;
        }
        used += padding;
        int asked = Math.max(used, v ? getSuggestedMinimumHeight() : getSuggestedMinimumWidth());
        int sized = resolveSizeAndState(asked, along, 0), size = sized & MEASURED_SIZE_MASK, rest = size - used;
        if (skipped || rest != 0 && weights > 0) {
            float left = sum > 0 ? sum : weights;
            used = padding;
            for (int i = 0; i < n; i++) {
                View child = getChildAt(i);
                if (isGone(child)) continue;
                if (dividerBefore(i)) used += dividerSize;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                if (lp.weight > 0) {
                    int share = (int) (lp.weight * rest / left);
                    rest -= share;
                    left -= lp.weight;
                    int wanted = v ? lp.height : lp.width, length = Math.max(0, largest && !exact ? biggest + share : wanted == 0 && (exact || skipped) ? share : main(v, child) + share);
                    int mine = MeasureSpec.makeMeasureSpec(length, MeasureSpec.EXACTLY), other = getChildMeasureSpec(across, crossPadding + margins(!v, lp), v ? lp.width : lp.height);
                    child.measure(v ? other : mine, v ? mine : other);
                    state = combineMeasuredStates(state, child.getMeasuredState());
                }
                used = Math.max(used, used + main(v, child) + margins(v, lp));
            }
            if (dividerAtEnd()) used += dividerSize;
        } else if (largest && !exact && weights > 0) {
            for (int i = 0; i < n; i++) {
                View child = getChildAt(i);
                if (isGone(child) || ((LayoutParams) child.getLayoutParams()).weight <= 0) continue;
                int mine = MeasureSpec.makeMeasureSpec(biggest, MeasureSpec.EXACTLY), other = MeasureSpec.makeMeasureSpec(cross(v, child), MeasureSpec.EXACTLY);
                child.measure(v ? other : mine, v ? mine : other);
            }
        }
        total = used;
        // How thick the line is. Those that fill it do not count, unless there is nobody else.
        boolean all = true;
        int filled = 0;
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            if (isGone(child)) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int margin = margins(!v, lp), have = cross(v, child) + margin, want = v ? lp.width : lp.height;
            state = combineMeasuredStates(state, child.getMeasuredState());
            boolean fills = crossMode != MeasureSpec.EXACTLY && want == MATCH;
            matches |= fills;
            all &= want == MATCH;
            if (lines && want != MATCH) {
                int base = child.getBaseline();
                int place = (lp.gravity < 0 ? gravity : lp.gravity) & Gravity.VERTICAL_GRAVITY_MASK;
                if (base >= 0 && place != Gravity.CENTER_VERTICAL && place != Gravity.BOTTOM) {
                    above = Math.max(above, base + lp.topMargin);
                    below = Math.max(below, have - base - lp.topMargin);
                }
            }
            if (fills) filled = Math.max(filled, have);
            else thick = Math.max(thick, have);
        }
        ascent = above;
        if (above >= 0) thick = Math.max(thick, above + below);
        if (all) thick = Math.max(thick, filled);
        thick = Math.max(thick + crossPadding, v ? getSuggestedMinimumWidth() : getSuggestedMinimumHeight());
        int thickness = resolveSizeAndState(thick, across, v ? state : state << MEASURED_HEIGHT_STATE_SHIFT);
        setMeasuredDimension(v ? thickness : sized | state & MEASURED_STATE_MASK, v ? sized : thickness);
        if (!matches) return;
        int room = (thickness & MEASURED_SIZE_MASK) - crossPadding;
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            if (isGone(child)) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if ((v ? lp.width : lp.height) != MATCH) continue;
            int mine = MeasureSpec.makeMeasureSpec(main(v, child), MeasureSpec.EXACTLY), other = MeasureSpec.makeMeasureSpec(Math.max(0, room - margins(!v, lp)), MeasureSpec.EXACTLY);
            child.measure(v ? other : mine, v ? mine : other);
        }
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        boolean v = vertical;
        int width = r - l, height = b - t, n = getChildCount();
        int place = Gravity.getAbsoluteGravity(gravity, LAYOUT_DIRECTION_LTR);
        int at = v ? getPaddingTop() : getPaddingLeft(), spare = (v ? height : width) - total;
        int main = v ? place & Gravity.VERTICAL_GRAVITY_MASK : place & Gravity.HORIZONTAL_GRAVITY_MASK;
        if (main == (v ? Gravity.BOTTOM : Gravity.RIGHT)) at += spare;
        else if (main == (v ? Gravity.CENTER_VERTICAL : Gravity.CENTER_HORIZONTAL)) at += spare / 2;
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            if (isGone(child)) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int w = child.getMeasuredWidth(), h = child.getMeasuredHeight(), own = Gravity.getAbsoluteGravity(lp.gravity < 0 ? gravity : lp.gravity, LAYOUT_DIRECTION_LTR);
            if (dividerBefore(i)) at += dividerSize;
            int x, y;
            if (v) {
                int across = own & Gravity.HORIZONTAL_GRAVITY_MASK, left = getPaddingLeft(), right = width - getPaddingRight();
                x = across == Gravity.CENTER_HORIZONTAL ? left + (right - left - w) / 2 + lp.leftMargin - lp.rightMargin : across == Gravity.RIGHT ? right - w - lp.rightMargin : left + lp.leftMargin;
                y = at + lp.topMargin;
                at = y + h + lp.bottomMargin;
            } else {
                int across = own & Gravity.VERTICAL_GRAVITY_MASK, top = getPaddingTop(), bottom = height - getPaddingBottom(), base = aligned && lp.height != MATCH ? child.getBaseline() : -1;
                x = at + lp.leftMargin;
                if (across == Gravity.CENTER_VERTICAL) y = top + (bottom - top - h) / 2 + lp.topMargin - lp.bottomMargin;
                else if (across == Gravity.BOTTOM) y = bottom - h - lp.bottomMargin;
                else y = top + lp.topMargin + (base >= 0 && ascent >= 0 ? ascent - base - lp.topMargin : 0);
                at = x + w + lp.rightMargin;
            }
            child.layout(x, y, x + w, y + h);
        }
    }

    protected void onDraw(Canvas canvas) {
        if (divider == null || dividers == 0) return;
        View last = null;
        for (int i = 0, n = getChildCount(); i < n; i++) {
            View child = getChildAt(i);
            if (isGone(child)) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (dividerBefore(i)) line(canvas, vertical ? child.getTop() - lp.topMargin - dividerSize : child.getLeft() - lp.leftMargin - dividerSize);
            last = child;
        }
        if (last == null || !dividerAtEnd()) return;
        LayoutParams lp = (LayoutParams) last.getLayoutParams();
        line(canvas, vertical ? last.getBottom() + lp.bottomMargin : last.getRight() + lp.rightMargin);
    }

    private void line(Canvas canvas, int at) {
        if (vertical) divider.setBounds(getPaddingLeft() + dividerPadding, at, getWidth() - getPaddingRight() - dividerPadding, at + dividerSize);
        else divider.setBounds(at, getPaddingTop() + dividerPadding, at + dividerSize, getHeight() - getPaddingBottom() - dividerPadding);
        divider.draw(canvas);
    }

    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(vertical ? MATCH : WRAP, WRAP); }
    protected boolean checkLayoutParams(ViewGroup.LayoutParams params) { return params instanceof LayoutParams; }

    protected LayoutParams generateLayoutParams(ViewGroup.LayoutParams from) {
        return from instanceof LayoutParams ? new LayoutParams((LayoutParams) from) : from instanceof MarginLayoutParams ? new LayoutParams((MarginLayoutParams) from) : new LayoutParams(from);
    }

    public boolean shouldDelayChildPressedState() { return false; }
    public CharSequence getAccessibilityClassName() { return "android.widget.LinearLayout"; }
}
