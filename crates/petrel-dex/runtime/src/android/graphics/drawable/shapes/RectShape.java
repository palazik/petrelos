// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;

public class RectShape extends Shape {
    private RectF box = new RectF();

    public void draw(Canvas canvas, Paint paint) { canvas.drawRect(box, paint); }
    public void getOutline(Outline out) { out.setRect((int) Math.ceil(box.left), (int) Math.ceil(box.top), (int) Math.floor(box.right), (int) Math.floor(box.bottom)); }
    protected void onResize(float width, float height) { box.set(0, 0, width, height); }
    protected final RectF rect() { return box; }

    public RectShape clone() throws CloneNotSupportedException {
        RectShape out = (RectShape) super.clone();
        out.box = new RectF(box);
        return out;
    }

    public boolean equals(Object other) { return super.equals(other); }
    public int hashCode() { return super.hashCode(); }
}
