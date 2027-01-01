// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;

public class ArcShape extends RectShape {
    private final float start, sweep;

    public ArcShape(float startAngle, float sweepAngle) {
        start = startAngle;
        sweep = sweepAngle;
    }

    public final float getStartAngle() { return start; }
    public final float getSweepAngle() { return sweep; }
    public void draw(Canvas canvas, Paint paint) { canvas.drawArc(rect(), start, sweep, true, paint); }
    public void getOutline(Outline outline) {}
    public ArcShape clone() throws CloneNotSupportedException { return (ArcShape) super.clone(); }
    public boolean equals(Object other) { return super.equals(other) && ((ArcShape) other).start == start && ((ArcShape) other).sweep == sweep; }
    public int hashCode() { return (super.hashCode() * 31 + Float.hashCode(start)) * 31 + Float.hashCode(sweep); }
}
