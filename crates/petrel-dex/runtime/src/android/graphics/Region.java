// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import android.os.Parcel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Boxes that do not cover each other, in rows from above, and from the left within a row. */
public class Region implements android.os.Parcelable {
    public enum Op { DIFFERENCE, INTERSECT, UNION, XOR, REVERSE_DIFFERENCE, REPLACE }

    public static final Creator<Region> CREATOR = new Creator<Region>() {
        public Region createFromParcel(Parcel in) {
            Region out = new Region();
            int[] all = in.createIntArray();
            out.boxes = new Rect[all.length / 4];
            for (int i = 0; i < out.boxes.length; i++) out.boxes[i] = new Rect(all[4 * i], all[4 * i + 1], all[4 * i + 2], all[4 * i + 3]);
            return out;
        }

        public Region[] newArray(int size) { return new Region[size]; }
    };

    private static final Rect[] NONE = {};
    private static final int[] EMPTY = {};
    private Rect[] boxes = NONE;

    public Region() {}
    public Region(Region other) { set(other); }
    public Region(Rect box) { set(box); }
    public Region(int left, int top, int right, int bottom) { set(left, top, right, bottom); }

    public void setEmpty() { boxes = NONE; }
    public boolean set(Rect box) { return set(box.left, box.top, box.right, box.bottom); }

    public boolean set(Region other) {
        boxes = other.boxes;
        return !isEmpty();
    }

    public boolean set(int left, int top, int right, int bottom) {
        boxes = left < right && top < bottom ? new Rect[] {new Rect(left, top, right, bottom)} : NONE;
        return !isEmpty();
    }

    /** The lines of boxes in the rows that are at this height: left, right, left, right. */
    private int[] row(int y) {
        int count = 0, from = 0;
        while (from < boxes.length && boxes[from].bottom <= y) from++;
        while (from + count < boxes.length && boxes[from + count].top <= y) count++;
        if (count == 0) return EMPTY;
        int[] out = new int[2 * count];
        for (int i = 0; i < count; i++) {
            out[2 * i] = boxes[from + i].left;
            out[2 * i + 1] = boxes[from + i].right;
        }
        return out;
    }

    /** Both lists of borders as one, sorted. */
    private static int[] borders(int[] a, int[] b) {
        int[] out = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        Arrays.sort(out);
        return out;
    }

    private int[] heights() {
        int[] out = new int[2 * boxes.length];
        for (int i = 0; i < boxes.length; i++) {
            out[2 * i] = boxes[i].top;
            out[2 * i + 1] = boxes[i].bottom;
        }
        return out;
    }

    private static boolean keeps(boolean a, boolean b, Op op) {
        switch (op) {
            case DIFFERENCE: return a && !b;
            case INTERSECT: return a && b;
            case UNION: return a || b;
            case XOR: return a != b;
            case REVERSE_DIFFERENCE: return b && !a;
            default: return b;
        }
    }

    private static int[] joined(int[] a, int[] b, Op op) {
        int[] all = borders(a, b), out = new int[all.length + 2];
        int count = 0, i = 0, j = 0;
        boolean in = false;
        for (int at = 0; at < all.length; at++) {
            int x = all[at];
            while (i < a.length && a[i] <= x) i++;
            while (j < b.length && b[j] <= x) j++;
            boolean now = keeps(i % 2 == 1, j % 2 == 1, op);
            if (now != in) out[count++] = x;
            in = now;
        }
        return Arrays.copyOf(out, count);
    }

    /** Rows with the same boxes become one. */
    private static Rect[] built(ArrayList<int[]> rows, ArrayList<Integer> tops, int end) {
        ArrayList<Rect> out = new ArrayList<>();
        for (int i = 0; i < rows.size(); ) {
            int[] row = rows.get(i);
            int top = tops.get(i);
            while (++i < rows.size() && Arrays.equals(rows.get(i), row)) { }
            int bottom = i < rows.size() ? tops.get(i) : end;
            for (int k = 0; k < row.length; k += 2) out.add(new Rect(row[k], top, row[k + 1], bottom));
        }
        return out.toArray(NONE);
    }

    private boolean join(Region a, Region b, Op op) {
        int[] heights = borders(a.heights(), b.heights());
        ArrayList<int[]> rows = new ArrayList<>();
        ArrayList<Integer> tops = new ArrayList<>();
        for (int i = 0; i + 1 < heights.length; i++) {
            if (heights[i] == heights[i + 1]) continue;
            tops.add(heights[i]);
            rows.add(joined(a.row(heights[i]), b.row(heights[i]), op));
        }
        boxes = built(rows, tops, heights.length == 0 ? 0 : heights[heights.length - 1]);
        return !isEmpty();
    }

    /** The pixels whose middle is inside of a path. */
    public boolean setPath(Path path, Region within) {
        RectF bounds = new RectF();
        path.computeBounds(bounds, true);
        Rect box = new Rect();
        bounds.roundOut(box);
        if (!box.intersect(within.getBounds())) {
            setEmpty();
            return false;
        }
        int[] lines = petrel.Draw.flatPath(path.petrel);
        ArrayList<int[]> rows = new ArrayList<>();
        ArrayList<Integer> tops = new ArrayList<>();
        float[] found = new float[16];
        for (int y = box.top; y < box.bottom; y++) {
            float middle = y + 0.5f;
            int count = 0;
            for (int at = 0; at < lines.length; at += 2 + 2 * lines[at]) {
                int n = lines[at];
                for (int i = 0, j = n - 1; i < n; j = i++) {
                    float ax = Float.intBitsToFloat(lines[at + 2 + 2 * i]), ay = Float.intBitsToFloat(lines[at + 3 + 2 * i]);
                    float bx = Float.intBitsToFloat(lines[at + 2 + 2 * j]), by = Float.intBitsToFloat(lines[at + 3 + 2 * j]);
                    if (ay > middle == by > middle) continue;
                    if (count == found.length) found = Arrays.copyOf(found, 2 * count);
                    found[count++] = (bx - ax) * (middle - ay) / (by - ay) + ax;
                }
            }
            Arrays.sort(found, 0, count);
            int[] row = new int[count];
            int used = 0;
            for (int i = 0; i + 1 < count; i += 2) {
                int from = Math.max(box.left, Math.round(found[i])), to = Math.min(box.right, Math.round(found[i + 1]));
                if (from >= to) continue;
                if (used > 0 && row[used - 1] == from) used--;
                else row[used++] = from;
                row[used++] = to;
            }
            tops.add(y);
            rows.add(Arrays.copyOf(row, used));
        }
        boxes = built(rows, tops, box.bottom);
        return within.isRect() ? !isEmpty() : op(within, Op.INTERSECT);
    }

    public boolean isEmpty() { return boxes.length == 0; }
    public boolean isRect() { return boxes.length == 1; }
    public boolean isComplex() { return boxes.length > 1; }
    public List<Rect> petrelRects() { return Arrays.asList(boxes); }

    public Rect getBounds() {
        Rect out = new Rect();
        getBounds(out);
        return out;
    }

    public boolean getBounds(Rect out) {
        out.setEmpty();
        for (Rect box : boxes) out.union(box);
        return !isEmpty();
    }

    public Path getBoundaryPath() {
        Path out = new Path();
        getBoundaryPath(out);
        return out;
    }

    public boolean getBoundaryPath(Path out) {
        out.reset();
        for (Rect box : boxes) out.addRect(box.left, box.top, box.right, box.bottom, Path.Direction.CW);
        return !isEmpty();
    }

    public boolean contains(int x, int y) {
        for (Rect box : boxes) {
            if (box.contains(x, y)) return true;
        }
        return false;
    }

    public boolean quickContains(Rect r) { return quickContains(r.left, r.top, r.right, r.bottom); }
    public boolean quickContains(int l, int t, int r, int b) { return isRect() && boxes[0].contains(l, t, r, b); }
    public boolean quickReject(Rect r) { return quickReject(r.left, r.top, r.right, r.bottom); }
    public boolean quickReject(int l, int t, int r, int b) { return isEmpty() || !getBounds().intersects(l, t, r, b); }
    public boolean quickReject(Region other) { return other.isEmpty() || quickReject(other.getBounds()); }
    public void translate(int x, int y) { translate(x, y, null); }

    public void translate(int x, int y, Region out) {
        Rect[] moved = new Rect[boxes.length];
        for (int i = 0; i < moved.length; i++) {
            moved[i] = new Rect(boxes[i]);
            moved[i].offset(x, y);
        }
        (out == null ? this : out).boxes = moved;
    }

    public boolean union(Rect r) { return op(r, Op.UNION); }
    public boolean op(Rect r, Op op) { return op(r.left, r.top, r.right, r.bottom, op); }
    public boolean op(int l, int t, int r, int b, Op op) { return op(new Region(l, t, r, b), op); }
    public boolean op(Region other, Op op) { return join(this, other, op); }
    public boolean op(Rect a, Region b, Op op) { return join(new Region(a), b, op); }
    public boolean op(Region a, Region b, Op op) { return join(a, b, op); }
    public boolean equals(Object other) { return other instanceof Region && Arrays.equals(boxes, ((Region) other).boxes); }
    public int hashCode() { return Arrays.hashCode(boxes); }

    public String toString() {
        StringBuilder out = new StringBuilder("SkRegion(");
        for (Rect box : boxes) out.append('(').append(box.left).append(',').append(box.top).append(',').append(box.right).append(',').append(box.bottom).append(')');
        return out.append(')').toString();
    }

    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) {
        int[] all = new int[4 * boxes.length];
        for (int i = 0; i < boxes.length; i++) {
            all[4 * i] = boxes[i].left;
            all[4 * i + 1] = boxes[i].top;
            all[4 * i + 2] = boxes[i].right;
            all[4 * i + 3] = boxes[i].bottom;
        }
        out.writeIntArray(all);
    }
}
