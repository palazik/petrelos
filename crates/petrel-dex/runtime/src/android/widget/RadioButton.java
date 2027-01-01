// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import petrel.Looks;

public class RadioButton extends CompoundButton {
    public RadioButton(Context context) { this(context, null); }
    public RadioButton(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.radioButtonStyle); }
    public RadioButton(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }
    public RadioButton(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) { super(context, attrs, defStyleAttr, defStyleRes); }

    @Override int ours() { return android.R.attr.radioButtonStyle; }
    @Override Drawable look(Context context) { return Looks.picture(context, "radio"); }
    /** Only the choice of another one takes the mark away. */
    @Override public void toggle() { if (!isChecked()) super.toggle(); }
    @Override protected CharSequence getButtonStateDescription() { return isChecked() ? "Selected" : "Not selected"; }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.RadioButton"; }
}
