// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class ScaleXSpan extends MetricAffectingSpan implements ParcelableSpan {
    private final float proportion;

    public ScaleXSpan(float proportion) {
        this.proportion = proportion;
    }

    public ScaleXSpan(Parcel in) {
        this(in.readFloat());
    }

    public int getSpanTypeId() { return 4; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeFloat(proportion); }
    public float getScaleX() { return proportion; }
    public void updateDrawState(TextPaint paint) { paint.setTextScaleX(paint.getTextScaleX() * proportion); }
    public void updateMeasureState(TextPaint paint) { paint.setTextScaleX(paint.getTextScaleX() * proportion); }
    public String toString() { return "ScaleXSpan{proportion=" + proportion + "}"; }
}
