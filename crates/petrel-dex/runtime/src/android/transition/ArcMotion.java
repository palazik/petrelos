// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Path;
import android.util.AttributeSet;

/** Along a piece of a circle: it leaves or arrives level with one of the two points. */
public class ArcMotion extends PathMotion {
    private static final int[] LOOK = {android.R.attr.minimumHorizontalAngle, android.R.attr.minimumVerticalAngle, android.R.attr.maximumAngle};

    private float leastAcross, leastDown, most = 70;

    public ArcMotion() {}

    public ArcMotion(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        setMinimumHorizontalAngle(a.getFloat(0, 0));
        setMinimumVerticalAngle(a.getFloat(1, 0));
        setMaximumAngle(a.getFloat(2, 70));
        a.recycle();
    }

    private static float check(float angle) {
        if (angle < 0 || angle > 90) throw new IllegalArgumentException("Arc must be between 0 and 90 degrees");
        return angle;
    }

    public void setMinimumHorizontalAngle(float angle) { leastAcross = check(angle); }
    public float getMinimumHorizontalAngle() { return leastAcross; }
    public void setMinimumVerticalAngle(float angle) { leastDown = check(angle); }
    public float getMinimumVerticalAngle() { return leastDown; }
    public void setMaximumAngle(float angle) { most = check(angle); }
    public float getMaximumAngle() { return most; }

    public Path getPath(float startX, float startY, float endX, float endY) {
        Path out = new Path();
        out.moveTo(startX, startY);
        float dx = endX - startX, dy = endY - startY;
        double length = Math.hypot(dx, dy);
        if (length == 0) {
            out.lineTo(endX, endY);
            return out;
        }
        boolean steep = Math.abs(dx) < Math.abs(dy);
        // The line between the points is a chord, and it stands at half the angle of the arc to where the circle is level.
        double lean = Math.toDegrees(steep ? Math.atan(Math.abs(dx / dy)) : Math.atan(Math.abs(dy / dx))) * 2;
        double angle = Math.toRadians(Math.min(Math.max(lean, steep ? leastDown : leastAcross), Math.max(most, 0)));
        if (angle < 0.001) {
            out.lineTo(endX, endY);
            return out;
        }
        // Always bent upwards, as if thrown; straight up or down it is bent to the side of the end.
        double side = steep ? (dy > 0) == (dx >= 0) ? 1 : -1 : dx > 0 ? 1 : -1;
        if (steep && dy < 0) side = dx >= 0 ? -1 : 1;
        double nx = dy / length * side, ny = -dx / length * side, tx = dx / length, ty = dy / length;
        double radius = length / 2 / Math.sin(angle / 2), arm = 4.0 / 3 * Math.tan(angle / 4) * radius, cos = Math.cos(angle / 2) * arm, sin = Math.sin(angle / 2) * arm;
        out.cubicTo((float) (startX + tx * cos + nx * sin), (float) (startY + ty * cos + ny * sin), (float) (endX - tx * cos + nx * sin), (float) (endY - ty * cos + ny * sin), endX, endY);
        return out;
    }
}
