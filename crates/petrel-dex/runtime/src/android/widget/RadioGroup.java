// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

public class RadioGroup extends LinearLayout {
    public interface OnCheckedChangeListener {
        void onCheckedChanged(RadioGroup group, int checkedId);
    }

    public static class LayoutParams extends LinearLayout.LayoutParams {
        public LayoutParams(Context c, AttributeSet attrs) { super(c, attrs); }
        public LayoutParams(int w, int h) { super(w, h); }
        public LayoutParams(int w, int h, float initWeight) { super(w, h, initWeight); }
        public LayoutParams(ViewGroup.LayoutParams p) { super(p); }
        public LayoutParams(ViewGroup.MarginLayoutParams source) { super(source); }

        @Override protected void setBaseAttributes(TypedArray a, int widthAttr, int heightAttr) {
            width = a.hasValue(widthAttr) ? a.getLayoutDimension(widthAttr, "layout_width") : WRAP_CONTENT;
            height = a.hasValue(heightAttr) ? a.getLayoutDimension(heightAttr, "layout_height") : WRAP_CONTENT;
        }
    }

    private static final int[] LOOK = {android.R.attr.checkedButton, android.R.attr.orientation};

    private int chosen = NO_ID, first;
    private boolean changing;
    private OnCheckedChangeListener listener;
    private OnHierarchyChangeListener others;
    private final CompoundButton.OnCheckedChangeListener hears = (button, on) -> {
        if (changing) return;
        if (chosen != NO_ID) mark(chosen, false);
        set(button.getId());
    };

    public RadioGroup(Context context) { this(context, null); }

    public RadioGroup(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, android.R.attr.radioButtonStyle, 0);
        first = chosen = a.getResourceId(0, NO_ID);
        setOrientation(a.getInt(1, VERTICAL));
        a.recycle();
        super.setOnHierarchyChangeListener(new OnHierarchyChangeListener() {
            @Override public void onChildViewAdded(View parent, View child) {
                if (parent == RadioGroup.this && child instanceof RadioButton) {
                    if (child.getId() == NO_ID) child.setId(View.generateViewId());
                    ((RadioButton) child).setOnCheckedChangeWidgetListener(hears);
                }
                if (others != null) others.onChildViewAdded(parent, child);
            }

            @Override public void onChildViewRemoved(View parent, View child) {
                if (parent == RadioGroup.this && child instanceof RadioButton) ((RadioButton) child).setOnCheckedChangeWidgetListener(null);
                if (others != null) others.onChildViewRemoved(parent, child);
            }
        });
    }

    @Override public void setOnHierarchyChangeListener(OnHierarchyChangeListener listener) { others = listener; }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        if (first == NO_ID) return;
        changing = true;
        mark(first, true);
        changing = false;
        set(first);
    }

    @Override public void addView(View child, int index, ViewGroup.LayoutParams params) {
        if (child instanceof RadioButton && child.getId() == NO_ID) child.setId(View.generateViewId());
        if (child instanceof RadioButton && ((RadioButton) child).isChecked()) {
            changing = true;
            if (chosen != NO_ID) mark(chosen, false);
            changing = false;
            set(child.getId());
        }
        super.addView(child, index, params);
    }

    public void check(int id) {
        if (id != NO_ID && id == chosen) return;
        if (chosen != NO_ID) mark(chosen, false);
        if (id != NO_ID) mark(id, true);
        set(id);
    }

    private void set(int id) {
        boolean other = id != chosen;
        chosen = id;
        if (other && listener != null) listener.onCheckedChanged(this, id);
    }

    private void mark(int id, boolean on) {
        View view = findViewById(id);
        if (!(view instanceof RadioButton)) return;
        boolean before = changing;
        changing = true;
        ((RadioButton) view).setChecked(on);
        changing = before;
    }

    public int getCheckedRadioButtonId() { return chosen; }
    public void clearCheck() { check(NO_ID); }
    public void setOnCheckedChangeListener(OnCheckedChangeListener listener) { this.listener = listener; }
    @Override public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    @Override protected boolean checkLayoutParams(ViewGroup.LayoutParams p) { return p instanceof LayoutParams; }
    @Override protected LinearLayout.LayoutParams generateDefaultLayoutParams() { return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT); }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.RadioGroup"; }
}
