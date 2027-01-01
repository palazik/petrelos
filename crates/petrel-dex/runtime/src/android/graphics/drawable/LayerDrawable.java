// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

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
import android.view.Gravity;
import java.io.IOException;
import java.util.Arrays;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Several drawables on top of each other. */
public class LayerDrawable extends Drawable implements Drawable.Callback {
    public static final int PADDING_MODE_NEST = 0, PADDING_MODE_STACK = 1, INSET_UNDEFINED = Integer.MIN_VALUE;

    private static final int[] LOOK = {android.R.attr.paddingMode, android.R.attr.autoMirrored, android.R.attr.opacity, android.R.attr.paddingLeft,
        android.R.attr.paddingTop, android.R.attr.paddingRight, android.R.attr.paddingBottom, android.R.attr.paddingStart, android.R.attr.paddingEnd};
    private static final int[] ITEM = {android.R.attr.id, android.R.attr.drawable, android.R.attr.left, android.R.attr.top, android.R.attr.right,
        android.R.attr.bottom, android.R.attr.start, android.R.attr.end, android.R.attr.width, android.R.attr.height, android.R.attr.gravity};
    private static final int LEFT = 0, TOP = 1, RIGHT = 2, BOTTOM = 3, START = 4, END = 5;

    static final class Layer {
        Drawable one;
        ConstantState seen;
        int id = -1, width = -1, height = -1, gravity;
        final int[] inset = {0, 0, 0, 0, INSET_UNDEFINED, INSET_UNDEFINED};
        /** What it wants to keep free inside of itself. */
        final Rect padding = new Rect();

        int left(boolean turned) {
            int first = inset[turned ? END : START];
            return first == INSET_UNDEFINED ? inset[LEFT] : first;
        }

        int right(boolean turned) {
            int last = inset[turned ? START : END];
            return last == INSET_UNDEFINED ? inset[RIGHT] : last;
        }
    }

    Layer[] layers;
    private int mode, opacity;
    private boolean mirrored, changing;
    private final int[] padding = {-1, -1, -1, -1, INSET_UNDEFINED, INSET_UNDEFINED};
    private final Rect place = new Rect(), room = new Rect(), some = new Rect();
    private Rect spot;

    public LayerDrawable(Drawable[] all) {
        if (all == null) throw new IllegalArgumentException("layers must be non-null");
        layers = new Layer[all.length];
        for (int i = 0; i < all.length; i++) {
            layers[i] = new Layer();
            put(layers[i], all[i]);
        }
    }

    LayerDrawable() {
        layers = new Layer[0];
    }

    LayerDrawable fresh() { return new LayerDrawable(); }

    LayerDrawable copy(Resources res) {
        for (Layer layer : layers) if (layer.one != null && layer.one.getConstantState() == null) return null;
        LayerDrawable out = fresh();
        out.layers = new Layer[layers.length];
        for (int i = 0; i < layers.length; i++) {
            Layer from = layers[i], to = out.layers[i] = new Layer();
            to.id = from.id;
            to.width = from.width;
            to.height = from.height;
            to.gravity = from.gravity;
            System.arraycopy(from.inset, 0, to.inset, 0, 6);
            out.put(to, another(from.one, res));
        }
        out.mode = mode;
        out.opacity = opacity;
        out.mirrored = mirrored;
        System.arraycopy(padding, 0, out.padding, 0, 6);
        return out;
    }

    public ConstantState getConstantState() {
        for (Layer layer : layers) {
            ConstantState now = layer.one == null ? null : layer.one.getConstantState();
            if (now != layer.seen) own();
            layer.seen = now;
        }
        return kept();
    }

    private void put(Layer layer, Drawable one) {
        if (layer.one != null && layer.one != one) layer.one.setCallback(null);
        layer.one = one;
        if (one == null) return;
        one.setCallback(this);
        one.setLayoutDirection(getLayoutDirection());
        one.getPadding(layer.padding);
    }

    /** Something about the layers is different. */
    private void changed() {
        own();
        place();
        invalidateSelf();
    }

    private Layer add(Drawable one) {
        Layer layer = new Layer();
        put(layer, one);
        layers = Arrays.copyOf(layers, layers.length + 1);
        layers[layers.length - 1] = layer;
        return layer;
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        head(res, set, theme);
        items(res, parser, set, theme);
    }

    final void head(Resources res, AttributeSet set, Resources.Theme theme) {
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        mode = a.getInt(0, mode);
        mirrored = a.getBoolean(1, mirrored);
        opacity = a.getInt(2, opacity);
        for (int i = 0; i < 6; i++) padding[i] = a.getDimensionPixelOffset(i + 3, padding[i]);
        a.recycle();
    }

    final void items(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            if (!parser.getName().equals("item")) continue;
            Layer layer = new Layer();
            TypedArray a = obtainAttributes(res, theme, set, ITEM);
            layer.id = a.getResourceId(0, -1);
            Drawable one = a.hasValue(1) ? a.getDrawable(1) : null;
            for (int i = 0; i < 6; i++) layer.inset[i] = a.getDimensionPixelOffset(i + 2, layer.inset[i]);
            layer.width = a.getDimensionPixelSize(8, -1);
            layer.height = a.getDimensionPixelSize(9, -1);
            layer.gravity = a.getInt(10, 0);
            a.recycle();
            put(layer, one != null ? one : child(res, parser, set, theme, "item"));
            layers = Arrays.copyOf(layers, layers.length + 1);
            layers[layers.length - 1] = layer;
        }
        changed();
    }

    public int addLayer(Drawable one) {
        add(one);
        changed();
        return layers.length - 1;
    }

    public Drawable findDrawableByLayerId(int id) {
        for (int i = layers.length - 1; i >= 0; i--) if (layers[i].id == id) return layers[i].one;
        return null;
    }

    public void setId(int index, int id) { own(); layers[index].id = id; }
    public int getId(int index) { if (index >= layers.length) throw new IndexOutOfBoundsException(); return layers[index].id; }
    public int getNumberOfLayers() { return layers.length; }

    public boolean setDrawableByLayerId(int id, Drawable one) {
        int index = findIndexByLayerId(id);
        if (index < 0) return false;
        setDrawable(index, one);
        return true;
    }

    public int findIndexByLayerId(int id) {
        for (int i = layers.length - 1; i >= 0; i--) if (layers[i].id == id) return i;
        return -1;
    }

    public void setDrawable(int index, Drawable one) {
        if (index >= layers.length) throw new IndexOutOfBoundsException();
        Drawable old = layers[index].one;
        if (one != null && old != null) one.setBounds(old.getBounds());
        put(layers[index], one);
        if (one != null) {
            one.setVisible(isVisible(), true);
            one.setState(getState());
            one.setLevel(getLevel());
        }
        changed();
    }

    public Drawable getDrawable(int index) {
        if (index >= layers.length) throw new IndexOutOfBoundsException();
        return layers[index].one;
    }

    public void setLayerSize(int index, int width, int height) { layers[index].width = width; layers[index].height = height; changed(); }
    public void setLayerWidth(int index, int width) { layers[index].width = width; changed(); }
    public int getLayerWidth(int index) { return layers[index].width; }
    public void setLayerHeight(int index, int height) { layers[index].height = height; changed(); }
    public int getLayerHeight(int index) { return layers[index].height; }
    public void setLayerGravity(int index, int gravity) { layers[index].gravity = gravity; changed(); }
    public int getLayerGravity(int index) { return layers[index].gravity; }

    private void inset(int index, int side, int value) {
        layers[index].inset[side] = value;
        changed();
    }

    private void insets(int index, int left, int top, int right, int bottom, int start, int end) {
        int[] inset = layers[index].inset;
        inset[LEFT] = left;
        inset[TOP] = top;
        inset[RIGHT] = right;
        inset[BOTTOM] = bottom;
        inset[START] = start;
        inset[END] = end;
        changed();
    }

    public void setLayerInset(int index, int left, int top, int right, int bottom) { insets(index, left, top, right, bottom, INSET_UNDEFINED, INSET_UNDEFINED); }
    public void setLayerInsetRelative(int index, int start, int top, int end, int bottom) { insets(index, 0, top, 0, bottom, start, end); }
    public void setLayerInsetLeft(int index, int value) { inset(index, LEFT, value); }
    public int getLayerInsetLeft(int index) { return layers[index].inset[LEFT]; }
    public void setLayerInsetRight(int index, int value) { inset(index, RIGHT, value); }
    public int getLayerInsetRight(int index) { return layers[index].inset[RIGHT]; }
    public void setLayerInsetTop(int index, int value) { inset(index, TOP, value); }
    public int getLayerInsetTop(int index) { return layers[index].inset[TOP]; }
    public void setLayerInsetBottom(int index, int value) { inset(index, BOTTOM, value); }
    public int getLayerInsetBottom(int index) { return layers[index].inset[BOTTOM]; }
    public void setLayerInsetStart(int index, int value) { inset(index, START, value); }
    public int getLayerInsetStart(int index) { return layers[index].inset[START]; }
    public void setLayerInsetEnd(int index, int value) { inset(index, END, value); }
    public int getLayerInsetEnd(int index) { return layers[index].inset[END]; }

    public void setPaddingMode(int mode) {
        if (this.mode == mode) return;
        this.mode = mode;
        changed();
    }

    public int getPaddingMode() { return mode; }

    public void invalidateDrawable(Drawable who) { if (!changing) invalidateSelf(); }
    public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }
    public void draw(Canvas canvas) { for (Layer layer : layers) if (layer.one != null) layer.one.draw(canvas); }

    public int getChangingConfigurations() {
        int out = super.getChangingConfigurations();
        for (Layer layer : layers) if (layer.one != null) out |= layer.one.getChangingConfigurations();
        return out;
    }

    private boolean turned() { return getLayoutDirection() == 1; }

    public boolean getPadding(Rect out) {
        out.set(0, 0, 0, 0);
        for (Layer layer : layers) {
            if (layer.one == null) continue;
            layer.one.getPadding(layer.padding);
            Rect p = layer.padding;
            if (mode == PADDING_MODE_NEST) out.set(out.left + p.left, out.top + p.top, out.right + p.right, out.bottom + p.bottom);
            else out.set(Math.max(out.left, p.left), Math.max(out.top, p.top), Math.max(out.right, p.right), Math.max(out.bottom, p.bottom));
        }
        int first = padding[turned() ? END : START], last = padding[turned() ? START : END];
        if (first >= 0) out.left = first;
        else if (padding[LEFT] >= 0) out.left = padding[LEFT];
        if (last >= 0) out.right = last;
        else if (padding[RIGHT] >= 0) out.right = padding[RIGHT];
        if (padding[TOP] >= 0) out.top = padding[TOP];
        if (padding[BOTTOM] >= 0) out.bottom = padding[BOTTOM];
        return (out.left | out.top | out.right | out.bottom) != 0;
    }

    private void padding(int left, int top, int right, int bottom, int start, int end) {
        own();
        padding[LEFT] = left;
        padding[TOP] = top;
        padding[RIGHT] = right;
        padding[BOTTOM] = bottom;
        padding[START] = start;
        padding[END] = end;
    }

    public void setPadding(int left, int top, int right, int bottom) { padding(left, top, right, bottom, INSET_UNDEFINED, INSET_UNDEFINED); }
    public void setPaddingRelative(int start, int top, int end, int bottom) { padding(-1, top, -1, bottom, start, end); }
    public int getLeftPadding() { return padding[LEFT]; }
    public int getRightPadding() { return padding[RIGHT]; }
    public int getStartPadding() { return padding[START]; }
    public int getEndPadding() { return padding[END]; }
    public int getTopPadding() { return padding[TOP]; }
    public int getBottomPadding() { return padding[BOTTOM]; }

    public void getOutline(Outline outline) {
        for (Layer layer : layers) {
            if (layer.one == null) continue;
            layer.one.getOutline(outline);
            if (!outline.isEmpty()) return;
        }
    }

    public void setHotspot(float x, float y) { for (Layer layer : layers) if (layer.one != null) layer.one.setHotspot(x, y); }

    public void setHotspotBounds(int left, int top, int right, int bottom) {
        for (Layer layer : layers) if (layer.one != null) layer.one.setHotspotBounds(left, top, right, bottom);
        if (spot == null) spot = new Rect();
        spot.set(left, top, right, bottom);
    }

    public void getHotspotBounds(Rect out) { out.set(spot == null ? getBounds() : spot); }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        for (Layer layer : layers) if (layer.one != null) layer.one.setVisible(visible, restart);
        return changed;
    }

    public void setDither(boolean on) { for (Layer layer : layers) if (layer.one != null) layer.one.setDither(on); }

    public void setAlpha(int alpha) {
        changing = true;
        for (Layer layer : layers) if (layer.one != null) layer.one.setAlpha(alpha);
        changing = false;
        invalidateSelf();
    }

    public int getAlpha() {
        for (Layer layer : layers) if (layer.one != null) return layer.one.getAlpha();
        return super.getAlpha();
    }

    public void setColorFilter(ColorFilter filter) { for (Layer layer : layers) if (layer.one != null) layer.one.setColorFilter(filter); }
    public void setTintList(ColorStateList tint) { for (Layer layer : layers) if (layer.one != null) layer.one.setTintList(tint); }
    public void setTintMode(PorterDuff.Mode mode) { for (Layer layer : layers) if (layer.one != null) layer.one.setTintMode(mode); }
    public void setOpacity(int opacity) { this.opacity = opacity; }

    public int getOpacity() {
        if (opacity != PixelFormat.UNKNOWN) return opacity;
        int out = PixelFormat.TRANSPARENT;
        for (Layer layer : layers) if (layer.one != null) out = resolveOpacity(out, layer.one.getOpacity());
        return out;
    }

    public void setAutoMirrored(boolean on) {
        own();
        mirrored = on;
        for (Layer layer : layers) if (layer.one != null) layer.one.setAutoMirrored(on);
    }

    public boolean isAutoMirrored() { return mirrored; }
    public void jumpToCurrentState() { for (Layer layer : layers) if (layer.one != null) layer.one.jumpToCurrentState(); }

    public boolean isStateful() {
        for (Layer layer : layers) if (layer.one != null && layer.one.isStateful()) return true;
        return false;
    }

    public boolean hasFocusStateSpecified() {
        for (Layer layer : layers) if (layer.one != null && layer.one.hasFocusStateSpecified()) return true;
        return false;
    }

    protected boolean onStateChange(int[] state) {
        boolean changed = false;
        for (Layer layer : layers) {
            if (layer.one != null && layer.one.isStateful() && layer.one.setState(state)) changed = true;
        }
        if (changed) place();
        return changed;
    }

    protected boolean onLevelChange(int level) {
        boolean changed = false;
        for (Layer layer : layers) if (layer.one != null && layer.one.setLevel(level)) changed = true;
        if (changed) place();
        return changed;
    }

    protected void onBoundsChange(Rect bounds) { place(); }

    /** Gives every layer its place. */
    private void place() {
        boolean turned = turned(), nest = mode == PADDING_MODE_NEST;
        Rect box = getBounds();
        int l = 0, t = 0, r = 0, b = 0;
        changing = true;
        for (Layer layer : layers) {
            if (layer.one == null) continue;
            room.set(box.left + layer.left(turned) + l, box.top + layer.inset[TOP] + t, box.right - layer.right(turned) - r, box.bottom - layer.inset[BOTTOM] - b);
            int w = layer.width, h = layer.height, gravity = layer.gravity;
            if (w < 0 && h < 0 && gravity == 0) {
                place.set(room);
            } else {
                int inW = layer.one.getIntrinsicWidth(), inH = layer.one.getIntrinsicHeight();
                boolean across = (gravity & Gravity.HORIZONTAL_GRAVITY_MASK) != 0, down = (gravity & Gravity.VERTICAL_GRAVITY_MASK) != 0;
                if (!across) gravity |= w < 0 ? Gravity.FILL_HORIZONTAL : Gravity.START;
                if (!down) gravity |= h < 0 ? Gravity.FILL_VERTICAL : Gravity.TOP;
                if (w < 0) w = inW;
                if (h < 0) h = inH;
                if (w < 0) gravity |= Gravity.FILL_HORIZONTAL;
                if (h < 0) gravity |= Gravity.FILL_VERTICAL;
                Gravity.apply(gravity, w, h, room, place, getLayoutDirection());
            }
            layer.one.setBounds(place);
            if (nest) {
                layer.one.getPadding(some);
                l += some.left;
                t += some.top;
                r += some.right;
                b += some.bottom;
            }
        }
        changing = false;
    }

    private int whole(boolean across) {
        boolean turned = turned(), nest = mode == PADDING_MODE_NEST;
        int out = -1, free = 0;
        for (Layer layer : layers) {
            if (layer.one == null) continue;
            int inset = across ? layer.left(turned) + layer.right(turned) : layer.inset[TOP] + layer.inset[BOTTOM];
            int size = across ? layer.width : layer.height;
            if (size < 0) size = across ? layer.one.getIntrinsicWidth() : layer.one.getIntrinsicHeight();
            if (size >= 0) out = Math.max(out, size + inset + free);
            if (nest) {
                layer.one.getPadding(some);
                free += across ? some.left + some.right : some.top + some.bottom;
            }
        }
        return out;
    }

    public int getIntrinsicWidth() { return whole(true); }
    public int getIntrinsicHeight() { return whole(false); }

    public boolean onLayoutDirectionChanged(int direction) {
        boolean changed = false;
        for (Layer layer : layers) changed |= layer.one != null && layer.one.setLayoutDirection(direction);
        place();
        return changed;
    }

    public Drawable mutate() {
        for (Layer layer : layers) if (layer.one != null) layer.one.mutate();
        return super.mutate();
    }
}
