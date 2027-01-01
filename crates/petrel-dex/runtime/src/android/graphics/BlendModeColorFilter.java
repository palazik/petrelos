// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public final class BlendModeColorFilter extends PorterDuffColorFilter {
    private final BlendMode blend;

    public BlendModeColorFilter(int color, BlendMode mode) {
        super(color, mode.mode());
        blend = mode;
    }

    public int getColor() { return color; }
    public BlendMode getMode() { return blend; }
}
