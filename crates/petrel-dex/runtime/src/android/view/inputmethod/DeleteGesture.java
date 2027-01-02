// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.graphics.RectF;
import android.os.Parcel;
import android.os.Parcelable;

public final class DeleteGesture extends PreviewableHandwritingGesture implements Parcelable {
    public static final Creator<DeleteGesture> CREATOR = new Creator<DeleteGesture>() {
        public DeleteGesture createFromParcel(Parcel in) { return new DeleteGesture((Integer) in.readValue(null), (RectF) in.readValue(null), (String) in.readValue(null)); }
        public DeleteGesture[] newArray(int size) { return new DeleteGesture[size]; }
    };

    private final int grain;
    private final RectF area;
    private DeleteGesture(int grain, RectF area, String text) { super(GESTURE_TYPE_DELETE, text); this.grain = grain; this.area = area; }
    public int getGranularity() { return grain; }
    public RectF getDeletionArea() { return area; }
    Object[] parts() { return new Object[] {grain, area, getFallbackText()}; }

    public static final class Builder {
        private int grain;
        private RectF area;
        private String text;
        public Builder setGranularity(int value) { grain = value; return this; }
        public Builder setDeletionArea(RectF value) { area = value; return this; }
        public Builder setFallbackText(String value) { text = value; return this; }
        public DeleteGesture build() { return new DeleteGesture(grain(grain, "Deletion"), area(area, "Deletion"), text); }
    }
}
