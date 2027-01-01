// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

public final class RoundedCorner {
    public static final int POSITION_TOP_LEFT = 0, POSITION_TOP_RIGHT = 1, POSITION_BOTTOM_RIGHT = 2,
        POSITION_BOTTOM_LEFT = 3;
    private RoundedCorner() {}
    public int getPosition() { return 0; }
    public int getRadius() { return 0; }
    public android.graphics.Point getCenter() { return new android.graphics.Point(); }
}
