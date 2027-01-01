// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.Arrays;

/** A box with round corners, and maybe with another one cut out of it. */
public class RoundRectShape extends RectShape {
    private final float[] outer, inner;
    private final RectF inset;
    private Path path = new Path();

    public RoundRectShape(float[] outerRadii, RectF inset, float[] innerRadii) {
        if (outerRadii != null && outerRadii.length < 8) throw new ArrayIndexOutOfBoundsException("outer radii must have >= 8 values");
        if (innerRadii != null && innerRadii.length < 8) throw new ArrayIndexOutOfBoundsException("inner radii must have >= 8 values");
        outer = outerRadii;
        this.inset = inset;
        inner = innerRadii;
    }

    public void draw(Canvas canvas, Paint paint) { canvas.drawPath(path, paint); }

    public void getOutline(Outline out) {
        if (inset != null) return;
        RectF box = rect();
        boolean same = true;
        if (outer != null) for (int i = 1; i < 8; i++) same &= outer[i] == outer[0];
        if (same) out.setRoundRect((int) Math.ceil(box.left), (int) Math.ceil(box.top), (int) Math.floor(box.right), (int) Math.floor(box.bottom), outer == null ? 0 : outer[0]);
        else out.setConvexPath(path);
    }

    protected void onResize(float width, float height) {
        super.onResize(width, height);
        path.reset();
        if (outer != null) path.addRoundRect(rect(), outer, Path.Direction.CW);
        else path.addRect(rect(), Path.Direction.CW);
        if (inset == null) return;
        RectF hole = new RectF(inset.left, inset.top, width - inset.right, height - inset.bottom);
        if (hole.isEmpty()) return;
        if (inner != null) path.addRoundRect(hole, inner, Path.Direction.CCW);
        else path.addRect(hole, Path.Direction.CCW);
    }

    public RoundRectShape clone() throws CloneNotSupportedException {
        RoundRectShape out = (RoundRectShape) super.clone();
        out.path = new Path(path);
        return out;
    }

    public boolean equals(Object other) {
        if (!super.equals(other)) return false;
        RoundRectShape o = (RoundRectShape) other;
        return Arrays.equals(outer, o.outer) && Arrays.equals(inner, o.inner) && java.util.Objects.equals(inset, o.inset);
    }

    public int hashCode() { return super.hashCode() * 31 + Arrays.hashCode(outer); }
}
