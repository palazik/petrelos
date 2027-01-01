// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import petrel.Draw;
import petrel.Peer;

public class Path {
    public enum FillType { WINDING, EVEN_ODD, INVERSE_WINDING, INVERSE_EVEN_ODD }
    public enum Direction { CW, CCW }
    public enum Op { DIFFERENCE, INTERSECT, UNION, XOR, REVERSE_DIFFERENCE }

    /** Not for apps: what the machine gets. */
    public Peer petrel;
    private FillType fill = FillType.WINDING;

    public Path() {
        petrel = Draw.newPath();
    }

    public Path(Path other) {
        petrel = Draw.copyPath(other.petrel);
        fill = other.fill;
    }

    void take(Peer peer) {
        petrel = peer;
        setFillType(fill);
    }

    public static Path petrelParse(String data) {
        Path out = new Path();
        out.petrel = Draw.parsePath(data);
        return out;
    }

    public void reset() {
        petrel = Draw.newPath();
        fill = FillType.WINDING;
    }

    public void rewind() { take(Draw.newPath()); }
    public void incReserve(int count) {}

    public void set(Path other) {
        if (other == this) return;
        petrel = Draw.copyPath(other.petrel);
        fill = other.fill;
    }

    public FillType getFillType() { return fill; }
    public boolean isInverseFillType() { return fill.ordinal() > 1; }
    public void toggleInverseFillType() { setFillType(FillType.values()[fill.ordinal() ^ 2]); }

    public void setFillType(FillType fill) {
        this.fill = fill;
        Draw.evenPath(petrel, (fill.ordinal() & 1) != 0);
    }

    public boolean isEmpty() { return Draw.countPath(petrel) == 0; }

    /** One closed line that always turns the same way. */
    public boolean isConvex() {
        int[] flat = Draw.flatPath(petrel);
        if (flat.length == 0) return true;
        int n = flat[0], way = 0;
        if (2 + 2 * n < flat.length) return false;
        float turned = 0;
        for (int i = 0; i < n; i++) {
            float ax = point(flat, i, 0), ay = point(flat, i, 1), bx = point(flat, (i + 1) % n, 0), by = point(flat, (i + 1) % n, 1);
            float cx = point(flat, (i + 2) % n, 0), cy = point(flat, (i + 2) % n, 1);
            float cross = (bx - ax) * (cy - by) - (by - ay) * (cx - bx), dot = (bx - ax) * (cx - bx) + (by - ay) * (cy - by);
            turned += Math.atan2(cross, dot);
            if (Math.abs(cross) < 1e-3f) continue;
            int now = cross > 0 ? 1 : -1;
            if (way != 0 && now != way) return false;
            way = now;
        }
        return Math.abs(turned) < 7;
    }

    private static float point(int[] flat, int i, int side) { return Float.intBitsToFloat(flat[2 + 2 * i + side]); }

    public boolean isRect(RectF out) {
        int[] flat = Draw.flatPath(petrel);
        if (flat.length == 0) return false;
        int n = flat[0];
        if (2 + 2 * n < flat.length || n < 4 || n > 5 || n == 5 && (point(flat, 0, 0) != point(flat, 4, 0) || point(flat, 0, 1) != point(flat, 4, 1))) return false;
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4, side = i % 2;
            boolean flatX = point(flat, i, 0) == point(flat, next, 0), flatY = point(flat, i, 1) == point(flat, next, 1);
            if (flatX == flatY || flatX != (point(flat, 0, 0) == point(flat, 1, 0) ? side == 0 : side == 1)) return false;
        }
        if (out != null) computeBounds(out, true);
        return true;
    }

    public void computeBounds(RectF out, boolean exact) {
        float[] box = new float[4];
        Draw.boundsPath(petrel, box);
        out.set(box[0], box[1], box[2], box[3]);
    }

    private float[] last() {
        float[] out = new float[2];
        Draw.lastPath(petrel, out);
        return out;
    }

    private void begin() { if (isEmpty()) moveTo(0, 0); }
    public void moveTo(float x, float y) { Draw.addPath(petrel, 0, x, y, 0, 0, 0, 0); }
    public void close() { Draw.addPath(petrel, 4, 0, 0, 0, 0, 0, 0); }

    public void lineTo(float x, float y) {
        begin();
        Draw.addPath(petrel, 1, x, y, 0, 0, 0, 0);
    }

    public void quadTo(float x, float y, float x2, float y2) {
        begin();
        Draw.addPath(petrel, 2, x, y, x2, y2, 0, 0);
    }

    public void cubicTo(float x, float y, float x2, float y2, float x3, float y3) {
        begin();
        Draw.addPath(petrel, 3, x, y, x2, y2, x3, y3);
    }

    public void rMoveTo(float x, float y) {
        float[] p = last();
        moveTo(p[0] + x, p[1] + y);
    }

    public void rLineTo(float x, float y) {
        float[] p = last();
        lineTo(p[0] + x, p[1] + y);
    }

    public void rQuadTo(float x, float y, float x2, float y2) {
        float[] p = last();
        quadTo(p[0] + x, p[1] + y, p[0] + x2, p[1] + y2);
    }

    public void rCubicTo(float x, float y, float x2, float y2, float x3, float y3) {
        float[] p = last();
        cubicTo(p[0] + x, p[1] + y, p[0] + x2, p[1] + y2, p[0] + x3, p[1] + y3);
    }

    public void arcTo(RectF box, float start, float sweep) { arcTo(box, start, sweep, false); }
    public void arcTo(RectF box, float start, float sweep, boolean move) { arcTo(box.left, box.top, box.right, box.bottom, start, sweep, move); }
    public void arcTo(float l, float t, float r, float b, float start, float sweep, boolean move) { Draw.addArc(petrel, l, t, r, b, start, sweep, !move && !isEmpty()); }
    public void addArc(RectF box, float start, float sweep) { addArc(box.left, box.top, box.right, box.bottom, start, sweep); }
    public void addArc(float l, float t, float r, float b, float start, float sweep) { Draw.addArc(petrel, l, t, r, b, start, sweep, false); }

    public void addRect(RectF box, Direction way) { addRect(box.left, box.top, box.right, box.bottom, way); }
    public void addRect(float l, float t, float r, float b, Direction way) { Draw.addBox(petrel, l, t, r, b, new float[8], way == Direction.CCW); }
    public void addOval(RectF box, Direction way) { addOval(box.left, box.top, box.right, box.bottom, way); }
    public void addCircle(float x, float y, float radius, Direction way) { addOval(x - radius, y - radius, x + radius, y + radius, way); }

    public void addOval(float l, float t, float r, float b, Direction way) {
        Draw.addArc(petrel, l, t, r, b, 0, way == Direction.CCW ? -360 : 360, false);
        close();
    }

    public void addRoundRect(RectF box, float rx, float ry, Direction way) { addRoundRect(box.left, box.top, box.right, box.bottom, rx, ry, way); }
    public void addRoundRect(RectF box, float[] radii, Direction way) { addRoundRect(box.left, box.top, box.right, box.bottom, radii, way); }
    public void addRoundRect(float l, float t, float r, float b, float[] radii, Direction way) { Draw.addBox(petrel, l, t, r, b, radii, way == Direction.CCW); }

    public void addRoundRect(float l, float t, float r, float b, float rx, float ry, Direction way) {
        addRoundRect(l, t, r, b, new float[] {rx, ry, rx, ry, rx, ry, rx, ry}, way);
    }

    public void addPath(Path other) { addPath(other, new Matrix()); }
    public void addPath(Path other, Matrix matrix) { Draw.joinPath(petrel, other.petrel, matrix.petrel); }

    public void addPath(Path other, float x, float y) {
        Matrix matrix = new Matrix();
        matrix.setTranslate(x, y);
        addPath(other, matrix);
    }

    public void offset(float x, float y) { offset(x, y, null); }

    public void offset(float x, float y, Path out) {
        Matrix matrix = new Matrix();
        matrix.setTranslate(x, y);
        transform(matrix, out);
    }

    public void transform(Matrix matrix) { transform(matrix, null); }

    public void transform(Matrix matrix, Path out) {
        if (out != null && out != this) out.set(this);
        Draw.movePath((out == null ? this : out).petrel, matrix.petrel);
    }

    public void setLastPoint(float x, float y) { lineTo(x, y); }
    public boolean op(Path other, Op op) { return op(this, other, op); }

    /** Only what needs no cutting: one after the other, with holes where they overlap. */
    public boolean op(Path a, Path b, Op op) {
        if (op != Op.UNION && op != Op.XOR) return false;
        Path out = new Path(a);
        out.addPath(b);
        if (op == Op.XOR) out.setFillType(FillType.EVEN_ODD);
        set(out);
        return true;
    }

    /** Points on the path, each with the part of its length up to there. */
    public float[] approximate(float error) {
        PathMeasure measure = new PathMeasure(this, false);
        float length = measure.getLength();
        int count = Math.max(1, Math.min(100, (int) length));
        float[] out = new float[(count + 1) * 3], place = new float[2];
        for (int i = 0; i <= count; i++) {
            measure.getPosTan(length * i / count, place, null);
            out[3 * i] = (float) i / count;
            out[3 * i + 1] = place[0];
            out[3 * i + 2] = place[1];
        }
        return out;
    }
}
