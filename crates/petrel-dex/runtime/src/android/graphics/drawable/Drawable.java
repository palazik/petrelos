// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.NinePatch;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.Region;
import android.graphics.Xfermode;
import android.util.AttributeSet;
import android.util.StateSet;
import android.util.TypedValue;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Something that can be drawn into a box. Each of them has its values for itself. What `getConstantState` gives is a
 * copy of them, and stays the same one until something is changed, so that two can be compared by it.
 */
public abstract class Drawable {
    public interface Callback {
        void invalidateDrawable(Drawable who);
        void scheduleDrawable(Drawable who, Runnable what, long when);
        void unscheduleDrawable(Drawable who, Runnable what);
    }

    public abstract static class ConstantState {
        public abstract Drawable newDrawable();
        public Drawable newDrawable(Resources res) { return newDrawable(); }
        public Drawable newDrawable(Resources res, Resources.Theme theme) { return newDrawable(res); }
        public abstract int getChangingConfigurations();
        public boolean canApplyTheme() { return false; }
    }

    /** Makes more of a drawable that nobody else has. */
    private static final class Kept extends ConstantState {
        private final Drawable model;

        Kept(Drawable model) {
            this.model = model;
        }

        public Drawable newDrawable() { return newDrawable(null); }
        public int getChangingConfigurations() { return model.changes; }

        public Drawable newDrawable(Resources res) {
            Drawable out = model.copy(res);
            out.changes = model.changes;
            out.from = this;
            return out;
        }
    }

    private static final Rect NOWHERE = new Rect();
    static final int[] PLAIN = {};

    private int[] state = StateSet.WILD_CARD;
    private Rect bounds = NOWHERE;
    private Callback callback;
    private boolean visible = true;
    private int level, direction;
    private int changes;
    /** What this was made from, as long as it is still the same. */
    ConstantState from;

    public abstract void draw(Canvas canvas);

    public void setBounds(int left, int top, int right, int bottom) {
        Rect old = bounds;
        if (old == NOWHERE) old = bounds = new Rect();
        if (old.left == left && old.top == top && old.right == right && old.bottom == bottom) return;
        if (!old.isEmpty()) invalidateSelf();
        bounds.set(left, top, right, bottom);
        onBoundsChange(bounds);
    }

    public void setBounds(Rect bounds) { setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom); }
    public final void copyBounds(Rect out) { out.set(bounds); }
    public final Rect copyBounds() { return new Rect(bounds); }

    public final Rect getBounds() {
        if (bounds == NOWHERE) bounds = new Rect();
        return bounds;
    }

    public Rect getDirtyBounds() { return getBounds(); }
    public void setChangingConfigurations(int configs) { changes = configs; }
    public int getChangingConfigurations() { return changes; }
    @Deprecated
    public void setDither(boolean on) {}
    public void setFilterBitmap(boolean on) {}
    public boolean isFilterBitmap() { return false; }
    public final void setCallback(Callback callback) { this.callback = callback; }
    public Callback getCallback() { return callback; }
    public void invalidateSelf() { if (callback != null) callback.invalidateDrawable(this); }
    public void scheduleSelf(Runnable what, long when) { if (callback != null) callback.scheduleDrawable(this, what, when); }
    public void unscheduleSelf(Runnable what) { if (callback != null) callback.unscheduleDrawable(this, what); }
    public int getLayoutDirection() { return direction; }

    public final boolean setLayoutDirection(int direction) {
        if (this.direction == direction) return false;
        this.direction = direction;
        return onLayoutDirectionChanged(direction);
    }

    public boolean onLayoutDirectionChanged(int direction) { return false; }
    public abstract void setAlpha(int alpha);
    public int getAlpha() { return 255; }
    public void setXfermode(Xfermode mode) {}
    public abstract void setColorFilter(ColorFilter filter);

    @Deprecated
    public void setColorFilter(int color, PorterDuff.Mode mode) {
        PorterDuffColorFilter now = getColorFilter() instanceof PorterDuffColorFilter ? (PorterDuffColorFilter) getColorFilter() : null;
        PorterDuffColorFilter next = new PorterDuffColorFilter(color, mode);
        if (!next.equals(now)) setColorFilter(next);
    }

    public void setTint(int color) { setTintList(ColorStateList.valueOf(color)); }
    public void setTintList(ColorStateList tint) {}
    public void setTintMode(PorterDuff.Mode mode) {}
    public void setTintBlendMode(BlendMode mode) { setTintMode(mode == null ? PorterDuff.Mode.SRC_IN : mode.petrelMode()); }
    public ColorFilter getColorFilter() { return null; }
    public void clearColorFilter() { setColorFilter(null); }
    public void setHotspot(float x, float y) {}
    public void setHotspotBounds(int left, int top, int right, int bottom) {}
    public void getHotspotBounds(Rect out) { out.set(getBounds()); }
    public boolean isProjected() { return false; }
    public boolean isStateful() { return false; }
    public boolean hasFocusStateSpecified() { return false; }

    public boolean setState(int[] state) {
        if (this.state == state || Arrays.equals(this.state, state)) return false;
        this.state = state;
        return onStateChange(state);
    }

    public int[] getState() { return state; }
    public void jumpToCurrentState() {}
    public Drawable getCurrent() { return this; }

    public final boolean setLevel(int level) {
        if (this.level == level) return false;
        this.level = level;
        return onLevelChange(level);
    }

    public final int getLevel() { return level; }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = this.visible != visible;
        if (changed) {
            this.visible = visible;
            invalidateSelf();
        }
        return changed;
    }

    public final boolean isVisible() { return visible; }
    public void setAutoMirrored(boolean on) {}
    public boolean isAutoMirrored() { return false; }
    public void applyTheme(Resources.Theme theme) {}
    public boolean canApplyTheme() { return false; }
    @Deprecated
    public abstract int getOpacity();

    /** The less certain of two. */
    public static int resolveOpacity(int a, int b) {
        if (a == b) return a;
        if (a == PixelFormat.UNKNOWN || b == PixelFormat.UNKNOWN) return PixelFormat.UNKNOWN;
        if (a == PixelFormat.TRANSLUCENT || b == PixelFormat.TRANSLUCENT) return PixelFormat.TRANSLUCENT;
        return a == PixelFormat.TRANSPARENT || b == PixelFormat.TRANSPARENT ? PixelFormat.TRANSPARENT : PixelFormat.OPAQUE;
    }

    static int opacity(int alpha) { return alpha == 255 ? PixelFormat.OPAQUE : alpha == 0 ? PixelFormat.TRANSPARENT : PixelFormat.TRANSLUCENT; }
    public Region getTransparentRegion() { return null; }
    protected boolean onStateChange(int[] state) { return false; }
    protected boolean onLevelChange(int level) { return false; }
    protected void onBoundsChange(Rect bounds) {}
    public int getIntrinsicWidth() { return -1; }
    public int getIntrinsicHeight() { return -1; }
    public int getMinimumWidth() { return Math.max(0, getIntrinsicWidth()); }
    public int getMinimumHeight() { return Math.max(0, getIntrinsicHeight()); }

    public boolean getPadding(Rect padding) {
        padding.set(0, 0, 0, 0);
        return false;
    }

    public Insets getOpticalInsets() { return Insets.NONE; }

    public void getOutline(Outline outline) {
        outline.setRect(getBounds());
        outline.setAlpha(0);
    }

    /** Here nothing is shared, so there is nothing to make one's own. */
    public Drawable mutate() {
        own();
        return this;
    }

    public void clearMutated() {}
    public ConstantState getConstantState() { return null; }

    /** What our own drawables give as their state. */
    final ConstantState kept() {
        if (from == null) {
            Drawable model = copy(null);
            if (model == null) return null;
            model.changes = changes;
            from = new Kept(model);
        }
        return from;
    }

    /** Something is different from what this was made from. */
    final void own() { from = null; }

    /** Another one with the same values, or null if there cannot be one. */
    Drawable copy(Resources res) { return null; }

    static PorterDuffColorFilter tint(ColorStateList tint, PorterDuff.Mode mode, int[] state) {
        return tint == null || mode == null ? null : new PorterDuffColorFilter(tint.getColorForState(state, 0), mode);
    }

    /** What a drawable inside of another one may become, and a new one if it can be had. */
    static Drawable another(Drawable one, Resources res) {
        ConstantState state = one == null ? null : one.getConstantState();
        return state == null ? one : res == null ? state.newDrawable() : state.newDrawable(res);
    }

    public static Drawable createFromStream(InputStream in, String name) { return createFromResourceStream(null, null, in, name, null); }
    public static Drawable createFromResourceStream(Resources res, TypedValue value, InputStream in, String name) { return createFromResourceStream(res, value, in, name, null); }

    public static Drawable createFromResourceStream(Resources res, TypedValue value, InputStream in, String name, BitmapFactory.Options options) {
        if (in == null) return null;
        Rect padding = new Rect();
        Bitmap picture = BitmapFactory.decodeStream(in, padding, options);
        return picture == null ? null : of(res, picture);
    }

    static Drawable of(Resources res, Bitmap picture) {
        byte[] chunk = picture.getNinePatchChunk();
        return NinePatch.isNinePatchChunk(chunk) ? new NinePatchDrawable(res, picture, chunk, null, null) : new BitmapDrawable(res, picture);
    }

    public static Drawable createFromPath(String path) {
        Bitmap picture = path == null ? null : BitmapFactory.decodeFile(path);
        return picture == null ? null : of(null, picture);
    }

    public static Drawable createFromXml(Resources res, XmlPullParser parser) throws XmlPullParserException, IOException { return createFromXml(res, parser, null); }

    public static Drawable createFromXml(Resources res, XmlPullParser parser, Resources.Theme theme) throws XmlPullParserException, IOException {
        AttributeSet set = android.util.Xml.asAttributeSet(parser);
        int type = parser.getEventType();
        while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = parser.next();
        if (type != XmlPullParser.START_TAG) throw new XmlPullParserException("No start tag found");
        Drawable out = createFromXmlInner(res, parser, set, theme);
        if (out == null) throw new RuntimeException("Unknown initial tag: " + parser.getName());
        return out;
    }

    public static Drawable createFromXmlInner(Resources res, XmlPullParser parser, AttributeSet set) throws XmlPullParserException, IOException {
        return createFromXmlInner(res, parser, set, null);
    }

    public static Drawable createFromXmlInner(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        String name = parser.getName();
        if (name.equals("drawable")) {
            name = set.getAttributeValue(null, "class");
            if (name == null) throw new android.view.InflateException("<drawable> tag must specify class attribute");
        }
        Drawable out = named(name);
        if (out == null) {
            try {
                ClassLoader loader = Thread.currentThread().getContextClassLoader();
                out = (Drawable) Class.forName(name, true, loader == null ? Drawable.class.getClassLoader() : loader).newInstance();
            } catch (ReflectiveOperationException | ClassCastException error) {
                throw new android.view.InflateException(parser.getPositionDescription() + ": Error inflating class " + name, error);
            }
        }
        out.inflate(res, parser, set, theme);
        return out;
    }

    private static Drawable named(String tag) {
        switch (tag) {
            case "selector": return new StateListDrawable();
            case "animated-selector": return new AnimatedStateListDrawable();
            case "level-list": return new LevelListDrawable();
            case "layer-list": return new LayerDrawable();
            case "transition": return new TransitionDrawable();
            case "ripple": return new RippleDrawable();
            case "adaptive-icon": return new AdaptiveIconDrawable();
            case "color": return new ColorDrawable();
            case "shape": return new GradientDrawable();
            case "vector": return new VectorDrawable();
            case "animated-vector": return new AnimatedVectorDrawable();
            case "scale": return new ScaleDrawable();
            case "clip": return new ClipDrawable();
            case "rotate": return new RotateDrawable();
            case "animated-rotate": return new AnimatedRotateDrawable();
            case "animation-list": return new AnimationDrawable();
            case "inset": return new InsetDrawable();
            case "bitmap": return new BitmapDrawable();
            case "nine-patch": return new NinePatchDrawable();
            case "animated-image": return new AnimatedImageDrawable();
            default: return null;
        }
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set) throws XmlPullParserException, IOException { inflate(res, parser, set, null); }

    private static final int[] SEEN = {android.R.attr.visible};

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        TypedArray a = obtainAttributes(res, theme, set, SEEN);
        visible = a.getBoolean(0, visible);
        a.recycle();
    }

    protected static TypedArray obtainAttributes(Resources res, Resources.Theme theme, AttributeSet set, int[] attributes) {
        return theme == null ? res.obtainAttributes(set, attributes) : theme.obtainStyledAttributes(set, attributes, 0, 0);
    }

    /** What `tintMode` in XML stands for. */
    public static PorterDuff.Mode parseTintMode(int value, PorterDuff.Mode or) {
        switch (value) {
            case 3: return PorterDuff.Mode.SRC_OVER;
            case 5: return PorterDuff.Mode.SRC_IN;
            case 9: return PorterDuff.Mode.SRC_ATOP;
            case 14: return PorterDuff.Mode.MULTIPLY;
            case 15: return PorterDuff.Mode.SCREEN;
            case 16: return PorterDuff.Mode.ADD;
            default: return or;
        }
    }

    public static BlendMode parseBlendMode(int value, BlendMode or) {
        switch (value) {
            case 3: return BlendMode.SRC_OVER;
            case 5: return BlendMode.SRC_IN;
            case 9: return BlendMode.SRC_ATOP;
            case 14: return BlendMode.MODULATE;
            case 15: return BlendMode.SCREEN;
            case 16: return BlendMode.PLUS;
            default: return or;
        }
    }

    /** Goes to the next tag inside of the one that began at `depth` - 1, or gives false at its end. */
    static boolean inner(XmlPullParser parser, int depth) throws XmlPullParserException, IOException {
        for (int type; (type = parser.next()) != XmlPullParser.END_DOCUMENT; ) {
            if (type == XmlPullParser.END_TAG && parser.getDepth() < depth) return false;
            if (type == XmlPullParser.START_TAG && parser.getDepth() == depth) return true;
        }
        return false;
    }

    /** The drawable that stands inside of an XML tag. */
    static Drawable child(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme, String tag) throws XmlPullParserException, IOException {
        int type;
        do type = parser.next();
        while (type == XmlPullParser.TEXT);
        if (type != XmlPullParser.START_TAG) {
            throw new XmlPullParserException(parser.getPositionDescription() + ": <" + tag + "> tag requires a 'drawable' attribute or child tag defining a drawable");
        }
        return createFromXmlInner(res, parser, set, theme);
    }
}
