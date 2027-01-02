// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** Colours that depend on the place. */
public class Shader {
    public enum TileMode { CLAMP, REPEAT, MIRROR, DECAL }

    private Matrix local;
    private int[] spec;

    final int[] spec() {
        if (spec == null) {
            spec = make();
            put();
        }
        return spec;
    }

    private void put() {
        float[] m = (local == null ? new Matrix() : local).petrel;
        for (int i = 0; i < 6; i++) spec[3 + i] = Float.floatToRawIntBits(m[i]);
    }

    /** Kind, two tile modes, the matrix (6), the place (4), how many colours, the colours and where they are. */
    int[] make() { return build(0, TileMode.CLAMP, TileMode.CLAMP, 0, 0, 0, 0, new int[] {0, 0}, null); }

    petrel.Peer picture() { return null; }

    static int[] build(int kind, TileMode x, TileMode y, float a, float b, float c, float d, int[] colors, float[] places) {
        int n = colors.length;
        int[] out = new int[14 + 2 * n];
        out[0] = kind;
        out[1] = x.ordinal();
        out[2] = y.ordinal();
        float[] place = {a, b, c, d};
        for (int i = 0; i < 4; i++) out[9 + i] = Float.floatToRawIntBits(place[i]);
        out[13] = n;
        for (int i = 0; i < n; i++) {
            out[14 + i] = colors[i];
            out[14 + n + i] = Float.floatToRawIntBits(places != null ? places[i] : n == 1 ? 0 : i / (n - 1f));
        }
        return out;
    }

    public void setLocalMatrix(Matrix matrix) {
        local = matrix == null ? null : new Matrix(matrix);
        if (spec != null) {
            // A paint may hold the old one.
            spec = spec.clone();
            put();
        }
    }

    public boolean getLocalMatrix(Matrix out) {
        out.set(local);
        return local != null && !local.isIdentity();
    }

    static int[] ints(long[] colors) {
        int[] out = new int[colors.length];
        for (int i = 0; i < out.length; i++) out[i] = Color.toArgb(colors[i]);
        return out;
    }
}
