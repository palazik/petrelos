// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.graphics.PointF;
import android.os.Parcel;
import android.os.Parcelable;

public final class InsertGesture extends HandwritingGesture implements Parcelable {
    public static final Creator<InsertGesture> CREATOR = new Creator<InsertGesture>() {
        public InsertGesture createFromParcel(Parcel in) { return new InsertGesture((String) in.readValue(null), (PointF) in.readValue(null), (String) in.readValue(null)); }
        public InsertGesture[] newArray(int size) { return new InsertGesture[size]; }
    };

    private final String insert;
    private final PointF point;
    private InsertGesture(String insert, PointF point, String text) { super(GESTURE_TYPE_INSERT, text); this.insert = insert; this.point = point; }
    public String getTextToInsert() { return insert; }
    public PointF getInsertionPoint() { return point; }
    Object[] parts() { return new Object[] {insert, point, getFallbackText()}; }

    public static final class Builder {
        private String insert;
        private PointF point;
        private String text;
        public Builder setTextToInsert(String value) { insert = value; return this; }
        public Builder setInsertionPoint(PointF value) { point = value; return this; }
        public Builder setFallbackText(String value) { text = value; return this; }
        public InsertGesture build() { return new InsertGesture(need(point == null ? null : insert, point == null ? "Insertion point must be set." : "Text to insert must be set."), point, text); }
    }
}
