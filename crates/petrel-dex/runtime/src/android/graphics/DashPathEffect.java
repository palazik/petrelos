// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class DashPathEffect extends PathEffect {
    /** More parts than that are not made: nobody would see them. */
    private static final int MOST = 2000;
    private final float[] parts;
    private final float start;

    public DashPathEffect(float[] parts, float start) {
        if (parts.length < 2) throw new ArrayIndexOutOfBoundsException("intervals array must contain at least 2 values");
        this.parts = parts.clone();
        this.start = start;
    }

    Path change(Path path) {
        float sum = 0;
        for (float part : parts) sum += Math.max(0, part);
        if (sum <= 0) return path;
        Path out = new Path();
        PathMeasure measure = new PathMeasure(path, false);
        int count = 0;
        do {
            float at = -((start % sum + sum) % sum);
            for (int i = 0; at < measure.getLength() && count < MOST; i = (i + 1) % parts.length, count++) {
                float end = at + Math.max(0, parts[i]);
                if (i % 2 == 0 && end > 0) measure.getSegment(Math.max(0, at), end, out, true);
                at = end;
            }
        } while (measure.nextContour());
        return out;
    }
}
