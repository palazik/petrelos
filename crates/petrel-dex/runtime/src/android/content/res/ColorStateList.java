// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.res;

import android.graphics.Color;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.util.StateSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** A colour for each state of a view. */
public class ColorStateList implements Parcelable {
    private static final android.util.LruCache<Integer, ColorStateList> SINGLE = new android.util.LruCache<>(64);
    private static final int[][] ANY = {{}};
    public static final Parcelable.Creator<ColorStateList> CREATOR = new Parcelable.Creator<ColorStateList>() {
        public ColorStateList createFromParcel(Parcel in) { return (ColorStateList) in.readValue(null); }
        public ColorStateList[] newArray(int size) { return new ColorStateList[size]; }
    };

    private final int[][] states;
    private final int[] colors;
    private final int normal;

    public ColorStateList(int[][] states, int[] colors) {
        this.states = states;
        this.colors = colors;
        int normal = colors.length > 0 ? colors[0] : 0xffff0000;
        for (int i = states.length - 1; i > 0; i--) {
            if (states[i].length != 0) continue;
            normal = colors[i];
            break;
        }
        this.normal = normal;
    }

    public static ColorStateList valueOf(int color) {
        synchronized (SINGLE) {
            ColorStateList known = SINGLE.get(color);
            if (known == null) SINGLE.put(color, known = new ColorStateList(ANY, new int[] {color}));
            return known;
        }
    }

    public static ColorStateList createFromXml(Resources resources, XmlPullParser parser) throws XmlPullParserException, IOException {
        return createFromXml(resources, parser, null);
    }

    public static ColorStateList createFromXml(Resources resources, XmlPullParser parser, Resources.Theme theme) throws XmlPullParserException, IOException {
        int type = parser.getEventType();
        while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = parser.next();
        if (type != XmlPullParser.START_TAG) throw new XmlPullParserException("No start tag found");
        if (!parser.getName().equals("selector")) {
            throw new XmlPullParserException(parser.getPositionDescription() + ": invalid color state list tag " + parser.getName());
        }
        AttributeSet set = android.util.Xml.asAttributeSet(parser);
        ArrayList<int[]> states = new ArrayList<>();
        ArrayList<Integer> colors = new ArrayList<>();
        int depth = parser.getDepth() + 1;
        for (type = parser.next(); type != XmlPullParser.END_DOCUMENT && (type != XmlPullParser.END_TAG || parser.getDepth() >= depth); type = parser.next()) {
            if (type != XmlPullParser.START_TAG || parser.getDepth() > depth || !parser.getName().equals("item")) continue;
            TypedArray look = Resources.obtainAttributes(resources, theme, set, ITEM);
            int color = look.getColor(0, 0xffff00ff);
            float alpha = look.getFloat(1, 1);
            look.recycle();
            int[] own = new int[set.getAttributeCount()];
            int count = 0;
            for (int i = 0; i < own.length; i++) {
                int id = set.getAttributeNameResource(i);
                String name = set.getAttributeName(i);
                if (id == android.R.attr.color || id == android.R.attr.alpha) continue;
                if (id >>> 24 != 1 && name != null && (name.equals("alpha") || name.equals("lStar"))) {
                    if (name.equals("alpha")) alpha = petrelNumber(resources, theme, set, id, alpha);
                    continue;
                }
                if (id == android.R.attr.lStar || id == 0) continue;
                own[count++] = set.getAttributeBooleanValue(i, false) ? id : -id;
            }
            if (alpha != 1) color = Color.argb(Math.max(0, Math.min(255, (int) (Color.alpha(color) * alpha + 0.5f))), Color.red(color), Color.green(color), Color.blue(color));
            states.add(StateSet.trimStateSet(own, count));
            colors.add(color);
        }
        int[] all = new int[colors.size()];
        for (int i = 0; i < all.length; i++) all[i] = colors.get(i);
        return new ColorStateList(states.toArray(new int[0][]), all);
    }

    private static final int[] ITEM = {android.R.attr.color, android.R.attr.alpha};

    /** AppCompat has an attribute of its own for what Android got later. */
    private static float petrelNumber(Resources resources, Resources.Theme theme, AttributeSet set, int id, float or) {
        if (id == 0) return or;
        TypedArray look = Resources.obtainAttributes(resources, theme, set, new int[] {id});
        float value = look.getFloat(0, or);
        look.recycle();
        return value;
    }

    public ColorStateList withAlpha(int alpha) {
        int[] colors = new int[this.colors.length];
        for (int i = 0; i < colors.length; i++) colors[i] = this.colors[i] & 0xffffff | alpha << 24;
        return new ColorStateList(states, colors);
    }

    public boolean isStateful() { return states.length >= 1 && states[0].length > 0; }

    public boolean isOpaque() {
        for (int color : colors) if (color >>> 24 != 255) return false;
        return true;
    }

    public int getColorForState(int[] state, int or) {
        for (int i = 0; i < states.length; i++) if (StateSet.stateSetMatches(states[i], state)) return colors[i];
        return or;
    }

    /** Whether a state can change the colour. */
    public boolean hasState(int state) {
        for (int[] one : states) for (int id : one) if (id == state || id == -state) return true;
        return false;
    }

    public boolean hasFocusStateSpecified() { return hasState(android.R.attr.state_focused); }
    public boolean canApplyTheme() { return false; }
    public ColorStateList obtainForTheme(Resources.Theme theme) { return this; }
    public int getDefaultColor() { return normal; }
    public int[][] getStates() { return states; }
    public int[] getColors() { return colors; }
    public int getChangingConfigurations() { return 0; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }

    public String toString() {
        return "ColorStateList{mStateSpecs=" + Arrays.deepToString(states) + "mColors=" + Arrays.toString(colors) + "mDefaultColor=" + normal + "}";
    }
}
