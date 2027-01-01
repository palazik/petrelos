// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import petrel.Tint;

public class CheckedTextView extends TextView implements Checkable {
    private static final int[] CHECKED = {android.R.attr.state_checked};
    private static final int[] LOOK = {android.R.attr.checkMark, android.R.attr.checkMarkTint, android.R.attr.checkMarkTintMode, android.R.attr.checked};

    private boolean checked;
    private Drawable mark;
    private final Tint tint = new Tint();

    public CheckedTextView(Context context) { this(context, null); }
    public CheckedTextView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.checkedTextViewStyle); }
    public CheckedTextView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public CheckedTextView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        tint.read(a, 1, 2);
        setCheckMarkDrawable(a.getDrawable(0));
        setChecked(a.getBoolean(3, false));
        a.recycle();
    }

    @Override public void toggle() { setChecked(!checked); }
    @Override public boolean isChecked() { return checked; }

    @Override public void setChecked(boolean checked) {
        if (this.checked == checked) return;
        this.checked = checked;
        refreshDrawableState();
    }

    public void setCheckMarkDrawable(int resId) { setCheckMarkDrawable(resId != 0 ? getContext().getDrawable(resId) : null); }

    public void setCheckMarkDrawable(Drawable d) {
        if (mark != null) {
            mark.setCallback(null);
            unscheduleDrawable(mark);
        }
        mark = d;
        if (d != null) {
            d.setVisible(getVisibility() == VISIBLE, false);
            d.setState(CHECKED);
            d.setState(getDrawableState());
            color();
        }
        requestLayout();
        invalidate();
    }

    private void color() {
        mark = tint.on(mark, this);
        if (mark != null) mark.setCallback(this);
    }

    public void setCheckMarkTintList(ColorStateList list) { tint.list = list; color(); }
    public ColorStateList getCheckMarkTintList() { return tint.list; }
    public void setCheckMarkTintMode(PorterDuff.Mode tintMode) { tint.mode = tintMode; color(); }
    public void setCheckMarkTintBlendMode(BlendMode tintMode) { setCheckMarkTintMode(Tint.old(tintMode)); }
    public PorterDuff.Mode getCheckMarkTintMode() { return tint.mode; }
    public BlendMode getCheckMarkTintBlendMode() { return tint.blend(); }

    @Override public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        if (mark != null) mark.setVisible(visibility == VISIBLE, false);
    }

    @Override public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (mark != null) mark.jumpToCurrentState();
    }

    @Override protected boolean verifyDrawable(Drawable who) { return super.verifyDrawable(who) || who != null && who == mark; }
    public Drawable getCheckMarkDrawable() { return mark; }

    @Override public int getCompoundPaddingRight() { return super.getCompoundPaddingRight() + (mark == null ? 0 : mark.getIntrinsicWidth()); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mark == null) return;
        int high = mark.getIntrinsicHeight(), wide = mark.getIntrinsicWidth(), y = 0;
        switch (getGravity() & Gravity.VERTICAL_GRAVITY_MASK) {
            case Gravity.BOTTOM: y = getHeight() - high; break;
            case Gravity.CENTER_VERTICAL: y = (getHeight() - high) / 2; break;
            default:
        }
        int x = getWidth() - getPaddingRight() - wide + getScrollX();
        mark.setBounds(x, y, x + wide, y + high);
        mark.draw(canvas);
    }

    @Override protected int[] onCreateDrawableState(int extraSpace) {
        int[] state = super.onCreateDrawableState(extraSpace + 1);
        if (checked) mergeDrawableStates(state, CHECKED);
        return state;
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (mark != null && mark.isStateful() && mark.setState(getDrawableState())) invalidateDrawable(mark);
    }

    @Override public void drawableHotspotChanged(float x, float y) {
        super.drawableHotspotChanged(x, y);
        if (mark != null) mark.setHotspot(x, y);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.CheckedTextView"; }

    @Override public Parcelable onSaveInstanceState() {
        CompoundButton.SavedState out = new CompoundButton.SavedState(super.onSaveInstanceState());
        out.checked = checked;
        return out;
    }

    @Override public void onRestoreInstanceState(Parcelable state) {
        CompoundButton.SavedState saved = (CompoundButton.SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        setChecked(saved.checked);
        requestLayout();
    }

    @Override public void onInitializeAccessibilityEvent(AccessibilityEvent event) {
        super.onInitializeAccessibilityEvent(event);
        event.setChecked(checked);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setCheckable(true);
        info.setChecked(checked);
    }
}
