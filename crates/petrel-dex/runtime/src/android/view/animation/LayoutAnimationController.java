// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import java.util.Random;

/** Lets the children of a group come one after the other. */
public class LayoutAnimationController {
    public static final int ORDER_NORMAL = 0, ORDER_REVERSE = 1, ORDER_RANDOM = 2;

    public static class AnimationParameters {
        public int count, index;
    }

    private static final int[] LOOK = {android.R.attr.delay, android.R.attr.animationOrder, android.R.attr.animation, android.R.attr.interpolator};

    protected Animation mAnimation;
    protected Random mRandomizer;
    protected Interpolator mInterpolator;
    private float delay;
    private int order;
    /** How long it goes, and when the last one begins. */
    long longest, last;

    public LayoutAnimationController(Context context, AttributeSet set) {
        TypedArray a = context.obtainStyledAttributes(set, LOOK);
        Animation.Description d = Animation.Description.parseValue(a.peekValue(0), context);
        delay = d.value;
        order = a.getInt(1, ORDER_NORMAL);
        int animation = a.getResourceId(2, 0), pace = a.getResourceId(3, 0);
        a.recycle();
        if (animation > 0) setAnimation(context, animation);
        if (pace > 0) setInterpolator(context, pace);
    }

    public LayoutAnimationController(Animation animation) {
        this(animation, 0.5f);
    }

    public LayoutAnimationController(Animation animation, float delay) {
        this.delay = delay;
        setAnimation(animation);
    }

    public int getOrder() { return order; }
    public void setOrder(int order) { this.order = order; }
    public void setAnimation(Context context, int id) { setAnimation(AnimationUtils.loadAnimation(context, id)); }

    public void setAnimation(Animation animation) {
        mAnimation = animation;
        mAnimation.setFillBefore(true);
    }

    public Animation getAnimation() { return mAnimation; }
    public void setInterpolator(Context context, int id) { setInterpolator(AnimationUtils.loadInterpolator(context, id)); }
    public void setInterpolator(Interpolator pace) { mInterpolator = pace; }
    public Interpolator getInterpolator() { return mInterpolator; }
    public float getDelay() { return delay; }
    public void setDelay(float delay) { this.delay = delay; }
    public boolean willOverlap() { return delay < 1; }

    public void start() {
        longest = mAnimation.getDuration();
        last = Long.MIN_VALUE;
        mAnimation.setStartTime(-1);
    }

    public final Animation getAnimationForView(View view) {
        long wait = getDelayForView(view) + mAnimation.getStartOffset();
        last = Math.max(last, wait);
        try {
            Animation out = mAnimation.clone();
            out.setStartOffset(wait);
            return out;
        } catch (CloneNotSupportedException e) {
            return null;
        }
    }

    public boolean isDone() { return AnimationUtils.currentAnimationTimeMillis() > mAnimation.getStartTime() + last + longest; }

    /** The pace is for all of them together. */
    final long paced(float steps, float all) {
        float wait = delay * mAnimation.getDuration();
        return paced(steps * wait, all * wait, 0);
    }

    final long paced(float wait, float all, int unused) {
        if (mInterpolator == null || all == 0) return (long) wait;
        return (long) (mInterpolator.getInterpolation(wait / all) * all);
    }

    protected long getDelayForView(View view) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        AnimationParameters at = params == null ? null : params.layoutAnimationParameters;
        return at == null ? 0 : paced(getTransformedIndex(at), at.count);
    }

    protected int getTransformedIndex(AnimationParameters at) {
        if (order == ORDER_REVERSE) return at.count - 1 - at.index;
        if (order != ORDER_RANDOM) return at.index;
        if (mRandomizer == null) mRandomizer = new Random();
        return (int) (at.count * mRandomizer.nextFloat());
    }
}
