// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.SoundEffectConstants;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import petrel.Looks;
import petrel.Tint;

public abstract class CompoundButton extends Button implements Checkable {
    public interface OnCheckedChangeListener {
        void onCheckedChanged(CompoundButton buttonView, boolean isChecked);
    }

    private static final int[] CHECKED = {android.R.attr.state_checked};
    private static final int[] LOOK = {android.R.attr.button, android.R.attr.buttonTint, android.R.attr.buttonTintMode, android.R.attr.checked,
        android.R.attr.clickable, android.R.attr.focusable};

    private boolean checked, telling, described;
    private Drawable mButtonDrawable;
    private final Tint tint = new Tint();
    private OnCheckedChangeListener listener, group;

    public CompoundButton(Context context) { this(context, null); }
    public CompoundButton(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public CompoundButton(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public CompoundButton(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        tint.read(a, 1, 2);
        Drawable button = a.getDrawable(0);
        boolean plain = ours() != 0 && Looks.ours(context, attrs, defStyleAttr, defStyleRes, ours());
        if (button == null && plain && !Looks.said(attrs, android.R.attr.button)) button = look(context);
        if (button != null) setButtonDrawable(button);
        if (plain && !Looks.said(attrs, android.R.attr.gravity)) setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        setChecked(a.getBoolean(3, false));
        if (!a.hasValue(4)) setClickable(true);
        if (!a.hasValue(5)) setFocusable(true);
        a.recycle();
    }

    /** The name of Android's style for this, and our own picture for who has no other. */
    int ours() { return -1; }
    Drawable look(Context context) { return null; }

    @Override public void toggle() { setChecked(!checked); }

    @Override public boolean performClick() {
        toggle();
        boolean heard = super.performClick();
        if (!heard) playSoundEffect(SoundEffectConstants.CLICK);
        return heard;
    }

    @Override public boolean isChecked() { return checked; }

    protected CharSequence getButtonStateDescription() { return checked ? "Checked" : "Not checked"; }

    @Override public void setStateDescription(CharSequence stateDescription) {
        described = stateDescription != null;
        super.setStateDescription(stateDescription);
    }

    protected void setDefaultStateDescription() { if (!described) super.setStateDescription(getButtonStateDescription()); }

    @Override public void setChecked(boolean checked) {
        if (this.checked == checked) return;
        this.checked = checked;
        refreshDrawableState();
        // Who listens may put it back. That is not told again.
        if (telling) return;
        telling = true;
        if (listener != null) listener.onCheckedChanged(this, checked);
        if (group != null) group.onCheckedChanged(this, this.checked);
        telling = false;
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener listener) { this.listener = listener; }
    void setOnCheckedChangeWidgetListener(OnCheckedChangeListener listener) { group = listener; }

    public void setButtonDrawable(int resId) { setButtonDrawable(resId != 0 ? getContext().getDrawable(resId) : null); }

    public void setButtonDrawable(Drawable drawable) {
        if (mButtonDrawable == drawable) return;
        if (mButtonDrawable != null) {
            mButtonDrawable.setCallback(null);
            unscheduleDrawable(mButtonDrawable);
        }
        mButtonDrawable = drawable;
        if (drawable != null) {
            drawable.setCallback(this);
            if (drawable.isStateful()) drawable.setState(getDrawableState());
            drawable.setVisible(getVisibility() == VISIBLE, false);
            setMinHeight(drawable.getIntrinsicHeight());
            color();
        }
        requestLayout();
        invalidate();
    }

    public Drawable getButtonDrawable() { return mButtonDrawable; }
    public void setButtonIcon(Icon icon) { setButtonDrawable(icon == null ? null : icon.loadDrawable(getContext())); }

    private void color() {
        Drawable now = tint.on(mButtonDrawable, this);
        if (now != mButtonDrawable) now.setCallback(this);
        mButtonDrawable = now;
    }

    public void setButtonTintList(ColorStateList list) { tint.list = list; color(); }
    public ColorStateList getButtonTintList() { return tint.list; }
    public void setButtonTintMode(PorterDuff.Mode tintMode) { tint.mode = tintMode; color(); }
    public void setButtonTintBlendMode(BlendMode tintMode) { setButtonTintMode(Tint.old(tintMode)); }
    public PorterDuff.Mode getButtonTintMode() { return tint.mode; }
    public BlendMode getButtonTintBlendMode() { return tint.blend(); }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.CompoundButton"; }

    @Override public void onInitializeAccessibilityEvent(AccessibilityEvent event) {
        super.onInitializeAccessibilityEvent(event);
        event.setChecked(checked);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setCheckable(true);
        info.setChecked(checked);
    }

    @Override public int getCompoundPaddingLeft() {
        return super.getCompoundPaddingLeft() + (mButtonDrawable == null ? 0 : mButtonDrawable.getIntrinsicWidth());
    }

    @Override protected void onDraw(Canvas canvas) {
        Drawable button = mButtonDrawable;
        if (button != null) {
            int high = button.getIntrinsicHeight(), wide = button.getIntrinsicWidth(), top = 0;
            switch (getGravity() & Gravity.VERTICAL_GRAVITY_MASK) {
                case Gravity.BOTTOM: top = getHeight() - high; break;
                case Gravity.CENTER_VERTICAL: top = (getHeight() - high) / 2; break;
                default:
            }
            button.setBounds(0, top, wide, top + high);
            Drawable background = getBackground();
            if (background != null) background.setHotspotBounds(0, top, wide, top + high);
        }
        super.onDraw(canvas);
        if (button == null) return;
        int x = getScrollX(), y = getScrollY();
        if (x == 0 && y == 0) {
            button.draw(canvas);
        } else {
            canvas.translate(x, y);
            button.draw(canvas);
            canvas.translate(-x, -y);
        }
    }

    @Override protected int[] onCreateDrawableState(int extraSpace) {
        int[] state = super.onCreateDrawableState(extraSpace + 1);
        if (checked) mergeDrawableStates(state, CHECKED);
        return state;
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (mButtonDrawable != null && mButtonDrawable.isStateful() && mButtonDrawable.setState(getDrawableState())) invalidateDrawable(mButtonDrawable);
    }

    @Override public void drawableHotspotChanged(float x, float y) {
        super.drawableHotspotChanged(x, y);
        if (mButtonDrawable != null) mButtonDrawable.setHotspot(x, y);
    }

    @Override protected boolean verifyDrawable(Drawable who) { return super.verifyDrawable(who) || who != null && who == mButtonDrawable; }

    @Override public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (mButtonDrawable != null) mButtonDrawable.jumpToCurrentState();
    }

    static class SavedState extends BaseSavedState {
        boolean checked;

        SavedState(Parcelable superState) { super(superState); }

        SavedState(Parcel in) {
            super(in);
            checked = in.readInt() != 0;
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(checked ? 1 : 0);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    @Override public Parcelable onSaveInstanceState() {
        SavedState out = new SavedState(super.onSaveInstanceState());
        out.checked = checked;
        return out;
    }

    @Override public void onRestoreInstanceState(Parcelable state) {
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        setChecked(saved.checked);
        requestLayout();
    }
}
