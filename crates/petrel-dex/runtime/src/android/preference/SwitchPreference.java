// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Checkable;
import android.widget.Switch;

@Deprecated
public class SwitchPreference extends TwoStatePreference {
    private static final int[] LOOK = {android.R.attr.summaryOn, android.R.attr.summaryOff, android.R.attr.disableDependentsState, android.R.attr.switchTextOn, android.R.attr.switchTextOff};
    private CharSequence textOn, textOff;

    public SwitchPreference(Context context, AttributeSet attrs, int style, int otherStyle) {
        super(context, attrs, style, otherStyle);
        TypedArray look = context.obtainStyledAttributes(attrs, LOOK, style, otherStyle);
        read(look);
        textOn = look.getText(3);
        textOff = look.getText(4);
        look.recycle();
    }

    public SwitchPreference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public SwitchPreference(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.switchPreferenceStyle); }
    public SwitchPreference(Context context) { this(context, null); }

    void petrelWidget(ViewGroup frame) {
        Switch box = new Switch(getContext());
        box.setId(android.R.id.switch_widget);
        box.setFocusable(false);
        frame.addView(box, -2, -2);
    }

    protected void onBindView(View view) {
        super.onBindView(view);
        View box = view.findViewById(android.R.id.switch_widget);
        if (box instanceof Checkable) {
            if (box instanceof Switch) ((Switch) box).setOnCheckedChangeListener(null);
            ((Checkable) box).setChecked(isChecked());
            if (box instanceof Switch) {
                Switch own = (Switch) box;
                if (textOn != null) own.setTextOn(textOn);
                if (textOff != null) own.setTextOff(textOff);
                // It can also be moved by its thumb, not only by a touch of the row.
                own.setOnCheckedChangeListener((button, checked) -> {
                    if (callChangeListener(checked)) setChecked(checked);
                    else button.setChecked(!checked);
                });
            }
        }
        syncSummary(view);
    }

    public void setSwitchTextOn(CharSequence text) {
        textOn = text;
        notifyChanged();
    }

    public void setSwitchTextOff(CharSequence text) {
        textOff = text;
        notifyChanged();
    }

    public void setSwitchTextOn(int text) { setSwitchTextOn(getContext().getString(text)); }
    public void setSwitchTextOff(int text) { setSwitchTextOff(getContext().getString(text)); }
    public CharSequence getSwitchTextOn() { return textOn; }
    public CharSequence getSwitchTextOff() { return textOff; }
}
