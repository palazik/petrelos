// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;

/** What is drawn on top of a view without being a part of it. */
public class ViewOverlay {
    final View host;
    final ArrayList<Object> all = new ArrayList<>(2);

    ViewOverlay(View host) { this.host = host; }

    public void add(Drawable drawable) {
        if (all.contains(drawable)) return;
        all.add(drawable);
        host.invalidate();
    }

    public void remove(Drawable drawable) { if (all.remove(drawable)) host.invalidate(); }

    public void clear() {
        all.clear();
        host.invalidate();
    }

    void draw(Canvas canvas) {
        for (int i = 0; i < all.size(); i++) {
            Object one = all.get(i);
            if (one instanceof Drawable) {
                ((Drawable) one).draw(canvas);
                continue;
            }
            View view = (View) one;
            canvas.save();
            canvas.translate(view.getLeft(), view.getTop());
            canvas.concat(view.getMatrix());
            if (view.getAlpha() < 1) canvas.saveLayerAlpha(null, Math.round(view.getAlpha() * 255));
            view.draw(canvas);
            canvas.restore();
        }
    }
}
