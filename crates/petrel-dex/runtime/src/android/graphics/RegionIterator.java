// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** The rectangles of a region, one after another. */
public class RegionIterator {
    private final java.util.Iterator<Rect> all;

    public RegionIterator(Region region) { all = region.petrelRects().iterator(); }

    public final boolean next(Rect out) {
        if (!all.hasNext()) return false;
        out.set(all.next());
        return true;
    }
}
