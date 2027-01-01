// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class SuperscriptSpan extends MetricAffectingSpan implements ParcelableSpan {
    public SuperscriptSpan() {}
    public SuperscriptSpan(Parcel in) {}

    public int getSpanTypeId() { return 14; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) {}
    public void updateDrawState(TextPaint paint) { paint.baselineShift += (int) (paint.ascent() / 2); }
    public void updateMeasureState(TextPaint paint) { paint.baselineShift += (int) (paint.ascent() / 2); }
    public String toString() { return "SuperscriptSpan{}"; }
}
