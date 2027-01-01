// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.os.SystemClock;
import java.util.Arrays;

/** Several drawables of which one is shown. */
public class DrawableContainer extends Drawable implements Drawable.Callback {
    /**
     * The drawables to choose from, and what is said about them. Apps get at the children through this. Once it was given
     * away it keeps how they were at that time, and the container goes on with another one as soon as something changes.
     */
    public abstract static class DrawableContainerState extends ConstantState {
        private Drawable[] children;
        private int count;
        private ConstantState[] model;
        private boolean variablePadding, constantSize, mirrored;
        private int enter, exit;
        private ColorFilter filter;
        private int alpha = -1;
        private Rect padding;
        private boolean padded;
        private int width, height, minWidth, minHeight;
        private boolean sized;

        protected DrawableContainerState(DrawableContainerState other, DrawableContainer owner, Resources res) {
            children = new Drawable[other == null ? 4 : Math.max(4, other.count)];
            if (other == null) return;
            variablePadding = other.variablePadding;
            constantSize = other.constantSize;
            mirrored = other.mirrored;
            enter = other.enter;
            exit = other.exit;
            filter = other.filter;
            alpha = other.alpha;
            if (owner == null) {
                System.arraycopy(other.children, 0, children, 0, count = other.count);
                return;
            }
            for (int i = 0; i < other.count; i++) {
                ConstantState one = other.model == null ? other.children[i].getConstantState() : other.model[i];
                addChild(one == null ? other.children[i] : res == null ? one.newDrawable() : one.newDrawable(res));
            }
        }

        /** Remembers how the children are. False if one of them cannot be made again. */
        private boolean keep() {
            ConstantState[] now = new ConstantState[count];
            for (int i = 0; i < count; i++) if ((now[i] = children[i].getConstantState()) == null) return false;
            model = now;
            return true;
        }

        private boolean same() {
            if (model.length != count) return false;
            for (int i = 0; i < count; i++) if (children[i].getConstantState() != model[i]) return false;
            return true;
        }

        public int getChangingConfigurations() { return 0; }

        public final int addChild(Drawable child) {
            if (count == children.length) growArray(count, count * 2);
            children[count] = child;
            padded = sized = false;
            return count++;
        }

        public final int getChildCount() { return count; }
        public final Drawable[] getChildren() { return children; }
        public final Drawable getChild(int at) { return at < 0 || at >= count ? null : children[at]; }
        public void growArray(int old, int size) { children = Arrays.copyOf(children, size); }
        public final void setVariablePadding(boolean on) { variablePadding = on; }

        public final Rect getConstantPadding() {
            if (variablePadding) return null;
            if (!padded) {
                Rect most = null, one = new Rect();
                for (int i = 0; i < count; i++) {
                    if (!children[i].getPadding(one)) continue;
                    if (most == null) most = new Rect();
                    most.set(Math.max(most.left, one.left), Math.max(most.top, one.top), Math.max(most.right, one.right), Math.max(most.bottom, one.bottom));
                }
                padding = most;
                padded = true;
            }
            return padding;
        }

        public final void setConstantSize(boolean on) { constantSize = on; }
        public final boolean isConstantSize() { return constantSize; }

        protected void computeConstantSize() {
            width = height = -1;
            minWidth = minHeight = 0;
            for (int i = 0; i < count; i++) {
                width = Math.max(width, children[i].getIntrinsicWidth());
                height = Math.max(height, children[i].getIntrinsicHeight());
                minWidth = Math.max(minWidth, children[i].getMinimumWidth());
                minHeight = Math.max(minHeight, children[i].getMinimumHeight());
            }
            sized = true;
        }

        private void size() { if (!sized) computeConstantSize(); }
        public final int getConstantWidth() { size(); return width; }
        public final int getConstantHeight() { size(); return height; }
        public final int getConstantMinimumWidth() { size(); return minWidth; }
        public final int getConstantMinimumHeight() { size(); return minHeight; }
        public final void setEnterFadeDuration(int time) { enter = time; }
        public final int getEnterFadeDuration() { return enter; }
        public final void setExitFadeDuration(int time) { exit = time; }
        public final int getExitFadeDuration() { return exit; }

        public final int getOpacity() {
            int out = count == 0 ? PixelFormat.TRANSPARENT : children[0].getOpacity();
            for (int i = 1; i < count; i++) out = resolveOpacity(out, children[i].getOpacity());
            return out;
        }

        public final boolean isStateful() {
            for (int i = 0; i < count; i++) if (children[i].isStateful()) return true;
            return false;
        }

        public synchronized boolean canConstantState() { return model != null || keep(); }
    }

    /** All of our own kinds, with what each of them wants to know about a child. */
    static final class Held extends DrawableContainerState {
        static final int PLAIN = 0, STATES = 1, LEVELS = 2, FRAMES = 3, MOVING = 4;
        final int kind;
        /** For each child: the states it is for, or from which to which level, or how long it is shown. */
        int[][] marks = new int[4][];
        boolean once;
        /** What only the animated one of the states has. */
        AnimatedStateListDrawable.Ways ways;

        Held(int kind) {
            super(null, null, null);
            this.kind = kind;
        }

        Held(Held other, DrawableContainer owner, Resources res) {
            super(other, owner, res);
            kind = other.kind;
            marks = other.marks.clone();
            once = other.once;
            ways = other.ways == null ? null : other.ways.copy(owner != null, res);
        }

        int add(Drawable child, int[] mark) {
            int at = addChild(child);
            if (at >= marks.length) marks = Arrays.copyOf(marks, at * 2);
            marks[at] = mark;
            return at;
        }

        public Drawable newDrawable() { return newDrawable(null); }

        public Drawable newDrawable(Resources res) {
            DrawableContainer out = kind == STATES ? new StateListDrawable() : kind == LEVELS ? new LevelListDrawable()
                : kind == FRAMES ? new AnimationDrawable() : kind == MOVING ? new AnimatedStateListDrawable() : new DrawableContainer();
            out.take(new Held(this, out, res));
            return out;
        }
    }

    DrawableContainerState all;
    private Drawable shown, last;
    private int index = -1;
    /** When the new one is all there, and the old one gone. */
    private long enterEnd, exitEnd;
    private boolean ticking;
    private Rect spot;
    private final Runnable tick = () -> {
        ticking = false;
        fade();
        invalidateSelf();
    };

    public DrawableContainer() {
        all = new Held(Held.PLAIN);
    }

    DrawableContainer(int kind) {
        all = new Held(kind);
    }

    final Held held() { return (Held) all; }

    /** Goes on with this state, which nobody else uses. */
    void take(DrawableContainerState state) {
        all = state;
        for (int i = 0; i < state.count; i++) state.children[i].setCallback(this);
        index = -1;
        shown = last = null;
        setConstantState(state);
    }

    protected void setConstantState(DrawableContainerState state) { all = state; }

    /** Something is about to change: what was given away stays as it was. */
    final void change() { if (all.model != null && all instanceof Held) all = new Held(held(), null, null); }

    public ConstantState getConstantState() {
        if (all.model != null && !all.same()) change();
        return all.canConstantState() ? all : null;
    }

    final int add(Drawable child, int[] mark) {
        change();
        child.setCallback(this);
        child.setVisible(false, true);
        return held().add(child, mark);
    }

    public void draw(Canvas canvas) {
        if (shown != null) shown.draw(canvas);
        if (last != null) last.draw(canvas);
    }

    public int getChangingConfigurations() { return super.getChangingConfigurations() | all.getChangingConfigurations(); }

    public boolean getPadding(Rect out) {
        Rect same = all.getConstantPadding();
        if (same == null) return shown == null ? super.getPadding(out) : shown.getPadding(out);
        out.set(same);
        if (isAutoMirrored() && getLayoutDirection() == 1) out.set(same.right, same.top, same.left, same.bottom);
        return (same.left | same.top | same.right | same.bottom) != 0;
    }

    public Insets getOpticalInsets() { return shown == null ? Insets.NONE : shown.getOpticalInsets(); }
    public void getOutline(Outline outline) { if (shown != null) shown.getOutline(outline); }

    public void setAlpha(int alpha) {
        if (getAlpha() == alpha && all.alpha >= 0) return;
        change();
        all.alpha = alpha;
        if (shown != null && enterEnd == 0) shown.setAlpha(alpha);
        else if (shown != null) fade();
    }

    public int getAlpha() { return all.alpha < 0 ? 255 : all.alpha; }

    public void setColorFilter(ColorFilter filter) {
        change();
        all.filter = filter;
        if (shown != null) shown.setColorFilter(filter);
    }

    public ColorFilter getColorFilter() { return all.filter; }

    public void setTintList(ColorStateList tint) {
        change();
        for (int i = 0; i < all.count; i++) all.children[i].setTintList(tint);
    }

    public void setTintMode(PorterDuff.Mode mode) {
        change();
        for (int i = 0; i < all.count; i++) all.children[i].setTintMode(mode);
    }

    public void setEnterFadeDuration(int time) { all.enter = time; }
    public void setExitFadeDuration(int time) { all.exit = time; }

    protected void onBoundsChange(Rect bounds) {
        if (last != null) last.setBounds(bounds);
        if (shown != null) shown.setBounds(bounds);
    }

    public boolean isStateful() { return all.isStateful(); }

    public boolean hasFocusStateSpecified() {
        for (int i = 0; i < all.count; i++) if (all.children[i].hasFocusStateSpecified()) return true;
        return false;
    }

    public void setAutoMirrored(boolean on) {
        if (all.mirrored == on) return;
        change();
        all.mirrored = on;
        if (shown != null) shown.setAutoMirrored(on);
    }

    public boolean isAutoMirrored() { return all.mirrored; }

    public void jumpToCurrentState() {
        if (last != null) {
            last.jumpToCurrentState();
            last.setVisible(false, false);
            last = null;
            invalidateSelf();
        }
        if (shown == null) return;
        shown.jumpToCurrentState();
        if (enterEnd != 0) {
            enterEnd = 0;
            shown.setAlpha(getAlpha());
            invalidateSelf();
        }
    }

    public void setHotspot(float x, float y) { if (shown != null) shown.setHotspot(x, y); }

    public void setHotspotBounds(int left, int top, int right, int bottom) {
        if (spot == null) spot = new Rect(left, top, right, bottom);
        else spot.set(left, top, right, bottom);
        if (shown != null) shown.setHotspotBounds(left, top, right, bottom);
    }

    public void getHotspotBounds(Rect out) { out.set(spot == null ? getBounds() : spot); }
    protected boolean onStateChange(int[] state) { return last != null ? last.setState(state) : shown != null && shown.setState(state); }
    protected boolean onLevelChange(int level) { return last != null ? last.setLevel(level) : shown != null && shown.setLevel(level); }
    public boolean onLayoutDirectionChanged(int direction) { return shown != null && shown.setLayoutDirection(direction); }
    public int getIntrinsicWidth() { return all.constantSize ? all.getConstantWidth() : shown == null ? -1 : shown.getIntrinsicWidth(); }
    public int getIntrinsicHeight() { return all.constantSize ? all.getConstantHeight() : shown == null ? -1 : shown.getIntrinsicHeight(); }
    public int getMinimumWidth() { return all.constantSize ? all.getConstantMinimumWidth() : shown == null ? 0 : shown.getMinimumWidth(); }
    public int getMinimumHeight() { return all.constantSize ? all.getConstantMinimumHeight() : shown == null ? 0 : shown.getMinimumHeight(); }

    public void invalidateDrawable(Drawable who) {
        all.padded = all.sized = false;
        if (who == shown) invalidateSelf();
    }

    public void scheduleDrawable(Drawable who, Runnable what, long when) { if (who == shown) scheduleSelf(what, when); }
    public void unscheduleDrawable(Drawable who, Runnable what) { if (who == shown) unscheduleSelf(what); }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (last != null) last.setVisible(visible, restart);
        if (shown != null) shown.setVisible(visible, restart);
        return changed;
    }

    public int getOpacity() { return shown == null || !shown.isVisible() ? PixelFormat.TRANSPARENT : all.getOpacity(); }
    public void setCurrentIndex(int index) { selectDrawable(index); }
    public int getCurrentIndex() { return index; }
    public Drawable getCurrent() { return shown; }

    public boolean selectDrawable(int next) {
        if (next == index) return false;
        long now = SystemClock.uptimeMillis();
        if (last != null) last.setVisible(false, false);
        last = null;
        exitEnd = 0;
        if (all.exit > 0 && shown != null) {
            last = shown;
            exitEnd = now + all.exit;
        } else if (shown != null) {
            shown.setVisible(false, false);
        }
        enterEnd = 0;
        shown = all.getChild(next);
        index = shown == null ? -1 : next;
        if (shown != null) {
            if (all.enter > 0) enterEnd = now + all.enter;
            ready(shown);
        }
        if (enterEnd != 0 || exitEnd != 0) fade();
        invalidateSelf();
        return true;
    }

    /** The one that is shown now gets all that the others have not heard of. */
    private void ready(Drawable one) {
        if (all.enter <= 0 && all.alpha >= 0) one.setAlpha(all.alpha);
        if (all.filter != null) one.setColorFilter(all.filter);
        one.setVisible(isVisible(), true);
        one.setState(getState());
        one.setLevel(getLevel());
        one.setBounds(getBounds());
        one.setLayoutDirection(getLayoutDirection());
        if (all.mirrored) one.setAutoMirrored(true);
        if (spot != null) one.setHotspotBounds(spot.left, spot.top, spot.right, spot.bottom);
    }

    private void fade() {
        long now = SystemClock.uptimeMillis();
        int full = getAlpha();
        boolean more = false;
        if (shown != null && enterEnd != 0) {
            boolean there = enterEnd <= now;
            shown.setAlpha(there ? full : (int) (full * (all.enter - (enterEnd - now)) / all.enter));
            if (there) enterEnd = 0;
            else more = true;
        }
        if (last != null && exitEnd != 0) {
            if (exitEnd <= now) {
                last.setAlpha(full);
                last.setVisible(false, false);
                last = null;
                exitEnd = 0;
            } else {
                last.setAlpha((int) (full * (exitEnd - now) / all.exit));
                more = true;
            }
        }
        if (more && !ticking) {
            ticking = true;
            scheduleSelf(tick, now + 16);
        }
    }

    protected final void updateDensity(Resources res) {}

    public Drawable mutate() {
        for (int i = 0; i < all.count; i++) all.children[i].mutate();
        return super.mutate();
    }
}
