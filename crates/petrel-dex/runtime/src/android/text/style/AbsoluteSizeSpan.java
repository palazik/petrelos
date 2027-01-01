// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;

public class AbsoluteSizeSpan extends MetricAffectingSpan implements ParcelableSpan {
    private final int size;
    private final boolean dip;

    public AbsoluteSizeSpan(int size) {
        this(size, false);
    }

    public AbsoluteSizeSpan(int size, boolean dip) {
        this.size = size;
        this.dip = dip;
    }

    public AbsoluteSizeSpan(Parcel in) {
        this(in.readInt(), in.readInt() != 0);
    }

    public int getSpanTypeId() { return 16; }
    public int describeContents() { return 0; }
    public int getSize() { return size; }
    public boolean getDip() { return dip; }
    public void updateDrawState(TextPaint paint) { paint.setTextSize(dip ? size * paint.density : size); }
    public void updateMeasureState(TextPaint paint) { updateDrawState(paint); }
    public String toString() { return "AbsoluteSizeSpan{size=" + size + ", isDip=" + dip + "}"; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeInt(size);
        out.writeInt(dip ? 1 : 0);
    }
}
