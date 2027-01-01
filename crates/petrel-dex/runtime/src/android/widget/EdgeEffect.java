// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.animation.AnimationUtils;
import petrel.Looks;

/** A quiet glow at an edge. Its strength goes from 0 to 1 and rests by itself. */
public class EdgeEffect {
    public static final BlendMode DEFAULT_BLEND_MODE = BlendMode.SRC_ATOP;
    private static final int REST = 0, PULL = 1, ABSORB = 2, FADE = 3;
    private static final int RISE = 90, FALL = 380;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int state = REST, width, height;
    private float strength, from, to, distance, place = 0.5f, target = 0.5f;
    private long begin;
    private BlendMode mode = DEFAULT_BLEND_MODE;

    public EdgeEffect(Context context) { this(context, null); }

    public EdgeEffect(Context context, AttributeSet attrs) {
        setColor(Looks.color(context, android.R.attr.colorEdgeEffect, 0xff666666));
    }

    public void setSize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public boolean isFinished() { return state == REST; }

    public void finish() {
        state = REST;
        strength = distance = 0;
    }

    public void onPull(float deltaDistance) { onPull(deltaDistance, 0.5f); }

    public void onPull(float deltaDistance, float displacement) {
        target = displacement;
        if (state == REST) place = displacement;
        if (state != PULL) distance = strength * 0.5f;
        state = PULL;
        distance = Math.max(0, distance + deltaDistance);
        // It gets harder and harder to make it stronger.
        strength = 1 - 1 / (1 + distance * 5);
        if (distance == 0) strength = 0;
    }

    public float onPullDistance(float deltaDistance, float displacement) {
        float before = state == REST ? 0 : distance;
        if (before == 0 && deltaDistance < 0) return 0;
        float delta = Math.max(deltaDistance, -before);
        onPull(delta, displacement);
        if (distance == 0) finish();
        return delta;
    }

    public float getDistance() { return state == REST ? 0 : distance; }

    public void onRelease() {
        if (state == PULL) fade();
    }

    private void fade() {
        state = FADE;
        from = strength;
        distance = 0;
        begin = AnimationUtils.currentAnimationTimeMillis();
    }

    public void onAbsorb(int velocity) {
        state = ABSORB;
        target = 0.5f;
        from = strength;
        distance = 0;
        to = Math.min(0.9f, 0.15f + Math.abs(velocity) / petrel.Host.density() / 6000);
        begin = AnimationUtils.currentAnimationTimeMillis();
    }

    public void setColor(int color) { paint.setColor(color); }
    public int getColor() { return paint.getColor(); }
    public void setBlendMode(BlendMode mode) { this.mode = mode; }
    public BlendMode getBlendMode() { return mode; }
    public int getMaxHeight() { return Math.round(Math.min(width * 0.16f, Looks.dp(56))); }

    public boolean draw(Canvas canvas) {
        if (state == REST) return false;
        boolean before = strength > 0;
        if (state != PULL) {
            float t = (AnimationUtils.currentAnimationTimeMillis() - begin) / (float) (state == ABSORB ? RISE : FALL);
            if (state == ABSORB) {
                strength = from + (to - from) * Math.min(1, t);
                if (t >= 1) fade();
            } else if (t >= 1) {
                finish();
                // One more frame, so that the last trace goes away.
                return before;
            } else {
                strength = from * (1 - t) * (1 - t);
            }
        }
        place += (target - place) * 0.25f;
        float high = getMaxHeight() * (0.25f + 0.75f * strength), wide = width * 0.72f, middle = width * (0.3f + 0.4f * place);
        if (strength > 0 && width > 0) {
            int color = paint.getColor(), count = canvas.save();
            canvas.clipRect(0, 0, width, high);
            // Three thin layers look soft and need no shader.
            paint.setColor(Looks.faint(color, 0.14f * strength));
            for (int i = 3; i > 0; i--) {
                float part = i / 3f;
                canvas.drawOval(middle - wide * (0.7f + 0.3f * part), -high * part, middle + wide * (0.7f + 0.3f * part), high * part, paint);
            }
            paint.setColor(color);
            canvas.restoreToCount(count);
        }
        return state != PULL || Math.abs(target - place) > 0.01f;
    }
}
