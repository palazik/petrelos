// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.graphics.PointF;
import android.os.Parcel;
import android.os.Parcelable;

public final class RemoveSpaceGesture extends HandwritingGesture implements Parcelable {
    public static final Creator<RemoveSpaceGesture> CREATOR = new Creator<RemoveSpaceGesture>() {
        public RemoveSpaceGesture createFromParcel(Parcel in) { return new RemoveSpaceGesture((PointF) in.readValue(null), (PointF) in.readValue(null), (String) in.readValue(null)); }
        public RemoveSpaceGesture[] newArray(int size) { return new RemoveSpaceGesture[size]; }
    };

    private final PointF start;
    private final PointF end;
    private RemoveSpaceGesture(PointF start, PointF end, String text) { super(GESTURE_TYPE_REMOVE_SPACE, text); this.start = start; this.end = end; }
    public PointF getStartPoint() { return start; }
    public PointF getEndPoint() { return end; }
    Object[] parts() { return new Object[] {start, end, getFallbackText()}; }

    public static final class Builder {
        private PointF start;
        private PointF end;
        private String text;
        public Builder setPoints(PointF start, PointF end) { this.start = start; this.end = end; return this; }
        public Builder setFallbackText(String value) { text = value; return this; }
        public RemoveSpaceGesture build() { return new RemoveSpaceGesture(need(start, "Start and end points must be set."), need(end, "Start and end points must be set."), text); }
    }
}
