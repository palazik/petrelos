// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class RelativeSizeSpan extends MetricAffectingSpan implements ParcelableSpan {
    private final float proportion;

    public RelativeSizeSpan(float proportion) {
        this.proportion = proportion;
    }

    public RelativeSizeSpan(Parcel in) {
        this(in.readFloat());
    }

    public int getSpanTypeId() { return 3; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeFloat(proportion); }
    public float getSizeChange() { return proportion; }
    public void updateDrawState(TextPaint paint) { paint.setTextSize(paint.getTextSize() * proportion); }
    public void updateMeasureState(TextPaint paint) { paint.setTextSize(paint.getTextSize() * proportion); }
    public String toString() { return "RelativeSizeSpan{proportion=" + proportion + "}"; }
}
