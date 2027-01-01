// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class Rect implements android.os.Parcelable {
    public static final Creator<Rect> CREATOR = new Creator<Rect>() {
        public Rect createFromParcel(android.os.Parcel in) { return in.readParcelable(null); }
        public Rect[] newArray(int size) { return new Rect[size]; }
    };

    public int left, top, right, bottom;

    public Rect() {}

    public Rect(int left, int top, int right, int bottom) {
        set(left, top, right, bottom);
    }

    public Rect(Rect other) {
        if (other != null) set(other);
    }

    public void set(int left, int top, int right, int bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    public void set(Rect other) { set(other.left, other.top, other.right, other.bottom); }
    public void setEmpty() { set(0, 0, 0, 0); }
    public final boolean isEmpty() { return left >= right || top >= bottom; }
    public final int width() { return right - left; }
    public final int height() { return bottom - top; }
    public void offset(int x, int y) { set(left + x, top + y, right + x, bottom + y); }
    public void offsetTo(int x, int y) { offset(x - left, y - top); }
    public void inset(int x, int y) { set(left + x, top + y, right - x, bottom - y); }
    public boolean contains(int x, int y) { return x >= left && x < right && y >= top && y < bottom; }
    public boolean contains(Rect other) { return contains(other.left, other.top, other.right, other.bottom); }
    public boolean intersect(Rect other) { return intersect(other.left, other.top, other.right, other.bottom); }
    public boolean intersects(int l, int t, int r, int b) { return left < r && l < right && top < b && t < bottom; }
    public static boolean intersects(Rect a, Rect b) { return a.intersects(b.left, b.top, b.right, b.bottom); }
    public boolean setIntersect(Rect a, Rect b) {
        if (!intersects(a, b)) return false;
        set(Math.max(a.left, b.left), Math.max(a.top, b.top), Math.min(a.right, b.right), Math.min(a.bottom, b.bottom));
        return true;
    }

    public boolean contains(int l, int t, int r, int b) {
        return !isEmpty() && left <= l && top <= t && right >= r && bottom >= b;
    }

    public boolean intersect(int l, int t, int r, int b) {
        if (!intersects(l, t, r, b)) return false;
        set(Math.max(left, l), Math.max(top, t), Math.min(right, r), Math.min(bottom, b));
        return true;
    }

    public void union(Rect other) { union(other.left, other.top, other.right, other.bottom); }
    public void union(int x, int y) { set(Math.min(left, x), Math.min(top, y), Math.max(right, x), Math.max(bottom, y)); }

    public void union(int l, int t, int r, int b) {
        if (l >= r || t >= b) return;
        if (isEmpty()) set(l, t, r, b);
        else set(Math.min(left, l), Math.min(top, t), Math.max(right, r), Math.max(bottom, b));
    }

    public void sort() { set(Math.min(left, right), Math.min(top, bottom), Math.max(left, right), Math.max(top, bottom)); }
    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel out, int flags) { out.writeParcelable(new Rect(this), flags); }
    public void readFromParcel(android.os.Parcel in) { set(in.<Rect>readParcelable(null)); }

    public boolean equals(Object other) {
        if (!(other instanceof Rect)) return false;
        Rect one = (Rect) other;
        return one.left == left && one.top == top && one.right == right && one.bottom == bottom;
    }

    public int hashCode() { return (int) (((left * 31 + top) * 31 + right) * 31 + bottom); }
    public String toString() { return "Rect(" + left + ", " + top + " - " + right + ", " + bottom + ")"; }
    public String toShortString() { return "[" + left + "," + top + "][" + right + "," + bottom + "]"; }
    public final int centerX() { return left + right >> 1; }
    public final int centerY() { return top + bottom >> 1; }
    public final float exactCenterX() { return (left + right) / 2f; }
    public final float exactCenterY() { return (top + bottom) / 2f; }
    public String flattenToString() { return left + " " + top + " " + right + " " + bottom; }
}
