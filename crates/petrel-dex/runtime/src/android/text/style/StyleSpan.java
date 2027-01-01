// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.graphics.Typeface;
import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class StyleSpan extends MetricAffectingSpan implements ParcelableSpan {
    private final int style, adjustment;

    public StyleSpan(int style) {
        this(style, 0);
    }

    public StyleSpan(int style, int fontWeightAdjustment) {
        this.style = style;
        adjustment = fontWeightAdjustment;
    }

    public StyleSpan(Parcel in) {
        this(in.readInt(), in.readInt());
    }

    public int getSpanTypeId() { return 7; }
    public int describeContents() { return 0; }
    public int getStyle() { return style; }
    public int getFontWeightAdjustment() { return adjustment; }
    public void updateMeasureState(TextPaint paint) { updateDrawState(paint); }
    public String toString() { return "StyleSpan{style=" + style + ", fontWeightAdjustment=" + adjustment + "}"; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeInt(style);
        out.writeInt(adjustment);
    }

    public void updateDrawState(TextPaint paint) {
        Typeface old = paint.getTypeface();
        paint.setTypeface(Typeface.create(old == null ? Typeface.DEFAULT : old, style | (old == null ? 0 : old.getStyle())));
    }
}
