// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.util.AttributeSet;
import android.view.InflateException;

/** Reads the value off a line from 0, 0 to 1, 1. */
public class PathInterpolator extends BaseInterpolator {
    private static final int POINTS = 128;
    private float[] xs, ys;

    public PathInterpolator(Path path) {
        read(path);
    }

    public PathInterpolator(float x, float y) {
        Path path = new Path();
        path.quadTo(x, y, 1, 1);
        read(path);
    }

    public PathInterpolator(float x, float y, float x2, float y2) {
        curve(x, y, x2, y2);
    }

    public PathInterpolator(Context context, AttributeSet set) {
        String text = Paces.text(context, set, android.R.attr.pathData);
        if (text != null) {
            read(Path.petrelParse(text));
            return;
        }
        float[] p = Paces.read(context, set, Float.NaN, android.R.attr.controlX1, android.R.attr.controlY1, android.R.attr.controlX2, android.R.attr.controlY2);
        if (p[0] != p[0]) throw new InflateException("pathInterpolator requires the controlX1 attribute");
        if (p[1] != p[1]) throw new InflateException("pathInterpolator requires the controlY1 attribute");
        if (p[2] == p[2] && p[3] == p[3]) {
            curve(p[0], p[1], p[2], p[3]);
        } else {
            Path path = new Path();
            path.quadTo(p[0], p[1], 1, 1);
            read(path);
        }
    }

    private void curve(float x, float y, float x2, float y2) {
        xs = new float[POINTS + 1];
        ys = new float[POINTS + 1];
        for (int i = 0; i <= POINTS; i++) {
            float t = (float) i / POINTS, u = 1 - t, a = 3 * u * u * t, b = 3 * u * t * t, c = t * t * t;
            xs[i] = a * x + b * x2 + c;
            ys[i] = a * y + b * y2 + c;
        }
        check();
    }

    private void read(Path path) {
        PathMeasure measure = new PathMeasure(path, false);
        float all = measure.getLength();
        xs = new float[POINTS + 1];
        ys = new float[POINTS + 1];
        float[] point = new float[2];
        for (int i = 0; i <= POINTS; i++) {
            measure.getPosTan(all * i / POINTS, point, null);
            xs[i] = point[0];
            ys[i] = point[1];
        }
        if (Math.abs(xs[0]) > 0.001f || Math.abs(ys[0]) > 0.001f || Math.abs(xs[POINTS] - 1) > 0.001f || Math.abs(ys[POINTS] - 1) > 0.001f) {
            throw new IllegalArgumentException("The Path must start at (0,0) and end at (1,1)");
        }
        check();
    }

    private void check() {
        for (int i = 1; i <= POINTS; i++) if (xs[i] < xs[i - 1] - 0.0001f) throw new IllegalArgumentException("The Path cannot loop back on itself.");
    }

    public float getInterpolation(float t) {
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        int low = 0, high = POINTS;
        while (high - low > 1) {
            int middle = (low + high) / 2;
            if (t < xs[middle]) high = middle;
            else low = middle;
        }
        float wide = xs[high] - xs[low];
        return wide == 0 ? ys[low] : ys[low] + (t - xs[low]) / wide * (ys[high] - ys[low]);
    }
}
