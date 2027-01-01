// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Paint;

public class TextPaint extends Paint {
    public int bgColor, baselineShift, linkColor;
    public int[] drawableState;
    public float density = 1;
    public int underlineColor;
    public float underlineThickness;

    public TextPaint() {}

    public TextPaint(int flags) {
        super(flags);
    }

    public TextPaint(Paint other) {
        super(other);
        if (other instanceof TextPaint) take((TextPaint) other);
    }

    public void set(TextPaint other) {
        if (other == this) return;
        super.set(other);
        take(other);
    }

    private void take(TextPaint other) {
        bgColor = other.bgColor;
        baselineShift = other.baselineShift;
        linkColor = other.linkColor;
        drawableState = other.drawableState;
        density = other.density;
        underlineColor = other.underlineColor;
        underlineThickness = other.underlineThickness;
    }

    public void setUnderlineText(int color, float thickness) {
        underlineColor = color;
        underlineThickness = thickness;
    }

    public float getUnderlineThickness() { return underlineColor != 0 ? underlineThickness : super.getUnderlineThickness(); }
}
