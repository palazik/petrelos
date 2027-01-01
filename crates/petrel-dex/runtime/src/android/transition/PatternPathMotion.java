// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.util.AttributeSet;

/** Along any path, turned and sized so that it fits between the points. */
public class PatternPathMotion extends PathMotion {
    private static final int[] LOOK = {android.R.attr.patternPathData};

    private Path given;
    /** From (0, 0) to (1, 0). */
    private final Path plain = new Path();

    public PatternPathMotion() {
        Path line = new Path();
        line.lineTo(1, 0);
        setPatternPath(line);
    }

    public PatternPathMotion(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        String data = a.getString(0);
        a.recycle();
        if (data == null) throw new RuntimeException("pathData must be supplied for patternPathMotion");
        setPatternPath(petrel.PathData.parse(data).path());
    }

    public PatternPathMotion(Path pattern) {
        setPatternPath(pattern);
    }

    public Path getPatternPath() { return given; }

    private static void fit(Matrix out, float x, float y, float turn, float size) {
        out.setScale(size, size);
        out.postRotate(turn);
        out.postTranslate(x, y);
    }

    public void setPatternPath(Path pattern) {
        PathMeasure measure = new PathMeasure(pattern, false);
        float[] a = new float[2], b = new float[2];
        measure.getPosTan(0, a, null);
        do measure.getPosTan(measure.getLength(), b, null);
        while (measure.nextContour());
        if (a[0] == b[0] && a[1] == b[1]) throw new IllegalArgumentException("pattern must not end at the starting point");
        Matrix there = new Matrix(), back = new Matrix();
        fit(there, a[0], a[1], (float) Math.toDegrees(Math.atan2(b[1] - a[1], b[0] - a[0])), (float) Math.hypot(b[0] - a[0], b[1] - a[1]));
        there.invert(back);
        pattern.transform(back, plain);
        given = pattern;
    }

    public Path getPath(float startX, float startY, float endX, float endY) {
        Matrix matrix = new Matrix();
        fit(matrix, startX, startY, (float) Math.toDegrees(Math.atan2(endY - startY, endX - startX)), (float) Math.hypot(endX - startX, endY - startY));
        Path out = new Path();
        plain.transform(matrix, out);
        return out;
    }
}
