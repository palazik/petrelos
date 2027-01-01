// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

/** Goes from one colour to another one as light does, and not as the numbers do. */
public class ArgbEvaluator implements TypeEvaluator {
    private static final ArgbEvaluator ONE = new ArgbEvaluator();

    public static ArgbEvaluator getInstance() { return ONE; }

    public Object evaluate(float part, Object from, Object to) { return mix(part, (Integer) from, (Integer) to); }

    static int mix(float part, int from, int to) {
        if (from == to) return from;
        float alpha = (from >>> 24) + part * ((to >>> 24) - (from >>> 24));
        return Math.round(alpha) << 24 | one(part, from >> 16 & 255, to >> 16 & 255) << 16 | one(part, from >> 8 & 255, to >> 8 & 255) << 8
            | one(part, from & 255, to & 255);
    }

    private static int one(float part, int from, int to) {
        if (from == to) return from;
        double a = Math.pow(from / 255.0, 2.2), b = Math.pow(to / 255.0, 2.2);
        return (int) Math.round(Math.pow(Math.max(0, a + part * (b - a)), 1 / 2.2) * 255) & 255;
    }
}
