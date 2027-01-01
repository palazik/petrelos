// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** Four rows of five numbers that make new colours from old ones. */
public class ColorMatrix {
    private final float[] m = new float[20];

    public ColorMatrix() {
        reset();
    }

    public ColorMatrix(float[] values) {
        set(values);
    }

    public ColorMatrix(ColorMatrix other) {
        set(other);
    }

    public final float[] getArray() { return m; }
    public void set(ColorMatrix other) { set(other.m); }
    public void set(float[] values) { System.arraycopy(values, 0, m, 0, 20); }
    public void reset() { setScale(1, 1, 1, 1); }

    public void setScale(float r, float g, float b, float a) {
        java.util.Arrays.fill(m, 0);
        m[0] = r;
        m[6] = g;
        m[12] = b;
        m[18] = a;
    }

    public void setSaturation(float s) {
        reset();
        float[] gray = {0.213f * (1 - s), 0.715f * (1 - s), 0.072f * (1 - s)};
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i < 3; i++) m[row * 5 + i] = gray[i] + (i == row ? s : 0);
        }
    }

    public void setRotate(int axis, float degrees) {
        reset();
        float c = (float) Math.cos(Math.toRadians(degrees)), s = (float) Math.sin(Math.toRadians(degrees));
        int a = (axis + 1) % 3, b = (axis + 2) % 3;
        m[a * 6] = m[b * 6] = c;
        m[a * 5 + b] = s;
        m[b * 5 + a] = -s;
    }

    public void setRGB2YUV() {
        set(new float[] {0.299f, 0.587f, 0.114f, 0, 0, -0.16874f, -0.33126f, 0.5f, 0, 0, 0.5f, -0.41869f, -0.08131f, 0, 0, 0, 0, 0, 1, 0});
    }

    public void setYUV2RGB() {
        set(new float[] {1, 0, 1.402f, 0, 0, 1, -0.34414f, -0.71414f, 0, 0, 1, 1.772f, 0, 0, 0, 0, 0, 0, 1, 0});
    }

    public void setConcat(ColorMatrix a, ColorMatrix b) {
        float[] out = new float[20];
        for (int row = 0; row < 4; row++) {
            for (int i = 0; i < 5; i++) {
                float sum = i == 4 ? a.m[row * 5 + 4] : 0;
                for (int k = 0; k < 4; k++) sum += a.m[row * 5 + k] * b.m[k * 5 + i];
                out[row * 5 + i] = sum;
            }
        }
        set(out);
    }

    public void preConcat(ColorMatrix other) { setConcat(this, other); }
    public void postConcat(ColorMatrix other) { setConcat(other, this); }
}
