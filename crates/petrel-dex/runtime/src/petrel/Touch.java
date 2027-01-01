// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** The shape in which something that was touched lights up: round for a small one, straight for a whole row. */
final class Touch extends Drawable {
    private final float density;

    Touch(float density) {
        this.density = density;
    }

    private final ConstantState state = new ConstantState() {
        public Drawable newDrawable() { return new Touch(density); }
        public int getChangingConfigurations() { return 0; }
    };

    public ConstantState getConstantState() { return state; }

    public void getOutline(Outline outline) {
        Rect box = getBounds();
        int w = box.width(), h = box.height();
        boolean small = Math.max(w, h) <= 72 * density && Math.abs(w - h) <= 12 * density;
        outline.setRoundRect(box, small ? Math.min(w, h) / 2f : w > 280 * density ? 0 : Math.min(12 * density, Math.min(w, h) / 2f));
    }

    public void draw(Canvas canvas) {}
    public void setAlpha(int alpha) {}
    public void setColorFilter(ColorFilter filter) {}
    public int getOpacity() { return PixelFormat.TRANSPARENT; }
}
