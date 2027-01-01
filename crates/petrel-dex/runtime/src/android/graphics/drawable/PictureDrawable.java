// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Picture;
import android.graphics.PixelFormat;
import android.graphics.Rect;

public class PictureDrawable extends Drawable {
    private Picture picture;

    public PictureDrawable(Picture picture) {
        this.picture = picture;
    }

    public Picture getPicture() { return picture; }
    public void setPicture(Picture picture) { this.picture = picture; invalidateSelf(); }

    public void draw(Canvas canvas) {
        if (picture == null) return;
        Rect box = getBounds();
        canvas.save();
        canvas.clipRect(box);
        canvas.translate(box.left, box.top);
        canvas.drawPicture(picture);
        canvas.restore();
    }

    public int getIntrinsicWidth() { return picture == null ? -1 : picture.getWidth(); }
    public int getIntrinsicHeight() { return picture == null ? -1 : picture.getHeight(); }
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    public void setColorFilter(ColorFilter filter) {}
    public void setAlpha(int alpha) {}
}
