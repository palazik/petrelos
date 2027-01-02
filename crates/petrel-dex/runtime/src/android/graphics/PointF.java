// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class PointF implements android.os.Parcelable {
    public static final Creator<PointF> CREATOR = new Creator<PointF>() {
        public PointF createFromParcel(android.os.Parcel in) { return in.readParcelable(null); }
        public PointF[] newArray(int size) { return new PointF[size]; }
    };

    public float x, y;

    public PointF() {}

    public PointF(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public PointF(android.graphics.Point other) {
        this(other.x, other.y);
    }

    public PointF(PointF other) {
        this(other.x, other.y);
    }

    public final void set(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public final void set(PointF other) { set(other.x, other.y); }
    public final void negate() { set(-x, -y); }
    public final void offset(float dx, float dy) { set(x + dx, y + dy); }
    public final boolean equals(float x, float y) { return this.x == x && this.y == y; }
    public boolean equals(Object other) { return other instanceof PointF && equals(((PointF) other).x, ((PointF) other).y); }
    public int hashCode() { return (int) (31 * x + y); }
    public String toString() { return "PointF(" + x + ", " + y + ")"; }
    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel out, int flags) { out.writeParcelable(new PointF(this), flags); }
    public final float length() { return length(x, y); }
    public static float length(float x, float y) { return (float) Math.hypot(x, y); }
}
