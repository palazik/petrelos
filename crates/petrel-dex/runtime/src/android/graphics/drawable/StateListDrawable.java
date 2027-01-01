// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.StateSet;
import java.io.IOException;
import java.util.Arrays;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** The first one whose states all fit. */
public class StateListDrawable extends DrawableContainer {
    static final int[] LOOK = {android.R.attr.visible, android.R.attr.variablePadding, android.R.attr.constantSize, android.R.attr.enterFadeDuration,
        android.R.attr.exitFadeDuration, android.R.attr.autoMirrored};
    private static final int[] ITEM = {android.R.attr.drawable};

    public StateListDrawable() {
        super(Held.STATES);
    }

    StateListDrawable(int kind) {
        super(kind);
    }

    public void addState(int[] states, Drawable one) {
        if (one == null) return;
        add(one, states);
        onStateChange(getState());
    }

    public boolean isStateful() { return true; }

    public boolean hasFocusStateSpecified() {
        for (int i = 0; i < all.getChildCount(); i++) {
            for (int state : held().marks[i]) if (Math.abs(state) == android.R.attr.state_focused) return true;
        }
        return super.hasFocusStateSpecified();
    }

    /** Which one is for these states, or -1. */
    final int fitting(int[] state) {
        int[][] marks = held().marks;
        for (int i = 0, n = all.getChildCount(); i < n; i++) if (StateSet.stateSetMatches(marks[i], state)) return i;
        return -1;
    }

    protected boolean onStateChange(int[] state) {
        boolean inner = super.onStateChange(state);
        int next = fitting(state);
        if (next < 0) next = fitting(StateSet.WILD_CARD);
        return selectDrawable(next) || inner;
    }

    public int getStateCount() { return all.getChildCount(); }
    public int[] getStateSet(int index) { return held().marks[index]; }
    public Drawable getStateDrawable(int index) { return all.getChild(index); }

    public int findStateDrawableIndex(int[] state) {
        for (int i = 0; i < all.getChildCount(); i++) if (Arrays.equals(held().marks[i], state)) return i;
        return -1;
    }

    /** The states that a tag is for: each that is there, or not there with a minus. */
    static int[] states(AttributeSet set) {
        int n = 0, count = set.getAttributeCount();
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            int name = set.getAttributeNameResource(i);
            if (name == 0 || name == android.R.attr.drawable || name == android.R.attr.id) continue;
            out[n++] = set.getAttributeBooleanValue(i, false) ? name : -name;
        }
        return StateSet.trimStateSet(out, n);
    }

    final void head(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        setVisible(a.getBoolean(0, true), true);
        all.setVariablePadding(a.getBoolean(1, false));
        all.setConstantSize(a.getBoolean(2, false));
        all.setEnterFadeDuration(a.getInt(3, 0));
        all.setExitFadeDuration(a.getInt(4, 0));
        setAutoMirrored(a.getBoolean(5, false));
        a.recycle();
    }

    /** What an item shows: in the attribute, or as the tag inside. */
    static Drawable item(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme, String tag) throws XmlPullParserException, IOException {
        TypedArray a = obtainAttributes(res, theme, set, ITEM);
        boolean known = a.hasValue(0);
        Drawable one = known ? a.getDrawable(0) : null;
        a.recycle();
        return one != null ? one : child(res, parser, set, theme, tag);
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        head(res, parser, set, theme);
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            if (!parser.getName().equals("item")) continue;
            int[] states = states(set);
            add(item(res, parser, set, theme, "item"), states);
        }
        onStateChange(getState());
    }

    protected void setConstantState(DrawableContainerState state) {
        super.setConstantState(state);
        selectDrawable(Math.max(-1, fitting(getState())));
    }
}
