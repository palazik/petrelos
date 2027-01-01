// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Rect;

public final class WindowMetrics {
    private final Rect area;
    private final WindowInsets insets;
    public WindowMetrics(Rect area, WindowInsets insets) { this.area = area; this.insets = insets; }
    public Rect getBounds() { return area; }
    public WindowInsets getWindowInsets() { return insets; }
    public float getDensity() { return petrel.Host.density(); }
}
