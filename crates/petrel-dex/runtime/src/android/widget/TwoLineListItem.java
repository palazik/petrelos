// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.util.AttributeSet;

public class TwoLineListItem extends RelativeLayout {
    private TextView first, second;

    public TwoLineListItem(Context context) { this(context, null); }
    public TwoLineListItem(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public TwoLineListItem(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }
    public TwoLineListItem(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) { super(context, attrs, defStyleAttr, defStyleRes); }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        petrelLines();
    }

    /** Looks for the lines. For layouts that are not made from XML. */
    public void petrelLines() {
        first = findViewById(android.R.id.text1);
        second = findViewById(android.R.id.text2);
    }

    public TextView getText1() { return first; }
    public TextView getText2() { return second; }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.TwoLineListItem"; }
}
