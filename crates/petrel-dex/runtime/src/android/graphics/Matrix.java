// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** Three rows of three numbers, by which points are moved. */
public class Matrix {
    public static final int MSCALE_X = 0, MSKEW_X = 1, MTRANS_X = 2, MSKEW_Y = 3, MSCALE_Y = 4, MTRANS_Y = 5,
        MPERSP_0 = 6, MPERSP_1 = 7, MPERSP_2 = 8;

    public enum ScaleToFit { FILL, START, CENTER, END }

    /** Not for apps: what the machine gets. */
    public final float[] petrel = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    public Matrix() {}

    public Matrix(Matrix other) {
        set(other);
    }

    public void reset() { put(1, 0, 0, 0, 1, 0); }

    public void set(Matrix other) {
        if (other == null) reset();
        else System.arraycopy(other.petrel, 0, petrel, 0, 9);
    }

    private void put(float a, float b, float c, float d, float e, float f) {
        float[] m = petrel;
        m[0] = a;
        m[1] = b;
        m[2] = c;
        m[3] = d;
        m[4] = e;
        m[5] = f;
        m[6] = m[7] = 0;
        m[8] = 1;
    }

    public void getValues(float[] out) { System.arraycopy(petrel, 0, out, 0, 9); }
    public void setValues(float[] in) { System.arraycopy(in, 0, petrel, 0, 9); }

    public boolean isIdentity() {
        float[] m = petrel;
        return m[0] == 1 && m[1] == 0 && m[2] == 0 && m[3] == 0 && m[4] == 1 && m[5] == 0;
    }

    public boolean isAffine() { return true; }
    public boolean rectStaysRect() { return petrel[1] == 0 && petrel[3] == 0 || petrel[0] == 0 && petrel[4] == 0; }

    public void setTranslate(float x, float y) { put(1, 0, x, 0, 1, y); }
    public void setScale(float x, float y) { put(x, 0, 0, 0, y, 0); }
    public void setScale(float x, float y, float px, float py) { put(x, 0, px - x * px, 0, y, py - y * py); }
    public void setRotate(float degrees) { setRotate(degrees, 0, 0); }
    public void setSkew(float x, float y) { put(1, x, 0, y, 1, 0); }
    public void setSkew(float x, float y, float px, float py) { put(1, x, -x * py, y, 1, -y * px); }

    public void setRotate(float degrees, float px, float py) {
        double angle = Math.toRadians(degrees);
        boolean straight = degrees % 90 == 0;
        float s = (float) Math.sin(angle), c = (float) Math.cos(angle);
        if (straight) {
            s = Math.round(s);
            c = Math.round(c);
        }
        setSinCos(s, c, px, py);
    }

    public void setSinCos(float s, float c) { setSinCos(s, c, 0, 0); }
    public void setSinCos(float s, float c, float px, float py) { put(c, -s, px - c * px + s * py, s, c, py - s * px - c * py); }

    /** First what `b` does, then what `a` does. */
    public boolean setConcat(Matrix a, Matrix b) {
        float[] m = a.petrel, n = b.petrel;
        put(m[0] * n[0] + m[1] * n[3], m[0] * n[1] + m[1] * n[4], m[0] * n[2] + m[1] * n[5] + m[2],
            m[3] * n[0] + m[4] * n[3], m[3] * n[1] + m[4] * n[4], m[3] * n[2] + m[4] * n[5] + m[5]);
        return true;
    }

    private Matrix made(int kind, float a, float b, float px, float py) {
        Matrix out = new Matrix();
        if (kind == 0) out.setTranslate(a, b);
        if (kind == 1) out.setScale(a, b, px, py);
        if (kind == 2) out.setRotate(a, px, py);
        if (kind == 3) out.setSkew(a, b, px, py);
        return out;
    }

    public boolean preConcat(Matrix other) { return setConcat(this, other); }
    public boolean postConcat(Matrix other) { return setConcat(other, this); }
    public boolean preTranslate(float x, float y) { return preConcat(made(0, x, y, 0, 0)); }
    public boolean preScale(float x, float y) { return preConcat(made(1, x, y, 0, 0)); }
    public boolean preScale(float x, float y, float px, float py) { return preConcat(made(1, x, y, px, py)); }
    public boolean preRotate(float degrees) { return preConcat(made(2, degrees, 0, 0, 0)); }
    public boolean preRotate(float degrees, float px, float py) { return preConcat(made(2, degrees, 0, px, py)); }
    public boolean preSkew(float x, float y) { return preConcat(made(3, x, y, 0, 0)); }
    public boolean preSkew(float x, float y, float px, float py) { return preConcat(made(3, x, y, px, py)); }
    public boolean postTranslate(float x, float y) { return postConcat(made(0, x, y, 0, 0)); }
    public boolean postScale(float x, float y) { return postConcat(made(1, x, y, 0, 0)); }
    public boolean postScale(float x, float y, float px, float py) { return postConcat(made(1, x, y, px, py)); }
    public boolean postRotate(float degrees) { return postConcat(made(2, degrees, 0, 0, 0)); }
    public boolean postRotate(float degrees, float px, float py) { return postConcat(made(2, degrees, 0, px, py)); }
    public boolean postSkew(float x, float y) { return postConcat(made(3, x, y, 0, 0)); }
    public boolean postSkew(float x, float y, float px, float py) { return postConcat(made(3, x, y, px, py)); }

    public boolean setRectToRect(RectF from, RectF to, ScaleToFit fit) {
        if (from.isEmpty()) {
            reset();
            return false;
        }
        float x = to.width() / from.width(), y = to.height() / from.height(), dx = 0, dy = 0;
        if (fit != ScaleToFit.FILL) {
            float least = Math.min(x, y), part = fit == ScaleToFit.START ? 0 : fit == ScaleToFit.END ? 1 : 0.5f;
            dx = (to.width() - from.width() * least) * part;
            dy = (to.height() - from.height() * least) * part;
            x = y = least;
        }
        put(x, 0, to.left + dx - from.left * x, 0, y, to.top + dy - from.top * y);
        return true;
    }

    /** Up to three points. With four it would need perspective. */
    public boolean setPolyToPoly(float[] from, int start, float[] to, int toStart, int count) {
        if (count > 3) throw new petrel.Missing("Matrix.setPolyToPoly with four points");
        Matrix a = corner(from, start, count), b = corner(to, toStart, count);
        if (!a.invert(a)) return false;
        return setConcat(b, a);
    }

    private static Matrix corner(float[] p, int at, int count) {
        Matrix out = new Matrix();
        if (count == 0) return out;
        float x = p[at], y = p[at + 1];
        float ax = count > 1 ? p[at + 2] - x : 1, ay = count > 1 ? p[at + 3] - y : 0;
        float bx = count > 2 ? p[at + 4] - x : -ay, by = count > 2 ? p[at + 5] - y : ax;
        out.put(ax, bx, x, ay, by, y);
        return out;
    }

    public boolean invert(Matrix out) {
        float[] m = petrel;
        double det = (double) m[0] * m[4] - (double) m[1] * m[3];
        if (Math.abs(det) < 1e-12) return false;
        if (out == null) return true;
        float a = (float) (m[4] / det), b = (float) (-m[1] / det), d = (float) (-m[3] / det), e = (float) (m[0] / det);
        float x = m[2], y = m[5];
        out.put(a, b, -(a * x + b * y), d, e, -(d * x + e * y));
        return true;
    }

    public void mapPoints(float[] points) { mapPoints(points, 0, points, 0, points.length / 2); }
    public void mapPoints(float[] out, float[] in) { mapPoints(out, 0, in, 0, in.length / 2); }

    public void mapPoints(float[] out, int to, float[] in, int from, int count) {
        float[] m = petrel;
        for (int i = 0; i < count; i++) {
            float x = in[from + 2 * i], y = in[from + 2 * i + 1];
            out[to + 2 * i] = m[0] * x + m[1] * y + m[2];
            out[to + 2 * i + 1] = m[3] * x + m[4] * y + m[5];
        }
    }

    public void mapVectors(float[] v) { mapVectors(v, v); }

    public void mapVectors(float[] out, float[] in) {
        float[] m = petrel;
        for (int i = 0; i + 1 < in.length; i += 2) {
            float x = in[i], y = in[i + 1];
            out[i] = m[0] * x + m[1] * y;
            out[i + 1] = m[3] * x + m[4] * y;
        }
    }

    public boolean mapRect(RectF r) { return mapRect(r, r); }

    public boolean mapRect(RectF out, RectF in) {
        float[] p = {in.left, in.top, in.right, in.top, in.right, in.bottom, in.left, in.bottom};
        mapPoints(p);
        out.set(Math.min(Math.min(p[0], p[2]), Math.min(p[4], p[6])), Math.min(Math.min(p[1], p[3]), Math.min(p[5], p[7])),
            Math.max(Math.max(p[0], p[2]), Math.max(p[4], p[6])), Math.max(Math.max(p[1], p[3]), Math.max(p[5], p[7])));
        return rectStaysRect();
    }

    public float mapRadius(float radius) {
        float[] m = petrel;
        return radius * (float) Math.sqrt(Math.abs(m[0] * m[4] - m[1] * m[3]));
    }

    public boolean equals(Object other) { return other instanceof Matrix && java.util.Arrays.equals(((Matrix) other).petrel, petrel); }
    public int hashCode() { return java.util.Arrays.hashCode(petrel); }
    public String toString() { return "Matrix{" + toShortString() + "}"; }

    public String toShortString() {
        float[] m = petrel;
        return "[" + m[0] + ", " + m[1] + ", " + m[2] + "][" + m[3] + ", " + m[4] + ", " + m[5] + "][" + m[6] + ", " + m[7] + ", " + m[8] + "]";
    }
}
