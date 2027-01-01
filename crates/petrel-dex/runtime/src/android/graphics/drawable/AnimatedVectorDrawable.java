// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.animation.Animator;
import android.animation.AnimatorInflater;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.io.IOException;
import java.util.ArrayList;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** A vector drawable, and animations for its parts by their names. */
public class AnimatedVectorDrawable extends Drawable implements Animatable2, Drawable.Callback {
    private static final int[] LOOK = {android.R.attr.drawable};
    private static final int[] TARGET = {android.R.attr.name, android.R.attr.animation};

    /** How the picture is before anything moves, and what moves which part. */
    private VectorDrawable first, picture;
    private ArrayList<String> names = new ArrayList<>();
    private ArrayList<Animator> moves = new ArrayList<>();
    private AnimatorSet all;
    private ArrayList<AnimationCallback> heard;
    /** Not for apps: called at the end. */
    Runnable petrelEnd;

    public AnimatedVectorDrawable() {
        show(new VectorDrawable());
    }

    private void show(VectorDrawable first) {
        this.first = first;
        picture = first.copy(null);
        picture.setCallback(this);
    }

    AnimatedVectorDrawable copy(Resources res) {
        AnimatedVectorDrawable out = new AnimatedVectorDrawable();
        out.show(first.copy(res));
        out.names = names;
        out.moves = moves;
        out.picture.setAlpha(picture.getAlpha());
        return out;
    }

    public ConstantState getConstantState() { return kept(); }
    public void draw(Canvas canvas) { picture.draw(canvas); }
    protected void onBoundsChange(Rect bounds) { picture.setBounds(bounds); }
    protected boolean onStateChange(int[] state) { return picture.setState(state); }
    protected boolean onLevelChange(int level) { return picture.setLevel(level); }
    public boolean onLayoutDirectionChanged(int direction) { return picture.setLayoutDirection(direction); }
    public int getAlpha() { return picture.getAlpha(); }
    public void setAlpha(int alpha) { own(); first.setAlpha(alpha); picture.setAlpha(alpha); }
    public void setColorFilter(ColorFilter filter) { own(); first.setColorFilter(filter); picture.setColorFilter(filter); }
    public ColorFilter getColorFilter() { return picture.getColorFilter(); }
    public void setTintList(ColorStateList tint) { own(); first.setTintList(tint); picture.setTintList(tint); }
    public void setTintMode(PorterDuff.Mode mode) { own(); first.setTintMode(mode); picture.setTintMode(mode); }
    public void setAutoMirrored(boolean on) { own(); first.setAutoMirrored(on); picture.setAutoMirrored(on); }
    public boolean isAutoMirrored() { return picture.isAutoMirrored(); }

    public boolean setVisible(boolean visible, boolean restart) {
        if (all != null && all.isStarted()) {
            if (visible) all.resume();
            else all.pause();
        }
        picture.setVisible(visible, restart);
        return super.setVisible(visible, restart);
    }

    public boolean isStateful() { return picture.isStateful(); }
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    public int getIntrinsicWidth() { return picture.getIntrinsicWidth(); }
    public int getIntrinsicHeight() { return picture.getIntrinsicHeight(); }
    public void getOutline(Outline outline) { picture.getOutline(outline); }
    public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }
    public void forceAnimationOnUI() {}

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        Drawable of = a.hasValue(0) ? a.getDrawable(0) : null;
        a.recycle();
        if (of instanceof VectorDrawable) show((VectorDrawable) of);
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            if (!parser.getName().equals("target")) continue;
            a = obtainAttributes(res, theme, set, TARGET);
            String name = a.getString(0);
            int id = a.getResourceId(1, 0);
            a.recycle();
            if (id == 0) continue;
            names.add(name);
            moves.add(AnimatorInflater.loadAnimator(res, theme, id, 1));
        }
    }

    /** The animations with their targets, made when they are needed first. */
    private AnimatorSet all() {
        if (all != null) return all;
        all = new AnimatorSet();
        ArrayList<Animator> ready = new ArrayList<>();
        for (int i = 0; i < moves.size(); i++) {
            Object target = picture.target(names.get(i));
            if (target == null) continue;
            Animator one = moves.get(i).clone();
            one.setTarget(target);
            ready.add(one);
        }
        all.playTogether(ready);
        all.addListener(new AnimatorListenerAdapter() {
            public void onAnimationStart(Animator animation) {
                if (heard != null) for (AnimationCallback one : new ArrayList<>(heard)) one.onAnimationStart(AnimatedVectorDrawable.this);
            }

            public void onAnimationEnd(Animator animation) {
                Runnable end = petrelEnd;
                if (heard != null) for (AnimationCallback one : new ArrayList<>(heard)) one.onAnimationEnd(AnimatedVectorDrawable.this);
                if (end != null) end.run();
            }
        });
        return all;
    }

    public long getTotalDuration() { return all().getTotalDuration(); }
    public boolean isRunning() { return all != null && all.isStarted(); }

    public void reset() {
        if (all != null) all.cancel();
        all = null;
        Rect bounds = getBounds();
        picture.setCallback(null);
        picture = first.copy(null);
        picture.setCallback(this);
        picture.setBounds(bounds);
        picture.setState(getState());
        picture.setLayoutDirection(getLayoutDirection());
        invalidateSelf();
    }

    public void start() {
        if (isRunning()) return;
        all().start();
        invalidateSelf();
    }

    public void stop() { if (all != null) all.end(); }
    public void reverse() { if (canReverse()) all().reverse(); }
    public boolean canReverse() { return all().canReverse(); }

    public void registerAnimationCallback(AnimationCallback callback) {
        if (callback == null) return;
        if (heard == null) heard = new ArrayList<>();
        if (!heard.contains(callback)) heard.add(callback);
    }

    public boolean unregisterAnimationCallback(AnimationCallback callback) { return heard != null && heard.remove(callback); }
    public void clearAnimationCallbacks() { heard = null; }
}
