// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Point;
import android.graphics.Rect;
import java.util.Objects;

/** A view that could be photographed in its whole length. */
public final class ScrollCaptureTarget {
    private final View view;
    private final Rect seen;
    private final Point place;
    private final ScrollCaptureCallback callback;
    private Rect bounds;
    public ScrollCaptureTarget(View view, Rect seen, Point place, ScrollCaptureCallback callback) { this.view = Objects.requireNonNull(view); this.seen = Objects.requireNonNull(seen); this.place = Objects.requireNonNull(place); this.callback = Objects.requireNonNull(callback); }
    public View getContainingView() { return view; }
    public ScrollCaptureCallback getCallback() { return callback; }
    public Rect getLocalVisibleRect() { return seen; }
    public Point getPositionInWindow() { return place; }
    public Rect getScrollBounds() { return bounds; }

    public void setScrollBounds(Rect value) {
        bounds = value == null ? null : new Rect(value);
        if (bounds == null) return;
        if (!bounds.intersect(0, 0, view.getWidth(), view.getHeight())) bounds.setEmpty();
    }
}
