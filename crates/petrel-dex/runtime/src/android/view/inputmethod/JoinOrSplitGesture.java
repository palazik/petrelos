// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.graphics.PointF;
import android.os.Parcel;
import android.os.Parcelable;

public final class JoinOrSplitGesture extends HandwritingGesture implements Parcelable {
    public static final Creator<JoinOrSplitGesture> CREATOR = new Creator<JoinOrSplitGesture>() {
        public JoinOrSplitGesture createFromParcel(Parcel in) { return new JoinOrSplitGesture((PointF) in.readValue(null), (String) in.readValue(null)); }
        public JoinOrSplitGesture[] newArray(int size) { return new JoinOrSplitGesture[size]; }
    };

    private final PointF point;
    private JoinOrSplitGesture(PointF point, String text) { super(GESTURE_TYPE_JOIN_OR_SPLIT, text); this.point = point; }
    public PointF getJoinOrSplitPoint() { return point; }
    Object[] parts() { return new Object[] {point, getFallbackText()}; }

    public static final class Builder {
        private PointF point;
        private String text;
        public Builder setJoinOrSplitPoint(PointF value) { point = value; return this; }
        public Builder setFallbackText(String value) { text = value; return this; }
        public JoinOrSplitGesture build() { return new JoinOrSplitGesture(need(point, "Point must be set."), text); }
    }
}
