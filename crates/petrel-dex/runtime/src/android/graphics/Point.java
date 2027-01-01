// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class Point implements android.os.Parcelable {
    public static final Creator<Point> CREATOR = new Creator<Point>() {
        public Point createFromParcel(android.os.Parcel in) { return in.readParcelable(null); }
        public Point[] newArray(int size) { return new Point[size]; }
    };

    public int x, y;

    public Point() {}

    public Point(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public Point(Point other) {
        this(other.x, other.y);
    }

    public final void set(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public final void set(Point other) { set(other.x, other.y); }
    public final void negate() { set(-x, -y); }
    public final void offset(int dx, int dy) { set(x + dx, y + dy); }
    public final boolean equals(int x, int y) { return this.x == x && this.y == y; }
    public boolean equals(Object other) { return other instanceof Point && equals(((Point) other).x, ((Point) other).y); }
    public int hashCode() { return (int) (31 * x + y); }
    public String toString() { return "Point(" + x + ", " + y + ")"; }
    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel out, int flags) { out.writeParcelable(new Point(this), flags); }
}
