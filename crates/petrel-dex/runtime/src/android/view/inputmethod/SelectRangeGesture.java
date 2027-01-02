// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.graphics.RectF;
import android.os.Parcel;
import android.os.Parcelable;

public final class SelectRangeGesture extends PreviewableHandwritingGesture implements Parcelable {
    public static final Creator<SelectRangeGesture> CREATOR = new Creator<SelectRangeGesture>() {
        public SelectRangeGesture createFromParcel(Parcel in) { return new SelectRangeGesture((Integer) in.readValue(null), (RectF) in.readValue(null), (RectF) in.readValue(null), (String) in.readValue(null)); }
        public SelectRangeGesture[] newArray(int size) { return new SelectRangeGesture[size]; }
    };

    private final int grain;
    private final RectF start;
    private final RectF end;
    private SelectRangeGesture(int grain, RectF start, RectF end, String text) { super(GESTURE_TYPE_SELECT_RANGE, text); this.grain = grain; this.start = start; this.end = end; }
    public int getGranularity() { return grain; }
    public RectF getSelectionStartArea() { return start; }
    public RectF getSelectionEndArea() { return end; }
    Object[] parts() { return new Object[] {grain, start, end, getFallbackText()}; }

    public static final class Builder {
        private int grain;
        private RectF start;
        private RectF end;
        private String text;
        public Builder setGranularity(int value) { grain = value; return this; }
        public Builder setSelectionStartArea(RectF value) { start = value; return this; }
        public Builder setSelectionEndArea(RectF value) { end = value; return this; }
        public Builder setFallbackText(String value) { text = value; return this; }
        public SelectRangeGesture build() { return new SelectRangeGesture(grain(grain, "Selection"), area(start, "Selection"), area(end, "Selection"), text); }
    }
}
