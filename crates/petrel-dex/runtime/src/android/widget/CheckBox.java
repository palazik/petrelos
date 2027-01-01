// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import petrel.Looks;

public class CheckBox extends CompoundButton {
    public CheckBox(Context context) { this(context, null); }
    public CheckBox(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.checkboxStyle); }
    public CheckBox(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }
    public CheckBox(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) { super(context, attrs, defStyleAttr, defStyleRes); }

    @Override int ours() { return android.R.attr.checkboxStyle; }
    @Override Drawable look(Context context) { return Looks.picture(context, "check"); }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.CheckBox"; }
}
