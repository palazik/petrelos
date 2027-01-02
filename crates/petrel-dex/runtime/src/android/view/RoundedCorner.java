// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Point;
import android.os.Parcel;
import android.os.Parcelable;

/** A corner of a screen that is round: around which point, and how far from it. */
public final class RoundedCorner implements Parcelable {
    public static final int POSITION_TOP_LEFT = 0, POSITION_TOP_RIGHT = 1, POSITION_BOTTOM_RIGHT = 2,
        POSITION_BOTTOM_LEFT = 3;
    public static final Parcelable.Creator<RoundedCorner> CREATOR = new Parcelable.Creator<RoundedCorner>() {
        public RoundedCorner createFromParcel(Parcel in) { return new RoundedCorner(in.readInt(), in.readInt(), in.readInt(), in.readInt()); }
        public RoundedCorner[] newArray(int size) { return new RoundedCorner[size]; }
    };
    private final int position, radius, x, y;

    public RoundedCorner(int position) { this(position, 0, 0, 0); }
    public RoundedCorner(int position, int radius, int x, int y) { this.position = position; this.radius = radius; this.x = x; this.y = y; }
    public int getPosition() { return position; }
    public int getRadius() { return radius; }
    public Point getCenter() { return new Point(x, y); }
    public boolean isEmpty() { return radius == 0 || x <= 0 || y <= 0; }

    public boolean equals(Object other) {
        if (!(other instanceof RoundedCorner)) return false;
        RoundedCorner o = (RoundedCorner) other;
        return o.position == position && o.radius == radius && o.x == x && o.y == y;
    }

    public int hashCode() { return ((position * 31 + radius) * 31 + x) * 31 + y; }
    public String toString() { return "RoundedCorner{position=" + "TopLeft TopRight BottomRight BottomLeft".split(" ")[position] + ", radius=" + radius + ", center=" + getCenter() + "}"; }
    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeInt(position);
        out.writeInt(radius);
        out.writeInt(x);
        out.writeInt(y);
    }
}
