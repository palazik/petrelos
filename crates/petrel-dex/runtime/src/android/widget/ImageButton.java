// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.util.AttributeSet;

public class ImageButton extends ImageView {
    public ImageButton(Context context) { this(context, null); }
    public ImageButton(Context context, AttributeSet attrs) { this(context, attrs, attr.imageButtonStyle); }
    public ImageButton(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public ImageButton(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        setFocusable(true);
    }

    protected boolean onSetAlpha(int alpha) { return false; }
    public CharSequence getAccessibilityClassName() { return "android.widget.ImageButton"; }
}
