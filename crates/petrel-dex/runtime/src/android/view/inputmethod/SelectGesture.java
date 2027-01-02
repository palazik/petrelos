// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.graphics.RectF;
import android.os.Parcel;
import android.os.Parcelable;

public final class SelectGesture extends PreviewableHandwritingGesture implements Parcelable {
    public static final Creator<SelectGesture> CREATOR = new Creator<SelectGesture>() {
        public SelectGesture createFromParcel(Parcel in) { return new SelectGesture((Integer) in.readValue(null), (RectF) in.readValue(null), (String) in.readValue(null)); }
        public SelectGesture[] newArray(int size) { return new SelectGesture[size]; }
    };

    private final int grain;
    private final RectF area;
    private SelectGesture(int grain, RectF area, String text) { super(GESTURE_TYPE_SELECT, text); this.grain = grain; this.area = area; }
    public int getGranularity() { return grain; }
    public RectF getSelectionArea() { return area; }
    Object[] parts() { return new Object[] {grain, area, getFallbackText()}; }

    public static final class Builder {
        private int grain;
        private RectF area;
        private String text;
        public Builder setGranularity(int value) { grain = value; return this; }
        public Builder setSelectionArea(RectF value) { area = value; return this; }
        public Builder setFallbackText(String value) { text = value; return this; }
        public SelectGesture build() { return new SelectGesture(grain(grain, "Selection"), area(area, "Selection"), text); }
    }
}
