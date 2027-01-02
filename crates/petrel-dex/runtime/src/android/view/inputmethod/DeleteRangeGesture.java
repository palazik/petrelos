// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.graphics.RectF;
import android.os.Parcel;
import android.os.Parcelable;

public final class DeleteRangeGesture extends PreviewableHandwritingGesture implements Parcelable {
    public static final Creator<DeleteRangeGesture> CREATOR = new Creator<DeleteRangeGesture>() {
        public DeleteRangeGesture createFromParcel(Parcel in) { return new DeleteRangeGesture((Integer) in.readValue(null), (RectF) in.readValue(null), (RectF) in.readValue(null), (String) in.readValue(null)); }
        public DeleteRangeGesture[] newArray(int size) { return new DeleteRangeGesture[size]; }
    };

    private final int grain;
    private final RectF start;
    private final RectF end;
    private DeleteRangeGesture(int grain, RectF start, RectF end, String text) { super(GESTURE_TYPE_DELETE_RANGE, text); this.grain = grain; this.start = start; this.end = end; }
    public int getGranularity() { return grain; }
    public RectF getDeletionStartArea() { return start; }
    public RectF getDeletionEndArea() { return end; }
    Object[] parts() { return new Object[] {grain, start, end, getFallbackText()}; }

    public static final class Builder {
        private int grain;
        private RectF start;
        private RectF end;
        private String text;
        public Builder setGranularity(int value) { grain = value; return this; }
        public Builder setDeletionStartArea(RectF value) { start = value; return this; }
        public Builder setDeletionEndArea(RectF value) { end = value; return this; }
        public Builder setFallbackText(String value) { text = value; return this; }
        public DeleteRangeGesture build() { return new DeleteRangeGesture(grain(grain, "Deletion"), area(start, "Deletion"), area(end, "Deletion"), text); }
    }
}
