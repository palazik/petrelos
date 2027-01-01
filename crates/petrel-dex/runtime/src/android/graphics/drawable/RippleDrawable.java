// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Answers the finger with a round wave that stays inside of the shape of the mask, or of what it is over. */
public class RippleDrawable extends LayerDrawable {
    public static final int RADIUS_AUTO = -1, STYLE_SOLID = 0, STYLE_PATTERNED = 1;
    private static final int[] LOOK = {android.R.attr.color, android.R.attr.radius};
    private static final int GROW = 220, GO = 180;

    private ColorStateList color, effect = ColorStateList.valueOf(0x8dffffff);
    private int radius = RADIUS_AUTO;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Outline outline = new Outline();
    private final Path shape = new Path();
    private final Rect box = new Rect();
    private final RectF round = new RectF(), pool = new RectF();
    private float corner;
    private boolean shaped, pressed, ticking;
    /** Where the finger is, and where the wave began. */
    private float spotX, spotY, fromX, fromY;
    private boolean spotted;
    /** When the wave began, and when the finger went; 0 if that did not happen. */
    private long begun, left;
    /** How much of the colour lies over all of it: with the focus, or with a mouse over it. */
    private float over;
    private final Runnable tick = () -> {
        ticking = false;
        super.invalidateSelf();
    };

    RippleDrawable() {
        color = ColorStateList.valueOf(0xffff00ff);
    }

    public RippleDrawable(ColorStateList color, Drawable content, Drawable mask) {
        if (color == null) throw new IllegalArgumentException("RippleDrawable requires a non-null color");
        this.color = color;
        if (content != null) addLayer(content);
        if (mask != null) setId(addLayer(mask), android.R.id.mask);
        super.setPaddingMode(PADDING_MODE_STACK);
    }

    LayerDrawable fresh() {
        RippleDrawable out = new RippleDrawable();
        out.color = color;
        out.effect = effect;
        out.radius = radius;
        return out;
    }

    private Drawable mask() { return findDrawableByLayerId(android.R.id.mask); }
    private boolean open() { return layers.length == 0 || radius >= 0 && mask() == null && layers.length == 0; }

    public void jumpToCurrentState() {
        super.jumpToCurrentState();
        begun = left = 0;
        invalidateSelf();
    }

    public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    protected boolean onStateChange(int[] state) {
        boolean changed = super.onStateChange(state);
        boolean on = false, down = false, focused = false, hovered = false, window = false;
        for (int one : state) {
            if (one == android.R.attr.state_enabled) on = true;
            else if (one == android.R.attr.state_pressed) down = true;
            else if (one == android.R.attr.state_focused) focused = true;
            else if (one == android.R.attr.state_hovered) hovered = true;
            else if (one == android.R.attr.state_window_focused) window = true;
        }
        setBackgroundActive(hovered, focused, down, window);
        down &= on;
        if (down == pressed) return changed;
        pressed = down;
        long now = SystemClock.uptimeMillis();
        if (down) {
            Rect bounds = getBounds();
            fromX = spotted ? spotX : bounds.exactCenterX();
            fromY = spotted ? spotY : bounds.exactCenterY();
            begun = now;
            left = 0;
        } else if (begun != 0) {
            // A short tap is seen too: the wave first gets where it goes.
            left = Math.max(now, begun + GROW);
        }
        invalidateSelf();
        return true;
    }

    public void setBackgroundActive(boolean hovered, boolean focused, boolean pressed, boolean windowFocused) {
        float next = focused && windowFocused ? 0.6f : hovered ? 0.4f : 0;
        if (next == over) return;
        over = next;
        invalidateSelf();
    }

    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        shaped = false;
    }

    public void invalidateSelf() {
        // A layer may have another shape now.
        shaped = false;
        super.invalidateSelf();
    }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (!visible) begun = left = 0;
        return changed;
    }

    public boolean isProjected() { return open(); }
    public boolean isStateful() { return true; }
    public boolean hasFocusStateSpecified() { return true; }

    public void setColor(ColorStateList color) {
        if (color == null) throw new IllegalArgumentException("color cannot be null");
        own();
        this.color = color;
        invalidateSelf();
    }

    public void setEffectColor(ColorStateList color) { own(); effect = color; }
    public ColorStateList getEffectColor() { return effect; }

    public void setRadius(int radius) {
        own();
        this.radius = radius;
        invalidateSelf();
    }

    public int getRadius() { return radius; }
    public void setForceSoftware(boolean on) {}
    public float getTargetBackgroundOpacity() { return over; }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        if (a.hasValue(0)) color = a.getColorStateList(0);
        else throw new XmlPullParserException(parser.getPositionDescription() + ": <ripple> requires a valid color attribute");
        radius = a.getDimensionPixelSize(1, radius);
        a.recycle();
        super.setPaddingMode(PADDING_MODE_STACK);
        super.inflate(res, parser, set, theme);
    }

    public void setHotspot(float x, float y) {
        spotX = x;
        spotY = y;
        spotted = true;
        super.setHotspot(x, y);
    }

    public void getOutline(Outline out) {
        for (Layer layer : layers) {
            if (layer.one == null || layer.id == android.R.id.mask) continue;
            layer.one.getOutline(out);
            if (!out.isEmpty()) return;
        }
    }

    private float reach() {
        if (radius >= 0) return radius;
        getHotspotBounds(box);
        return (float) Math.hypot(box.width(), box.height()) / 2;
    }

    public Rect getDirtyBounds() {
        Rect bounds = getBounds();
        if (!open()) return bounds;
        int far = (int) Math.ceil(reach());
        box.set(bounds.centerX() - far, bounds.centerY() - far, bounds.centerX() + far, bounds.centerY() + far);
        box.union(bounds);
        return box;
    }

    /** What the wave stays inside of: first the mask, and then the first layer that says what shape it has. */
    private void shape() {
        shaped = true;
        outline.setEmpty();
        Drawable mask = mask();
        if (mask != null) mask.getOutline(outline);
        else for (Layer layer : layers) if (layer.one != null && outline.isEmpty()) layer.one.getOutline(outline);
        shape.rewind();
        if (outline.petrelPath() != null) {
            shape.set(outline.petrelPath());
        } else {
            if (!outline.getRect(box)) box.set(mask != null ? mask.getBounds() : getBounds());
            round.set(box);
            corner = Math.min(Math.max(0, outline.getRadius()), Math.min(round.width(), round.height()) / 2);
        }
    }

    private void round(Canvas canvas, int color, float x, float y, float radius) {
        paint.setColor(color);
        canvas.drawCircle(x, y, radius, paint);
    }

    public void draw(Canvas canvas) {
        for (Layer layer : layers) if (layer.one != null && layer.id != android.R.id.mask) layer.one.draw(canvas);
        if (begun == 0 && over == 0) return;
        long now = SystemClock.uptimeMillis();
        float grown = begun == 0 ? 0 : Math.min(1, (float) (now - begun) / GROW);
        float there = begun == 0 ? 0 : left == 0 || now < left ? 1 : 1 - (float) (now - left) / GO;
        if (there <= 0) {
            begun = left = 0;
            there = 0;
        }
        if (there > 0 || over > 0) {
            int value = color.getColorForState(getState(), 0);
            // A full colour would hide what it lies over.
            int strong = Math.min(value >>> 24, 128);
            boolean open = open();
            if (!open && !shaped) shape();
            Rect bounds = getBounds();
            float soft = 1 - (1 - grown) * (1 - grown);
            int still = value & 0xffffff | Math.round(strong * over) << 24, wave = value & 0xffffff | Math.round(strong * there * (0.4f + 0.6f * soft)) << 24;
            if (open) {
                float x = bounds.exactCenterX(), y = bounds.exactCenterY(), far = reach();
                if (over > 0) round(canvas, still, x, y, far);
                if (there > 0) round(canvas, wave, fromX + (x - fromX) * soft, fromY + (y - fromY) * soft, far * (0.3f + 0.7f * soft));
            } else if (!shape.isEmpty()) {
                // A shape of its own only lights up.
                paint.setColor(still);
                if (over > 0) canvas.drawPath(shape, paint);
                paint.setColor(wave);
                if (there > 0) canvas.drawPath(shape, paint);
            } else {
                if (over > 0) {
                    paint.setColor(still);
                    canvas.drawRoundRect(round, corner, corner, paint);
                }
                if (there > 0) {
                    // A pool that begins below the finger and runs to the edges. It is always inside, so nothing has to be cut off.
                    float part = 0.25f + 0.75f * soft, x = Math.max(round.left, Math.min(round.right, fromX)), y = Math.max(round.top, Math.min(round.bottom, fromY));
                    pool.set(x + (round.left - x) * part, y + (round.top - y) * part, x + (round.right - x) * part, y + (round.bottom - y) * part);
                    float most = Math.min(pool.width(), pool.height()) / 2, turn = Math.min(most, corner + (most - corner) * (1 - soft));
                    paint.setColor(wave);
                    canvas.drawRoundRect(pool, turn, turn, paint);
                }
            }
        }
        if (begun != 0 && !ticking && (grown < 1 || left != 0)) {
            ticking = true;
            scheduleSelf(tick, now + 8);
        }
    }
}
