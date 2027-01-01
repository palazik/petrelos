// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import java.util.ArrayList;
import java.util.List;

/** Several animations at the same time. What is set here is for each of them. */
public class AnimationSet extends Animation {
    private static final int[] LOOK = {android.R.attr.shareInterpolator, android.R.attr.duration, android.R.attr.fillBefore, android.R.attr.fillAfter,
        android.R.attr.repeatMode, android.R.attr.startOffset};

    private ArrayList<Animation> all = new ArrayList<>();
    private Transformation temporary = new Transformation();
    private boolean share, setsDuration, setsBefore, setsAfter, setsMode, setsOffset;
    private long[] offsets;
    private long longest;

    public AnimationSet(Context context, AttributeSet set) {
        super(context, set);
        TypedArray a = context.obtainStyledAttributes(set, LOOK);
        share = a.getBoolean(0, true);
        setsDuration = a.hasValue(1);
        setsBefore = a.hasValue(2);
        setsAfter = a.hasValue(3);
        setsMode = a.hasValue(4);
        setsOffset = a.hasValue(5);
        a.recycle();
    }

    public AnimationSet(boolean shareInterpolator) {
        share = shareInterpolator;
    }

    protected AnimationSet clone() throws CloneNotSupportedException {
        AnimationSet out = (AnimationSet) super.clone();
        out.temporary = new Transformation();
        out.all = new ArrayList<>();
        for (Animation one : all) out.all.add(one.clone());
        return out;
    }

    public void setFillAfter(boolean on) { setsAfter = true; super.setFillAfter(on); }
    public void setFillBefore(boolean on) { setsBefore = true; super.setFillBefore(on); }
    public void setRepeatMode(int mode) { setsMode = true; super.setRepeatMode(mode); }
    public void setStartOffset(long offset) { setsOffset = true; super.setStartOffset(offset); }

    public boolean hasAlpha() {
        for (int i = 0; i < all.size(); i++) if (all.get(i).hasAlpha()) return true;
        return false;
    }

    public void setDuration(long duration) {
        setsDuration = true;
        super.setDuration(duration);
        longest = getStartOffset() + duration;
    }

    public void addAnimation(Animation one) {
        all.add(one);
        longest = setsDuration ? getStartOffset() + getDuration() : Math.max(longest, one.getStartOffset() + one.getDuration());
    }

    public void setStartTime(long time) {
        super.setStartTime(time);
        for (Animation one : all) one.setStartTime(time);
    }

    public long getStartTime() {
        long first = Long.MAX_VALUE;
        for (Animation one : all) first = Math.min(first, one.getStartTime());
        return first;
    }

    public void restrictDuration(long most) {
        super.restrictDuration(most);
        for (Animation one : all) one.restrictDuration(most);
    }

    public long getDuration() {
        if (setsDuration) return super.getDuration();
        long most = 0;
        for (Animation one : all) most = Math.max(most, one.getDuration());
        return most;
    }

    public long computeDurationHint() {
        long most = 0;
        for (Animation one : all) most = Math.max(most, one.computeDurationHint());
        return most;
    }

    public void getTransformationAt(float time, Transformation out) {
        for (int i = all.size() - 1; i >= 0; i--) {
            temporary.clear();
            all.get(i).getTransformationAt(time, temporary);
            out.compose(temporary);
        }
    }

    public boolean getTransformation(long now, Transformation out) {
        boolean more = false, started = false, ended = true;
        out.clear();
        for (int i = all.size() - 1; i >= 0; i--) {
            Animation one = all.get(i);
            temporary.clear();
            more |= one.getTransformation(now, temporary, getScaleFactor());
            out.compose(temporary);
            started |= one.hasStarted();
            ended &= one.hasEnded();
        }
        say(started, ended);
        return more;
    }

    public void scaleCurrentDuration(float scale) { for (Animation one : all) one.scaleCurrentDuration(scale); }

    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        long offset = getStartOffset();
        if (setsOffset) offsets = new long[all.size()];
        for (int i = 0; i < all.size(); i++) {
            Animation one = all.get(i);
            if (setsDuration) one.setDuration(getDuration());
            if (setsAfter) one.setFillAfter(getFillAfter());
            if (setsBefore) one.setFillBefore(getFillBefore());
            if (setsMode) one.setRepeatMode(getRepeatMode());
            if (share) one.setInterpolator(getInterpolator());
            if (setsOffset) {
                offsets[i] = one.getStartOffset();
                one.setStartOffset(offsets[i] + offset);
            }
            one.initialize(width, height, parentWidth, parentHeight);
        }
    }

    public void reset() {
        super.reset();
        if (offsets != null && all != null) for (int i = 0; i < offsets.length && i < all.size(); i++) all.get(i).setStartOffset(offsets[i]);
        offsets = null;
    }

    public void cancel() {
        for (Animation one : all) one.cancel();
        super.cancel();
    }

    public List<Animation> getAnimations() { return all; }

    public boolean willChangeTransformationMatrix() {
        for (Animation one : all) if (one.willChangeTransformationMatrix()) return true;
        return false;
    }

    public boolean willChangeBounds() {
        for (Animation one : all) if (one.willChangeBounds()) return true;
        return false;
    }
}
