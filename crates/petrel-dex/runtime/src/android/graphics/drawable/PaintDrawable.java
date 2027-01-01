// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.drawable.shapes.RoundRectShape;
import android.util.AttributeSet;
import org.xmlpull.v1.XmlPullParser;

public class PaintDrawable extends ShapeDrawable {
    private static final int[] CORNERS = {android.R.attr.radius, android.R.attr.topLeftRadius, android.R.attr.topRightRadius,
        android.R.attr.bottomLeftRadius, android.R.attr.bottomRightRadius};

    public PaintDrawable() {}

    public PaintDrawable(int color) {
        getPaint().setColor(color);
    }

    public void setCornerRadius(float radius) {
        float[] all = null;
        if (radius > 0) java.util.Arrays.fill(all = new float[8], radius);
        setCornerRadii(all);
    }

    public void setCornerRadii(float[] radii) { setShape(radii == null ? null : new RoundRectShape(radii, null, null)); }

    protected boolean inflateTag(String name, Resources res, XmlPullParser parser, AttributeSet set) {
        if (!"corners".equals(name)) return super.inflateTag(name, res, parser, set);
        TypedArray a = res.obtainAttributes(set, CORNERS);
        int all = a.getDimensionPixelSize(0, 0);
        float tl = a.getDimensionPixelSize(1, all), tr = a.getDimensionPixelSize(2, all), bl = a.getDimensionPixelSize(3, all), br = a.getDimensionPixelSize(4, all);
        a.recycle();
        setCornerRadii(new float[] {tl, tl, tr, tr, br, br, bl, bl});
        return true;
    }
}
