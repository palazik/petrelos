// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;

public abstract class Shape implements Cloneable {
    private float width, height;

    public final float getWidth() { return width; }
    public final float getHeight() { return height; }
    public abstract void draw(Canvas canvas, Paint paint);

    public final void resize(float width, float height) {
        width = Math.max(0, width);
        height = Math.max(0, height);
        if (this.width == width && this.height == height) return;
        this.width = width;
        this.height = height;
        onResize(width, height);
    }

    public boolean hasAlpha() { return true; }
    protected void onResize(float width, float height) {}
    public void getOutline(Outline outline) {}
    public Shape clone() throws CloneNotSupportedException { return (Shape) super.clone(); }

    public boolean equals(Object other) {
        return this == other || other != null && getClass() == other.getClass() && ((Shape) other).width == width && ((Shape) other).height == height;
    }

    public int hashCode() { return Float.hashCode(width) * 31 + Float.hashCode(height); }
}
