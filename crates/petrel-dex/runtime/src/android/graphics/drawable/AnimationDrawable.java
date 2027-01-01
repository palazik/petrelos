// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.os.SystemClock;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** One picture after another. */
public class AnimationDrawable extends DrawableContainer implements Runnable, Animatable {
    private static final int[] LOOK = {android.R.attr.visible, android.R.attr.variablePadding, android.R.attr.oneshot};
    private static final int[] ITEM = {android.R.attr.duration, android.R.attr.drawable};

    private int frame;
    private boolean running, moving;

    public AnimationDrawable() {
        super(Held.FRAMES);
    }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (!visible) {
            unscheduleSelf(this);
        } else if (restart || changed) {
            boolean zero = restart || !running && !held().once || frame >= all.getChildCount();
            show(zero ? 0 : frame, true, moving);
        }
        return changed;
    }

    public void start() {
        moving = true;
        if (!running) show(0, false, all.getChildCount() > 1 || !held().once);
    }

    public void stop() {
        moving = false;
        if (!running) return;
        frame = 0;
        unscheduleSelf(this);
    }

    public boolean isRunning() { return running; }

    /** The next one; the last one stays if it all runs only once. */
    public void run() {
        int count = all.getChildCount(), next = frame + 1;
        boolean end = held().once && next >= count - 1;
        show(next >= count ? 0 : next, false, !end);
    }

    public void unscheduleSelf(Runnable what) {
        running = false;
        super.unscheduleSelf(what);
    }

    private void show(int next, boolean again, boolean on) {
        if (next >= all.getChildCount()) return;
        moving = on;
        frame = next;
        selectDrawable(next);
        if (again || on) unscheduleSelf(this);
        if (!on) return;
        frame = next;
        running = true;
        scheduleSelf(this, SystemClock.uptimeMillis() + held().marks[next][0]);
    }

    public int getNumberOfFrames() { return all.getChildCount(); }
    public Drawable getFrame(int index) { return all.getChild(index); }
    public int getDuration(int index) { return held().marks[index][0]; }
    public boolean isOneShot() { return held().once; }

    public void setOneShot(boolean on) {
        change();
        held().once = on;
    }

    public long getTotalDuration() {
        long sum = 0;
        for (int i = 0; i < all.getChildCount(); i++) sum += getDuration(i);
        return sum;
    }

    public void addFrame(Drawable one, int duration) {
        add(one, new int[] {duration});
        if (!running) show(0, true, false);
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        all.setVariablePadding(a.getBoolean(1, false));
        held().once = a.getBoolean(2, false);
        a.recycle();
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            if (!parser.getName().equals("item")) continue;
            a = obtainAttributes(res, theme, set, ITEM);
            int duration = a.getInt(0, -1);
            Drawable one = a.hasValue(1) ? a.getDrawable(1) : null;
            a.recycle();
            if (duration < 0) throw new XmlPullParserException(parser.getPositionDescription() + ": <item> tag requires a 'duration' attribute");
            add(one != null ? one : child(res, parser, set, theme, "item"), new int[] {duration});
        }
        show(0, true, false);
    }

    protected void setConstantState(DrawableContainerState state) {
        super.setConstantState(state);
        selectDrawable(0);
    }
}
