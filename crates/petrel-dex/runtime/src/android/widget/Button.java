// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.util.AttributeSet;

public class Button extends TextView {
    public Button(Context context) { this(context, null); }
    public Button(Context context, AttributeSet attrs) { this(context, attrs, attr.buttonStyle); }
    public Button(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public Button(Context context, AttributeSet attrs, int style, int otherwise) { super(context, attrs, style, otherwise); }
    public CharSequence getAccessibilityClassName() { return "android.widget.Button"; }
}
