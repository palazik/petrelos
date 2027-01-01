// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Insets;
import android.graphics.Rect;
import java.util.Collections;
import java.util.List;

public final class DisplayCutout {
    private final Insets safe;
    private final List<Rect> all;
    public DisplayCutout(Insets safe, Rect left, Rect top, Rect right, Rect bottom) { this.safe = safe; all = Collections.emptyList(); }
    public DisplayCutout(Insets safe, Rect left, Rect top, Rect right, Rect bottom, Insets waterfall) { this(safe, left, top, right, bottom); }
    public DisplayCutout(Rect safe, List<Rect> all) { this.safe = Insets.of(safe); this.all = all; }
    public int getSafeInsetLeft() { return safe.left; }
    public int getSafeInsetTop() { return safe.top; }
    public int getSafeInsetRight() { return safe.right; }
    public int getSafeInsetBottom() { return safe.bottom; }
    public Insets getWaterfallInsets() { return Insets.NONE; }
    public List<Rect> getBoundingRects() { return all; }
}
