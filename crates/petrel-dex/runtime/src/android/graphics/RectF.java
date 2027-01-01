// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class RectF implements android.os.Parcelable {
    public static final Creator<RectF> CREATOR = new Creator<RectF>() {
        public RectF createFromParcel(android.os.Parcel in) { return in.readParcelable(null); }
        public RectF[] newArray(int size) { return new RectF[size]; }
    };

    public float left, top, right, bottom;

    public RectF() {}

    public RectF(float left, float top, float right, float bottom) {
        set(left, top, right, bottom);
    }

    public RectF(RectF other) {
        if (other != null) set(other);
    }

    public RectF(Rect other) {
        if (other != null) set(other);
    }

    public void set(float left, float top, float right, float bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    public void set(RectF other) { set(other.left, other.top, other.right, other.bottom); }
    public void set(Rect other) { set(other.left, other.top, other.right, other.bottom); }
    public void setEmpty() { set(0, 0, 0, 0); }
    public final boolean isEmpty() { return left >= right || top >= bottom; }
    public final float width() { return right - left; }
    public final float height() { return bottom - top; }
    public void offset(float x, float y) { set(left + x, top + y, right + x, bottom + y); }
    public void offsetTo(float x, float y) { offset(x - left, y - top); }
    public void inset(float x, float y) { set(left + x, top + y, right - x, bottom - y); }
    public boolean contains(float x, float y) { return x >= left && x < right && y >= top && y < bottom; }
    public boolean contains(RectF other) { return contains(other.left, other.top, other.right, other.bottom); }
    public boolean intersect(RectF other) { return intersect(other.left, other.top, other.right, other.bottom); }
    public boolean intersects(float l, float t, float r, float b) { return left < r && l < right && top < b && t < bottom; }
    public static boolean intersects(RectF a, RectF b) { return a.intersects(b.left, b.top, b.right, b.bottom); }
    public boolean setIntersect(RectF a, RectF b) {
        if (!intersects(a, b)) return false;
        set(Math.max(a.left, b.left), Math.max(a.top, b.top), Math.min(a.right, b.right), Math.min(a.bottom, b.bottom));
        return true;
    }

    public boolean contains(float l, float t, float r, float b) {
        return !isEmpty() && left <= l && top <= t && right >= r && bottom >= b;
    }

    public boolean intersect(float l, float t, float r, float b) {
        if (!intersects(l, t, r, b)) return false;
        set(Math.max(left, l), Math.max(top, t), Math.min(right, r), Math.min(bottom, b));
        return true;
    }

    public void union(RectF other) { union(other.left, other.top, other.right, other.bottom); }
    public void union(float x, float y) { set(Math.min(left, x), Math.min(top, y), Math.max(right, x), Math.max(bottom, y)); }

    public void union(float l, float t, float r, float b) {
        if (l >= r || t >= b) return;
        if (isEmpty()) set(l, t, r, b);
        else set(Math.min(left, l), Math.min(top, t), Math.max(right, r), Math.max(bottom, b));
    }

    public void sort() { set(Math.min(left, right), Math.min(top, bottom), Math.max(left, right), Math.max(top, bottom)); }
    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel out, int flags) { out.writeParcelable(new RectF(this), flags); }
    public void readFromParcel(android.os.Parcel in) { set(in.<RectF>readParcelable(null)); }

    public boolean equals(Object other) {
        if (!(other instanceof RectF)) return false;
        RectF one = (RectF) other;
        return one.left == left && one.top == top && one.right == right && one.bottom == bottom;
    }

    public int hashCode() { return (int) (((left * 31 + top) * 31 + right) * 31 + bottom); }
    public String toString() { return "RectF(" + left + ", " + top + ", " + right + ", " + bottom + ")"; }
    public String toShortString() { return "[" + left + "," + top + "][" + right + "," + bottom + "]"; }
    public final float centerX() { return (left + right) / 2; }
    public final float centerY() { return (top + bottom) / 2; }
    public void round(Rect out) { out.set(Math.round(left), Math.round(top), Math.round(right), Math.round(bottom)); }
    public void roundOut(Rect out) { out.set((int) Math.floor(left), (int) Math.floor(top), (int) Math.ceil(right), (int) Math.ceil(bottom)); }
}
