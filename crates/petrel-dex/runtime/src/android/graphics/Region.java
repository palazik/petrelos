// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** One box, or the inside of one path. */
public class Region implements android.os.Parcelable {
    public enum Op { DIFFERENCE, INTERSECT, UNION, XOR, REVERSE_DIFFERENCE, REPLACE }

    public static final Creator<Region> CREATOR = new Creator<Region>() {
        public Region createFromParcel(android.os.Parcel in) { return in.readParcelable(null); }
        public Region[] newArray(int size) { return new Region[size]; }
    };

    private final Rect box = new Rect();
    private int[] lines;

    public Region() {}

    public Region(Region other) {
        set(other);
    }

    public Region(Rect box) {
        set(box);
    }

    public Region(int left, int top, int right, int bottom) {
        set(left, top, right, bottom);
    }

    public void setEmpty() { set(0, 0, 0, 0); }
    public boolean set(Rect box) { return set(box.left, box.top, box.right, box.bottom); }

    public boolean set(Region other) {
        box.set(other.box);
        lines = other.lines;
        return !isEmpty();
    }

    public boolean set(int left, int top, int right, int bottom) {
        box.set(left, top, right, bottom);
        lines = null;
        return !isEmpty();
    }

    public boolean setPath(Path path, Region within) {
        RectF bounds = new RectF();
        path.computeBounds(bounds, true);
        bounds.roundOut(box);
        if (!box.intersect(within.box)) box.setEmpty();
        lines = petrel.Draw.flatPath(path.petrel);
        return !isEmpty();
    }

    public boolean isEmpty() { return box.isEmpty(); }
    public boolean isRect() { return lines == null && !isEmpty(); }
    public boolean isComplex() { return lines != null; }
    public Rect getBounds() { return new Rect(box); }
    public boolean getBounds(Rect out) { out.set(box); return !isEmpty(); }
    public boolean quickContains(int l, int t, int r, int b) { return lines == null && box.contains(l, t, r, b); }
    public boolean quickReject(int l, int t, int r, int b) { return !box.intersects(l, t, r, b); }
    public void translate(int x, int y) { if (lines != null) throw new petrel.Missing("Region.translate"); box.offset(x, y); }
    public boolean union(Rect r) { return op(r, Op.UNION); }
    public boolean op(Rect r, Op op) { return op(r.left, r.top, r.right, r.bottom, op); }
    public boolean op(Region other, Op op) { return op(other.box, op); }
    public boolean op(Region a, Region b, Op op) { set(a); return op(b, op); }

    public boolean op(int l, int t, int r, int b, Op op) {
        if (op == Op.REPLACE) return set(l, t, r, b);
        if (op == Op.INTERSECT && !box.intersect(l, t, r, b)) box.setEmpty();
        if (op == Op.UNION || op == Op.XOR) box.union(l, t, r, b);
        if (op == Op.DIFFERENCE && l <= box.left && t <= box.top && r >= box.right && b >= box.bottom) box.setEmpty();
        return !isEmpty();
    }

    /** Counts the lines to the left of a point. */
    public boolean contains(int x, int y) {
        if (!box.contains(x, y)) return false;
        if (lines == null) return true;
        boolean in = false;
        for (int at = 0; at < lines.length; at += 2 + 2 * lines[at]) {
            int n = lines[at];
            for (int i = 0, j = n - 1; i < n; j = i++) {
                float ax = Float.intBitsToFloat(lines[at + 2 + 2 * i]), ay = Float.intBitsToFloat(lines[at + 3 + 2 * i]);
                float bx = Float.intBitsToFloat(lines[at + 2 + 2 * j]), by = Float.intBitsToFloat(lines[at + 3 + 2 * j]);
                if (ay > y != by > y && x < (bx - ax) * (y - ay) / (by - ay) + ax) in = !in;
            }
        }
        return in;
    }

    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel out, int flags) { out.writeParcelable(this, flags); }
}
