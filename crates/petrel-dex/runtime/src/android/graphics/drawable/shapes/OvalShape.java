// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;

public class OvalShape extends RectShape {
    public void draw(Canvas canvas, Paint paint) { canvas.drawOval(rect(), paint); }

    public void getOutline(Outline out) {
        RectF box = rect();
        out.setOval((int) Math.ceil(box.left), (int) Math.ceil(box.top), (int) Math.floor(box.right), (int) Math.floor(box.bottom));
    }

    public OvalShape clone() throws CloneNotSupportedException { return (OvalShape) super.clone(); }
}
