// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

public class TabWidget extends LinearLayout implements View.OnFocusChangeListener {
    interface Listener {
        void chosen(int index, boolean clicked);
    }

    private static final int[] LOOK = {android.R.attr.tabStripEnabled, android.R.attr.tabStripLeft, android.R.attr.tabStripRight};

    Listener listener;
    private int chosen = -1;
    private Drawable left, right;
    private boolean strips;

    public TabWidget(Context context) { this(context, null); }
    public TabWidget(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.tabWidgetStyle); }
    public TabWidget(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public TabWidget(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        left = a.getDrawable(1);
        right = a.getDrawable(2);
        strips = a.getBoolean(0, left != null || right != null);
        a.recycle();
        setChildrenDrawingOrderEnabled(true);
    }

    /** The chosen one is drawn over its neighbours. */
    @Override protected int getChildDrawingOrder(int childCount, int i) {
        if (chosen < 0 || chosen >= childCount) return i;
        return i == childCount - 1 ? chosen : i >= chosen ? i + 1 : i;
    }

    public View getChildTabViewAt(int index) { return getChildAt(index); }
    public int getTabCount() { return getChildCount(); }
    public void setDividerDrawable(int resId) { setDividerDrawable(getContext().getDrawable(resId)); }
    public void setLeftStripDrawable(Drawable drawable) { left = drawable; invalidate(); }
    public void setLeftStripDrawable(int resId) { setLeftStripDrawable(getContext().getDrawable(resId)); }
    public Drawable getLeftStripDrawable() { return left; }
    public void setRightStripDrawable(Drawable drawable) { right = drawable; invalidate(); }
    public void setRightStripDrawable(int resId) { setRightStripDrawable(getContext().getDrawable(resId)); }
    public Drawable getRightStripDrawable() { return right; }
    public void setStripEnabled(boolean stripEnabled) { strips = stripEnabled; invalidate(); }
    public boolean isStripEnabled() { return strips; }

    @Override public void childDrawableStateChanged(View child) {
        if (chosen >= 0 && child == getChildAt(chosen)) invalidate();
        super.childDrawableStateChanged(child);
    }

    @Override public void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        View child = strips ? getChildAt(chosen) : null;
        if (child == null) return;
        strip(canvas, left, child, 0, child.getLeft());
        strip(canvas, right, child, child.getRight(), getWidth());
    }

    private void strip(Canvas canvas, Drawable d, View child, int from, int to) {
        if (d == null) return;
        d.setState(child.getDrawableState());
        d.setBounds(from, getHeight() - d.getIntrinsicHeight(), to, getHeight());
        d.draw(canvas);
    }

    public void setCurrentTab(int index) {
        if (index < 0 || index >= getTabCount() || index == chosen) return;
        if (chosen != -1 && getChildAt(chosen) != null) getChildAt(chosen).setSelected(false);
        chosen = index;
        getChildAt(index).setSelected(true);
    }

    public void focusCurrentTab(int index) {
        int old = chosen;
        setCurrentTab(index);
        if (old != index) getChildAt(index).requestFocus();
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        for (int i = 0; i < getTabCount(); i++) getChildAt(i).setEnabled(enabled);
    }

    @Override public void addView(View child) {
        if (child.getLayoutParams() == null) child.setLayoutParams(new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        child.setFocusable(true);
        child.setClickable(true);
        super.addView(child);
        int index = getTabCount() - 1;
        child.setOnClickListener(view -> { if (listener != null) listener.chosen(index, true); });
    }

    @Override public void removeAllViews() {
        super.removeAllViews();
        chosen = -1;
    }

    @Override public void onFocusChange(View v, boolean hasFocus) {}
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.TabWidget"; }
}
