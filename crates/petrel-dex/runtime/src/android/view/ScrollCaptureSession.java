// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Point;
import android.graphics.Rect;
import java.util.Objects;

public class ScrollCaptureSession {
    private final Surface surface;
    private final Rect bounds;
    private final Point place;
    public ScrollCaptureSession(Surface surface, Rect bounds, Point place) { this.surface = Objects.requireNonNull(surface); this.bounds = Objects.requireNonNull(bounds); this.place = Objects.requireNonNull(place); }
    public Surface getSurface() { return surface; }
    public Rect getScrollBounds() { return bounds; }
    public Point getPositionInWindow() { return place; }
}
