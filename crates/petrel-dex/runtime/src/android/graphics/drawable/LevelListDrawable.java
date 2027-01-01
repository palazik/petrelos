// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** The first one for the level. */
public class LevelListDrawable extends DrawableContainer {
    private static final int[] ITEM = {android.R.attr.drawable, android.R.attr.minLevel, android.R.attr.maxLevel};

    public LevelListDrawable() {
        super(Held.LEVELS);
    }

    public void addLevel(int low, int high, Drawable one) {
        if (one == null) return;
        add(one, new int[] {low, high});
        onLevelChange(getLevel());
    }

    protected boolean onLevelChange(int level) {
        int[][] marks = held().marks;
        int next = -1;
        for (int i = all.getChildCount() - 1; i >= 0; i--) if (level >= marks[i][0] && level <= marks[i][1]) next = i;
        return selectDrawable(next) || super.onLevelChange(level);
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            if (!parser.getName().equals("item")) continue;
            TypedArray a = obtainAttributes(res, theme, set, ITEM);
            int low = a.getInt(1, 0), high = a.getInt(2, 0);
            Drawable one = a.hasValue(0) ? a.getDrawable(0) : null;
            a.recycle();
            if (high < 0) throw new XmlPullParserException(parser.getPositionDescription() + ": <item> tag requires a 'maxLevel' attribute");
            add(one != null ? one : child(res, parser, set, theme, "item"), new int[] {low, high});
        }
        onLevelChange(getLevel());
    }

    protected void setConstantState(DrawableContainerState state) {
        super.setConstantState(state);
        onLevelChange(getLevel());
    }
}
