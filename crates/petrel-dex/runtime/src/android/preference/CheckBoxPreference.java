// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.Checkable;

@Deprecated
public class CheckBoxPreference extends TwoStatePreference {
    private static final int[] LOOK = {android.R.attr.summaryOn, android.R.attr.summaryOff, android.R.attr.disableDependentsState};

    public CheckBoxPreference(Context context, AttributeSet attrs, int style, int otherStyle) {
        super(context, attrs, style, otherStyle);
        TypedArray look = context.obtainStyledAttributes(attrs, LOOK, style, otherStyle);
        read(look);
        look.recycle();
    }

    public CheckBoxPreference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public CheckBoxPreference(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.checkBoxPreferenceStyle); }
    public CheckBoxPreference(Context context) { this(context, null); }

    void petrelWidget(ViewGroup frame) {
        CheckBox box = new CheckBox(getContext());
        box.setId(android.R.id.checkbox);
        box.setClickable(false);
        box.setFocusable(false);
        frame.addView(box, -2, -2);
    }

    protected void onBindView(View view) {
        super.onBindView(view);
        View box = view.findViewById(android.R.id.checkbox);
        if (box instanceof Checkable) ((Checkable) box).setChecked(isChecked());
        syncSummary(view);
    }
}
