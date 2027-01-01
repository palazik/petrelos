// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.AttributeSet;
import petrel.Looks;

public class ToggleButton extends CompoundButton {
    private static final int[] LOOK = {android.R.attr.textOn, android.R.attr.textOff, android.R.attr.disabledAlpha, android.R.attr.background};

    private CharSequence on, off;
    private Drawable light;
    private float faint;

    public ToggleButton(Context context) { this(context, null); }
    public ToggleButton(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.buttonStyleToggle); }
    public ToggleButton(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public ToggleButton(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        boolean plain = Looks.ours(context, attrs, defStyleAttr, defStyleRes, android.R.attr.buttonStyleToggle);
        on = a.hasValue(0) || !plain ? a.getText(0) : "ON";
        off = a.hasValue(1) || !plain ? a.getText(1) : "OFF";
        faint = a.getFloat(2, 0.5f);
        if (plain && !a.hasValue(3) && !Looks.said(attrs, android.R.attr.background)) {
            setBackground(look(context));
            setGravity(android.view.Gravity.CENTER);
            if (getMinHeight() < Looks.dp(44)) setMinHeight(Looks.dp(44));
        }
        a.recycle();
        words();
    }

    @Override Drawable look(Context context) {
        StateListDrawable out = new StateListDrawable();
        out.addState(new int[] {android.R.attr.state_checked}, box(Looks.faint(Looks.accent(context), 0.3f)));
        out.addState(new int[0], box(Looks.color(context, android.R.attr.colorButtonNormal, 0xffe1e7f0)));
        return out;
    }

    private static Drawable box(int color) {
        GradientDrawable out = new GradientDrawable();
        out.setColor(color);
        out.setCornerRadius(Looks.dp(12));
        out.setPadding(Looks.dp(16), Looks.dp(8), Looks.dp(16), Looks.dp(8));
        return out;
    }

    @Override public void setChecked(boolean checked) {
        super.setChecked(checked);
        words();
    }

    private void words() {
        if (isChecked() && on != null) setText(on);
        else if (!isChecked() && off != null) setText(off);
    }

    public CharSequence getTextOn() { return on; }
    public void setTextOn(CharSequence textOn) { on = textOn; }
    public CharSequence getTextOff() { return off; }
    public void setTextOff(CharSequence textOff) { off = textOff; }
    public float getDisabledAlpha() { return faint; }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        light(getBackground());
    }

    @Override public void setBackgroundDrawable(Drawable d) {
        super.setBackgroundDrawable(d);
        light(d);
    }

    private void light(Drawable background) {
        light = background instanceof LayerDrawable ? ((LayerDrawable) background).findDrawableByLayerId(android.R.id.toggle) : null;
        if (light != null) light.mutate();
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (light != null) light.setAlpha(isEnabled() ? 255 : (int) (255 * faint));
    }

    @Override protected CharSequence getButtonStateDescription() { return isChecked() ? on == null ? "ON" : on : off == null ? "OFF" : off; }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.ToggleButton"; }
}
