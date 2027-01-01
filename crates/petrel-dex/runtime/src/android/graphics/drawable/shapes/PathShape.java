// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

public class PathShape extends Shape {
    private final Path path;
    private final float wide, high;
    private float x = 1, y = 1;

    public PathShape(Path path, float stdWidth, float stdHeight) {
        this.path = path;
        wide = stdWidth;
        high = stdHeight;
    }

    public void draw(Canvas canvas, Paint paint) {
        canvas.save();
        canvas.scale(x, y);
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    protected void onResize(float width, float height) {
        x = width / wide;
        y = height / high;
    }

    public PathShape clone() throws CloneNotSupportedException { return (PathShape) super.clone(); }
    public boolean equals(Object other) { return super.equals(other) && ((PathShape) other).path.equals(path); }
    public int hashCode() { return super.hashCode() * 31 + path.hashCode(); }
}
