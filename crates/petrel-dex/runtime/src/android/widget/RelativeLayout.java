// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.HashMap;

/** Places its children by what they say about each other. */
public class RelativeLayout extends ViewGroup {
    public static final int TRUE = -1, LEFT_OF = 0, RIGHT_OF = 1, ABOVE = 2, BELOW = 3, ALIGN_BASELINE = 4, ALIGN_LEFT = 5,
        ALIGN_TOP = 6, ALIGN_RIGHT = 7, ALIGN_BOTTOM = 8, ALIGN_PARENT_LEFT = 9, ALIGN_PARENT_TOP = 10,
        ALIGN_PARENT_RIGHT = 11, ALIGN_PARENT_BOTTOM = 12, CENTER_IN_PARENT = 13, CENTER_HORIZONTAL = 14,
        CENTER_VERTICAL = 15, START_OF = 16, END_OF = 17, ALIGN_START = 18, ALIGN_END = 19, ALIGN_PARENT_START = 20,
        ALIGN_PARENT_END = 21;
    private static final int RULES = 22, NONE = Integer.MIN_VALUE, MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int[] LOOK = {attr.gravity, attr.ignoreGravity};
    private static final int[] PLACE = {attr.layout_toLeftOf, attr.layout_toRightOf, attr.layout_above, attr.layout_below, attr.layout_alignBaseline, attr.layout_alignLeft, attr.layout_alignTop,
        attr.layout_alignRight, attr.layout_alignBottom, attr.layout_alignParentLeft, attr.layout_alignParentTop, attr.layout_alignParentRight, attr.layout_alignParentBottom, attr.layout_centerInParent,
        attr.layout_centerHorizontal, attr.layout_centerVertical, attr.layout_toStartOf, attr.layout_toEndOf, attr.layout_alignStart, attr.layout_alignEnd, attr.layout_alignParentStart,
        attr.layout_alignParentEnd, attr.layout_alignWithParentIfMissing};

    public static class LayoutParams extends MarginLayoutParams {
        public boolean alignWithParent;
        private final int[] rules = new int[RULES];
        private int left, top, right, bottom;

        public LayoutParams(Context context, AttributeSet attrs) {
            super(context, attrs);
            TypedArray a = context.obtainStyledAttributes(attrs, PLACE);
            for (int i = 0; i < RULES; i++) {
                boolean switches = i >= ALIGN_PARENT_LEFT && i <= CENTER_VERTICAL || i >= ALIGN_PARENT_START;
                rules[i] = switches ? a.getBoolean(i, false) ? TRUE : 0 : a.getResourceId(i, 0);
            }
            alignWithParent = a.getBoolean(RULES, false);
            a.recycle();
        }

        public LayoutParams(int width, int height) { super(width, height); }
        public LayoutParams(ViewGroup.LayoutParams from) { super(from); }
        public LayoutParams(MarginLayoutParams from) { super(from); }

        public LayoutParams(LayoutParams from) {
            super(from);
            alignWithParent = from.alignWithParent;
            System.arraycopy(from.rules, 0, rules, 0, RULES);
        }

        public void addRule(int verb) { addRule(verb, TRUE); }
        public void addRule(int verb, int subject) { rules[verb] = subject; }
        public void removeRule(int verb) { rules[verb] = 0; }
        public int getRule(int verb) { return rules[verb]; }
        public int[] getRules() { return rules; }
        public int[] getRules(int direction) { return rules; }

        /** A rule, where the start is the left. */
        private int rule(int verb, int relative) { return rules[relative] != 0 ? rules[relative] : rules[verb]; }
        private boolean is(int verb) { return rules[verb] != 0; }
    }

    private int gravity = Gravity.START | Gravity.TOP, ignored;
    private boolean sorted;
    private View[] across = new View[0], along = across;
    private final HashMap<Integer, View> byId = new HashMap<>();
    private View base;

    public RelativeLayout(Context context) { this(context, null); }
    public RelativeLayout(Context context, AttributeSet attrs) { this(context, attrs, 0, 0); }
    public RelativeLayout(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public RelativeLayout(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        ignored = a.getResourceId(1, NO_ID);
        setGravity(a.getInt(0, gravity));
        a.recycle();
    }

    public boolean shouldDelayChildPressedState() { return false; }
    public void setIgnoreGravity(int id) { ignored = id; }
    public int getIgnoreGravity() { return ignored; }
    public int getGravity() { return gravity; }

    public void setGravity(int gravity) {
        if ((gravity & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == 0) gravity |= Gravity.START;
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == 0) gravity |= Gravity.TOP;
        if (this.gravity == gravity) return;
        this.gravity = gravity;
        requestLayout();
    }

    public void setHorizontalGravity(int x) { setGravity(gravity & ~Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK | x & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK); }
    public void setVerticalGravity(int y) { setGravity(gravity & ~Gravity.VERTICAL_GRAVITY_MASK | y & Gravity.VERTICAL_GRAVITY_MASK); }
    public int getBaseline() { return base == null ? super.getBaseline() : base.getTop() + base.getBaseline(); }

    public void requestLayout() {
        super.requestLayout();
        sorted = false;
    }

    private static final int[] SIDES = {LEFT_OF, RIGHT_OF, ALIGN_LEFT, ALIGN_RIGHT, START_OF, END_OF, ALIGN_START, ALIGN_END}, LEVELS = {ABOVE, BELOW, ALIGN_BASELINE, ALIGN_TOP, ALIGN_BOTTOM};

    private void sort() {
        sorted = true;
        byId.clear();
        int n = getChildCount();
        for (int i = 0; i < n; i++) if (getChildAt(i).getId() != NO_ID) byId.put(getChildAt(i).getId(), getChildAt(i));
        across = order(SIDES);
        along = order(LEVELS);
    }

    /** Those first that others ask for. */
    private View[] order(int[] verbs) {
        ArrayList<View> out = new ArrayList<>(), open = new ArrayList<>();
        for (int i = getChildCount() - 1; i >= 0; i--) visit(getChildAt(i), verbs, out, open);
        return out.toArray(new View[0]);
    }

    private void visit(View child, int[] verbs, ArrayList<View> out, ArrayList<View> open) {
        if (out.contains(child)) return;
        if (open.contains(child)) throw new IllegalStateException("Circular dependencies cannot exist in RelativeLayout");
        open.add(child);
        int[] rules = ((LayoutParams) child.getLayoutParams()).rules;
        for (int verb : verbs) {
            View other = rules[verb] > 0 ? byId.get(rules[verb]) : null;
            if (other != null && other != child) visit(other, verbs, out, open);
        }
        open.remove(child);
        out.add(child);
    }

    /** The view that a rule names. If that is gone, the one that it names itself. */
    private View named(int id, int verb) {
        for (int i = 0; i < 20 && id > 0; i++) {
            View view = byId.get(id);
            if (view == null || view.getVisibility() != GONE) return view;
            id = ((LayoutParams) view.getLayoutParams()).rules[verb];
        }
        return null;
    }

    private LayoutParams params(int id, int verb) {
        View view = named(id, verb);
        return view == null ? null : (LayoutParams) view.getLayoutParams();
    }

    private void sides(LayoutParams lp, int width) {
        lp.left = lp.right = NONE;
        int leftOf = lp.rule(LEFT_OF, START_OF), rightOf = lp.rule(RIGHT_OF, END_OF), alignLeft = lp.rule(ALIGN_LEFT, ALIGN_START), alignRight = lp.rule(ALIGN_RIGHT, ALIGN_END);
        LayoutParams one = params(leftOf, LEFT_OF);
        if (one != null) lp.right = one.left - one.leftMargin - lp.rightMargin;
        else if (lp.alignWithParent && leftOf != 0 && width >= 0) lp.right = width - getPaddingRight() - lp.rightMargin;
        one = params(rightOf, RIGHT_OF);
        if (one != null) lp.left = one.right + one.rightMargin + lp.leftMargin;
        else if (lp.alignWithParent && rightOf != 0) lp.left = getPaddingLeft() + lp.leftMargin;
        one = params(alignLeft, ALIGN_LEFT);
        if (one != null) lp.left = one.left + lp.leftMargin;
        else if (lp.alignWithParent && alignLeft != 0) lp.left = getPaddingLeft() + lp.leftMargin;
        one = params(alignRight, ALIGN_RIGHT);
        if (one != null) lp.right = one.right - lp.rightMargin;
        else if (lp.alignWithParent && alignRight != 0 && width >= 0) lp.right = width - getPaddingRight() - lp.rightMargin;
        if (lp.is(ALIGN_PARENT_LEFT) || lp.is(ALIGN_PARENT_START)) lp.left = getPaddingLeft() + lp.leftMargin;
        if ((lp.is(ALIGN_PARENT_RIGHT) || lp.is(ALIGN_PARENT_END)) && width >= 0) lp.right = width - getPaddingRight() - lp.rightMargin;
    }

    private void levels(LayoutParams lp, int height, int line) {
        lp.top = lp.bottom = NONE;
        View to = named(lp.rules[ALIGN_BASELINE], ALIGN_BASELINE);
        if (to != null && to.getBaseline() >= 0) {
            lp.top = ((LayoutParams) to.getLayoutParams()).top + to.getBaseline() - Math.max(0, line);
            return;
        }
        LayoutParams one = params(lp.rules[ABOVE], ABOVE);
        if (one != null) lp.bottom = one.top - one.topMargin - lp.bottomMargin;
        else if (lp.alignWithParent && lp.rules[ABOVE] != 0 && height >= 0) lp.bottom = height - getPaddingBottom() - lp.bottomMargin;
        one = params(lp.rules[BELOW], BELOW);
        if (one != null) lp.top = one.bottom + one.bottomMargin + lp.topMargin;
        else if (lp.alignWithParent && lp.rules[BELOW] != 0) lp.top = getPaddingTop() + lp.topMargin;
        one = params(lp.rules[ALIGN_TOP], ALIGN_TOP);
        if (one != null) lp.top = one.top + lp.topMargin;
        else if (lp.alignWithParent && lp.rules[ALIGN_TOP] != 0) lp.top = getPaddingTop() + lp.topMargin;
        one = params(lp.rules[ALIGN_BOTTOM], ALIGN_BOTTOM);
        if (one != null) lp.bottom = one.bottom - lp.bottomMargin;
        else if (lp.alignWithParent && lp.rules[ALIGN_BOTTOM] != 0 && height >= 0) lp.bottom = height - getPaddingBottom() - lp.bottomMargin;
        if (lp.is(ALIGN_PARENT_TOP)) lp.top = getPaddingTop() + lp.topMargin;
        if (lp.is(ALIGN_PARENT_BOTTOM) && height >= 0) lp.bottom = height - getPaddingBottom() - lp.bottomMargin;
    }

    /** How large a child may be between its two ends, one or both of which may not be known. */
    private static int spec(int start, int end, int size, int startMargin, int endMargin, int startPadding, int endPadding, int mine) {
        if (mine < 0 && start == NONE | end == NONE) {
            if (size >= 0) return MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
            return MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        }
        int from = start == NONE ? startPadding + startMargin : start, to = end == NONE ? mine - endPadding - endMargin : end, room = to - from;
        if (start != NONE && end != NONE) return MeasureSpec.makeMeasureSpec(Math.max(0, room), MeasureSpec.EXACTLY);
        if (size >= 0) return MeasureSpec.makeMeasureSpec(room >= 0 ? Math.min(room, size) : size, MeasureSpec.EXACTLY);
        if (size == MATCH) return MeasureSpec.makeMeasureSpec(Math.max(0, room), MeasureSpec.EXACTLY);
        return room >= 0 ? MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST) : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
    }

    protected void onMeasure(int widthSpec, int heightSpec) {
        if (!sorted) sort();
        int widthMode = MeasureSpec.getMode(widthSpec), heightMode = MeasureSpec.getMode(heightSpec);
        int mine = widthMode == MeasureSpec.UNSPECIFIED ? -1 : MeasureSpec.getSize(widthSpec), high = heightMode == MeasureSpec.UNSPECIFIED ? -1 : MeasureSpec.getSize(heightSpec);
        boolean wrapsWidth = widthMode != MeasureSpec.EXACTLY, wrapsHeight = heightMode != MeasureSpec.EXACTLY;
        int width = wrapsWidth ? 0 : mine, height = wrapsHeight ? 0 : high;
        for (View child : across) {
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            sides(lp, mine);
            int w = spec(lp.left, lp.right, lp.width, lp.leftMargin, lp.rightMargin, getPaddingLeft(), getPaddingRight(), mine);
            int room = Math.max(0, high - getPaddingTop() - getPaddingBottom() - lp.topMargin - lp.bottomMargin);
            int h = high < 0 ? lp.height >= 0 ? MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                : MeasureSpec.makeMeasureSpec(lp.height >= 0 ? lp.height : room, lp.height >= 0 || lp.width == MATCH && lp.height == MATCH ? MeasureSpec.EXACTLY : MeasureSpec.AT_MOST);
            child.measure(w, h);
            putAcross(child, lp, mine, wrapsWidth);
        }
        for (View child : along) {
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            levels(lp, high, child.getBaseline());
            int h = spec(lp.top, lp.bottom, lp.height, lp.topMargin, lp.bottomMargin, getPaddingTop(), getPaddingBottom(), high);
            child.measure(MeasureSpec.makeMeasureSpec(Math.max(0, lp.right - lp.left), MeasureSpec.EXACTLY), h);
            putAlong(child, lp, high, wrapsHeight);
            if (wrapsWidth) width = Math.max(width, lp.right + lp.rightMargin);
            if (wrapsHeight) height = Math.max(height, lp.bottom + lp.bottomMargin);
        }
        base = null;
        for (View child : along) {
            if (child.getVisibility() == GONE || child.getBaseline() < 0) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams(), best = base == null ? null : (LayoutParams) base.getLayoutParams();
            if (best == null || lp.top < best.top || lp.top == best.top && lp.left < best.left) base = child;
        }
        if (wrapsWidth) {
            width = resolveSize(Math.max(width + getPaddingRight(), getSuggestedMinimumWidth()), widthSpec);
            for (View child : across) {
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                int w = child.getMeasuredWidth();
                if (lp.is(CENTER_IN_PARENT) || lp.is(CENTER_HORIZONTAL)) lp.left = (width - w) / 2;
                else if (lp.is(ALIGN_PARENT_RIGHT) || lp.is(ALIGN_PARENT_END)) lp.left = width - getPaddingRight() - lp.rightMargin - w;
                else continue;
                lp.right = lp.left + w;
            }
        }
        if (wrapsHeight) {
            height = resolveSize(Math.max(height + getPaddingBottom(), getSuggestedMinimumHeight()), heightSpec);
            for (View child : along) {
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                int h = child.getMeasuredHeight();
                if (lp.is(CENTER_IN_PARENT) || lp.is(CENTER_VERTICAL)) lp.top = (height - h) / 2;
                else if (lp.is(ALIGN_PARENT_BOTTOM)) lp.top = height - getPaddingBottom() - lp.bottomMargin - h;
                else continue;
                lp.bottom = lp.top + h;
            }
        }
        int x = gravity & Gravity.HORIZONTAL_GRAVITY_MASK, y = gravity & Gravity.VERTICAL_GRAVITY_MASK;
        if (x != Gravity.LEFT || y != Gravity.TOP) together(width, height);
        setMeasuredDimension(width, height);
    }

    /** Moves all of them as one thing. */
    private void together(int width, int height) {
        Rect all = null;
        for (View child : along) {
            if (child.getVisibility() == GONE || child.getId() != NO_ID && child.getId() == ignored) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            Rect one = new Rect(lp.left - lp.leftMargin, lp.top - lp.topMargin, lp.right + lp.rightMargin, lp.bottom + lp.bottomMargin);
            if (all == null) {
                all = one;
            } else {
                all.set(Math.min(all.left, one.left), Math.min(all.top, one.top), Math.max(all.right, one.right), Math.max(all.bottom, one.bottom));
            }
        }
        if (all == null) return;
        Rect to = new Rect();
        Gravity.apply(gravity, all.width(), all.height(), new Rect(getPaddingLeft(), getPaddingTop(), width - getPaddingRight(), height - getPaddingBottom()), to);
        int dx = to.left - all.left, dy = to.top - all.top;
        if (dx == 0 && dy == 0) return;
        for (View child : along) {
            if (child.getVisibility() == GONE || child.getId() != NO_ID && child.getId() == ignored) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            lp.left += dx;
            lp.right += dx;
            lp.top += dy;
            lp.bottom += dy;
        }
    }

    private void putAcross(View child, LayoutParams lp, int width, boolean wraps) {
        int w = child.getMeasuredWidth();
        if (lp.left == NONE && lp.right != NONE) {
            lp.left = lp.right - w;
        } else if (lp.left != NONE && lp.right == NONE) {
            lp.right = lp.left + w;
        } else if (lp.left == NONE) {
            boolean middle = (lp.is(CENTER_IN_PARENT) || lp.is(CENTER_HORIZONTAL)) && !wraps;
            lp.left = middle ? (width - w) / 2 : getPaddingLeft() + lp.leftMargin;
            lp.right = lp.left + w;
        }
    }

    private void putAlong(View child, LayoutParams lp, int height, boolean wraps) {
        int h = child.getMeasuredHeight();
        if (lp.top == NONE && lp.bottom != NONE) {
            lp.top = lp.bottom - h;
        } else if (lp.top != NONE && lp.bottom == NONE) {
            lp.bottom = lp.top + h;
        } else if (lp.top == NONE) {
            boolean middle = (lp.is(CENTER_IN_PARENT) || lp.is(CENTER_VERTICAL)) && !wraps;
            lp.top = middle ? (height - h) / 2 : getPaddingTop() + lp.topMargin;
            lp.bottom = lp.top + h;
        }
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0, n = getChildCount(); i < n; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            child.layout(lp.left, lp.top, lp.right, lp.bottom);
        }
    }

    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() { return new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); }
    protected boolean checkLayoutParams(ViewGroup.LayoutParams params) { return params instanceof LayoutParams; }

    protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams from) {
        return from instanceof LayoutParams ? new LayoutParams((LayoutParams) from) : from instanceof MarginLayoutParams ? new LayoutParams((MarginLayoutParams) from) : new LayoutParams(from);
    }

    public CharSequence getAccessibilityClassName() { return "android.widget.RelativeLayout"; }
}
