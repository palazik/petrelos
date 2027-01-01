// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Xfermode;
import android.util.AttributeSet;
import android.util.TypedValue;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** A box, an oval, a line or a ring, filled with a colour or with several, with a line around it. */
public class GradientDrawable extends Drawable {
    public static final int RECTANGLE = 0, OVAL = 1, LINE = 2, RING = 3, LINEAR_GRADIENT = 0, RADIAL_GRADIENT = 1, SWEEP_GRADIENT = 2;
    private static final int PIXELS = 0, FRACTION = 1, FRACTION_PARENT = 2;

    public enum Orientation { TOP_BOTTOM, TR_BL, RIGHT_LEFT, BR_TL, BOTTOM_TOP, BL_TR, LEFT_RIGHT, TL_BR }

    private static final int[] SHAPE = {android.R.attr.shape, android.R.attr.dither, android.R.attr.innerRadius, android.R.attr.innerRadiusRatio,
        android.R.attr.thickness, android.R.attr.thicknessRatio, android.R.attr.useLevel, android.R.attr.tint, android.R.attr.tintMode,
        android.R.attr.opticalInsetLeft, android.R.attr.opticalInsetTop, android.R.attr.opticalInsetRight, android.R.attr.opticalInsetBottom};
    private static final int[] SIZE = {android.R.attr.width, android.R.attr.height};
    private static final int[] GRADIENT = {android.R.attr.type, android.R.attr.angle, android.R.attr.startColor, android.R.attr.centerColor,
        android.R.attr.endColor, android.R.attr.centerX, android.R.attr.centerY, android.R.attr.gradientRadius, android.R.attr.useLevel};
    private static final int[] SOLID = {android.R.attr.color};
    private static final int[] STROKE = {android.R.attr.width, android.R.attr.color, android.R.attr.dashWidth, android.R.attr.dashGap};
    private static final int[] CORNERS = {android.R.attr.radius, android.R.attr.topLeftRadius, android.R.attr.topRightRadius,
        android.R.attr.bottomRightRadius, android.R.attr.bottomLeftRadius};
    private static final int[] PADDING = {android.R.attr.left, android.R.attr.top, android.R.attr.right, android.R.attr.bottom};

    private int shape, kind, width = -1, height = -1, innerRadius = -1, thickness = -1, strokeWidth = -1, strokeCap, radiusKind;
    private float innerRatio = 9, thickRatio = 3, centerX = 0.5f, centerY = 0.5f, gradientRadius = 0.5f, dashWidth, dashGap, radius;
    private float[] radii, positions;
    private int[] colors;
    private ColorStateList solid, strokeColor, tint;
    private Orientation way = Orientation.TOP_BOTTOM;
    private boolean useLevel, useRingLevel = true;
    private Rect padding;
    private PorterDuff.Mode mode = PorterDuff.Mode.SRC_IN;
    private PorterDuffColorFilter tinted;
    private ColorFilter filter;
    private int alpha = 255;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint stroke;
    private final RectF box = new RectF();
    private Path path;
    /** Whether the box, the colours and the path still have to be made for the bounds. */
    private boolean stale = true;

    public GradientDrawable() {}

    public GradientDrawable(Orientation orientation, int[] colors) {
        way = orientation;
        setColors(colors);
    }

    Drawable copy(Resources res) {
        GradientDrawable out = new GradientDrawable();
        out.shape = shape;
        out.kind = kind;
        out.width = width;
        out.height = height;
        out.innerRadius = innerRadius;
        out.thickness = thickness;
        out.strokeWidth = strokeWidth;
        out.strokeCap = strokeCap;
        out.radiusKind = radiusKind;
        out.innerRatio = innerRatio;
        out.thickRatio = thickRatio;
        out.centerX = centerX;
        out.centerY = centerY;
        out.gradientRadius = gradientRadius;
        out.dashWidth = dashWidth;
        out.dashGap = dashGap;
        out.radius = radius;
        out.radii = radii == null ? null : radii.clone();
        out.positions = positions;
        out.colors = colors;
        out.solid = solid;
        out.strokeColor = strokeColor;
        out.tint = tint;
        out.way = way;
        out.useLevel = useLevel;
        out.useRingLevel = useRingLevel;
        out.padding = padding;
        out.mode = mode;
        out.filter = filter;
        out.alpha = alpha;
        out.tinted = tint(tint, mode, getState());
        return out;
    }

    public ConstantState getConstantState() { return kept(); }

    private void changed() {
        own();
        stale = true;
        invalidateSelf();
    }

    public boolean getPadding(Rect out) {
        if (padding == null) return super.getPadding(out);
        out.set(padding);
        return true;
    }

    public void setPadding(int left, int top, int right, int bottom) {
        padding = new Rect(left, top, right, bottom);
        changed();
    }

    public void setCornerRadii(float[] radii) {
        this.radii = radii;
        if (radii == null) radius = 0;
        changed();
    }

    public float[] getCornerRadii() {
        if (radii == null) throw new NullPointerException();
        return radii.clone();
    }

    public void setCornerRadius(float radius) {
        this.radius = Math.max(0, radius);
        radii = null;
        changed();
    }

    public float getCornerRadius() { return radius; }
    public void setStroke(int width, int color) { setStroke(width, color, 0, 0); }
    public void setStroke(int width, ColorStateList color) { setStroke(width, color, 0, 0); }
    public void setStroke(int width, int color, float dashWidth, float dashGap) { setStroke(width, ColorStateList.valueOf(color), dashWidth, dashGap); }

    public void setStroke(int width, ColorStateList color, float dashWidth, float dashGap) {
        strokeWidth = width;
        strokeColor = color;
        this.dashWidth = dashWidth;
        this.dashGap = dashGap;
        changed();
    }

    public void setSize(int width, int height) {
        this.width = width;
        this.height = height;
        changed();
    }

    public void setShape(int shape) {
        this.shape = shape;
        changed();
    }

    public int getShape() { return shape; }

    public void setGradientType(int type) {
        kind = type;
        changed();
    }

    public int getGradientType() { return kind; }

    public void setGradientCenter(float x, float y) {
        centerX = x;
        centerY = y;
        changed();
    }

    public float getGradientCenterX() { return centerX; }
    public float getGradientCenterY() { return centerY; }

    public void setGradientRadius(float radius) {
        gradientRadius = radius;
        radiusKind = PIXELS;
        changed();
    }

    public float getGradientRadius() { return kind == RADIAL_GRADIENT ? radial(getBounds()) : 0; }

    public void setUseLevel(boolean on) {
        useLevel = on;
        changed();
    }

    public boolean getUseLevel() { return useLevel; }
    public Orientation getOrientation() { return way; }

    public void setOrientation(Orientation way) {
        this.way = way;
        changed();
    }

    public void setColors(int[] colors) { setColors(colors, null); }

    public void setColors(int[] colors, float[] offsets) {
        this.colors = colors;
        positions = offsets;
        solid = null;
        changed();
    }

    public int[] getColors() { return colors == null ? null : colors.clone(); }

    public void setColor(int color) { setColor(ColorStateList.valueOf(color)); }

    public void setColor(ColorStateList color) {
        solid = color;
        colors = null;
        changed();
    }

    public ColorStateList getColor() { return solid; }
    public void setAntiAlias(boolean on) { fill.setAntiAlias(on); }
    public void setInnerRadiusRatio(float ratio) { innerRatio = ratio; innerRadius = -1; changed(); }
    public float getInnerRadiusRatio() { return innerRatio; }
    public void setInnerRadius(int radius) { innerRadius = radius; changed(); }
    public int getInnerRadius() { return innerRadius; }
    public void setThicknessRatio(float ratio) { thickRatio = ratio; thickness = -1; changed(); }
    public float getThicknessRatio() { return thickRatio; }
    public void setThickness(int thickness) { this.thickness = thickness; changed(); }
    public int getThickness() { return thickness; }
    public int getStrokeCap() { return strokeCap; }
    public void setStrokeCap(int cap) { strokeCap = cap; changed(); }

    private int faded(int color) { return alpha == 255 ? color : color & 0xffffff | (color >>> 24) * (alpha + (alpha >> 7)) >> 8 << 24; }

    private void prepare() {
        stale = false;
        Rect bounds = getBounds();
        float edge = strokeWidth > 0 && strokeColor != null ? strokeWidth / 2f : 0;
        box.set(bounds.left + edge, bounds.top + edge, bounds.right - edge, bounds.bottom - edge);
        path = null;
        Shader shader = colors == null ? null : gradient();
        fill.setShader(shader);
        ColorFilter over = filter != null ? filter : tinted;
        fill.setColorFilter(over);
        if (edge > 0) {
            if (stroke == null) {
                stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
                stroke.setStyle(Paint.Style.STROKE);
            }
            stroke.setStrokeWidth(strokeWidth);
            stroke.setColorFilter(over);
            stroke.setStrokeCap(Paint.Cap.values()[strokeCap]);
            stroke.setPathEffect(dashWidth > 0 ? new DashPathEffect(new float[] {dashWidth, dashGap}, 0) : null);
        }
        if (shape == RECTANGLE && radii != null) {
            float[] fit = radii.clone();
            path = new Path();
            path.addRoundRect(box, fit, Path.Direction.CW);
        } else if (shape == RING) {
            path = ring(bounds);
        }
    }

    private float radial(Rect bounds) {
        if (radiusKind == FRACTION) return gradientRadius * Math.min(width >= 0 ? width : bounds.width(), height >= 0 ? height : bounds.height());
        return radiusKind == FRACTION_PARENT ? gradientRadius * Math.min(bounds.width(), bounds.height()) : gradientRadius;
    }

    private Shader gradient() {
        int[] colors = this.colors;
        if (colors.length == 0) return null;
        if (colors.length == 1) colors = new int[] {colors[0], colors[0]};
        float part = useLevel ? getLevel() / 10000f : 1, l = box.left, t = box.top, r = box.right, b = box.bottom;
        if (kind == RADIAL_GRADIENT) {
            float far = radial(getBounds()) * part;
            return new RadialGradient(l + (r - l) * centerX, t + (b - t) * centerY, far > 0 ? far : 0.001f, colors, positions, Shader.TileMode.CLAMP);
        }
        if (kind == SWEEP_GRADIENT) {
            int[] around = colors;
            float[] places = positions;
            if (useLevel) {
                // Only so far around as the level says, and then the last colour.
                int n = colors.length;
                around = java.util.Arrays.copyOf(colors, n + 1);
                around[n] = colors[n - 1];
                places = new float[n + 1];
                for (int i = 0; i < n; i++) places[i] = i * part / (n - 1);
                places[n] = 1;
            }
            return new SweepGradient(l + (r - l) * centerX, t + (b - t) * centerY, around, places);
        }
        float x = l, y = t, x2 = l, y2 = t, w = part * (r - l), h = part * (b - t);
        switch (way) {
            case TOP_BOTTOM: y2 = t + h; break;
            case TR_BL: x = r; x2 = r - w; y2 = t + h; break;
            case RIGHT_LEFT: x = r; x2 = r - w; break;
            case BR_TL: x = r; y = b; x2 = r - w; y2 = b - h; break;
            case BOTTOM_TOP: y = b; y2 = b - h; break;
            case BL_TR: y = b; x2 = l + w; y2 = b - h; break;
            case LEFT_RIGHT: x2 = l + w; break;
            default: x2 = l + w; y2 = t + h;
        }
        return new LinearGradient(x, y, x2, y2, colors, positions, Shader.TileMode.CLAMP);
    }

    private Path ring(Rect bounds) {
        float sweep = useRingLevel && useLevel ? 360 * getLevel() / 10000f : 360;
        float x = bounds.exactCenterX(), y = bounds.exactCenterY();
        float thick = thickness >= 0 ? thickness : bounds.width() / thickRatio, in = innerRadius >= 0 ? innerRadius : bounds.width() / innerRatio, out = in + thick;
        Path path = new Path();
        if (sweep >= 360) {
            path.addCircle(x, y, out, Path.Direction.CW);
            path.addCircle(x, y, in, Path.Direction.CCW);
            return path;
        }
        if (sweep <= 0) return path;
        path.arcTo(new RectF(x - out, y - out, x + out, y + out), 0, sweep, true);
        path.arcTo(new RectF(x - in, y - in, x + in, y + in), sweep, -sweep, false);
        path.close();
        return path;
    }

    public void draw(Canvas canvas) {
        if (stale) prepare();
        if (box.isEmpty() && shape != LINE) return;
        int color = solid == null ? 0 : solid.getColorForState(getState(), 0);
        boolean filled = alpha > 0 && (colors != null || solid != null && (color >>> 24 != 0 || fill.getColorFilter() != null));
        int line = strokeWidth > 0 && strokeColor != null ? faded(strokeColor.getColorForState(getState(), 0)) : 0;
        boolean lined = line >>> 24 != 0;
        if (filled) fill.setColor(colors != null ? alpha << 24 : faded(color));
        if (lined) stroke.setColor(line);
        if (shape == RECTANGLE && path == null) {
            float round = radius <= 0 ? 0 : Math.min(radius, Math.min(box.width(), box.height()) / 2);
            if (filled) canvas.drawRoundRect(box, round, round, fill);
            if (lined) canvas.drawRoundRect(box, round, round, stroke);
        } else if (shape == OVAL) {
            if (filled) canvas.drawOval(box, fill);
            if (lined) canvas.drawOval(box, stroke);
        } else if (shape == LINE) {
            if (lined) canvas.drawLine(box.left, box.centerY(), box.right, box.centerY(), stroke);
        } else {
            if (filled) canvas.drawPath(path, fill);
            if (lined) canvas.drawPath(path, stroke);
        }
    }

    public void setXfermode(Xfermode mode) { fill.setXfermode(mode); invalidateSelf(); }

    protected boolean onStateChange(int[] state) {
        if (!isStateful()) return false;
        if (tint != null && tint.isStateful()) {
            tinted = tint(tint, mode, state);
            stale = true;
        }
        invalidateSelf();
        return true;
    }

    public boolean isStateful() { return solid != null && solid.isStateful() || strokeColor != null && strokeColor.isStateful() || tint != null && tint.isStateful(); }

    public void setAlpha(int alpha) {
        if (this.alpha == alpha) return;
        own();
        this.alpha = alpha;
        invalidateSelf();
    }

    public int getAlpha() { return alpha; }
    public void setDither(boolean on) { fill.setDither(on); }
    public ColorFilter getColorFilter() { return filter; }

    public void setColorFilter(ColorFilter filter) {
        if (this.filter == filter) return;
        this.filter = filter;
        changed();
    }

    public void setTintList(ColorStateList tint) {
        this.tint = tint;
        tinted = tint(tint, mode, getState());
        changed();
    }

    public void setTintMode(PorterDuff.Mode mode) {
        this.mode = mode;
        tinted = tint(tint, mode, getState());
        changed();
    }

    public int getOpacity() {
        boolean full = alpha == 255 && shape == RECTANGLE && radius == 0 && radii == null && filter == null && tint == null;
        if (full && solid != null) full = solid.isOpaque();
        else if (full && colors != null) for (int one : colors) full &= one >>> 24 == 255;
        else full = false;
        return full ? PixelFormat.OPAQUE : PixelFormat.TRANSLUCENT;
    }

    protected void onBoundsChange(Rect bounds) { stale = true; }

    protected boolean onLevelChange(int level) {
        if (!useLevel) return false;
        stale = true;
        invalidateSelf();
        return true;
    }

    public int getIntrinsicWidth() { return width; }
    public int getIntrinsicHeight() { return height; }

    public void getOutline(Outline outline) {
        Rect bounds = getBounds();
        float see = colors != null || solid != null && solid.isOpaque() ? alpha / 255f : 0;
        if (shape == OVAL) {
            outline.setOval(bounds);
        } else if (shape == RECTANGLE) {
            if (radii != null) {
                if (stale) prepare();
                outline.setConvexPath(path);
            } else {
                outline.setRoundRect(bounds, radius <= 0 ? 0 : Math.min(radius, Math.min(bounds.width(), bounds.height()) / 2f));
            }
        } else if (shape == LINE) {
            int half = Math.max(1, strokeWidth) / 2;
            outline.setRect(bounds.left, bounds.centerY() - half, bounds.right, bounds.centerY() + half);
        } else {
            see = 0;
        }
        outline.setAlpha(see);
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        TypedArray a = obtainAttributes(res, theme, set, SHAPE);
        shape = a.getInt(0, shape);
        if (shape == RING) {
            innerRadius = a.getDimensionPixelSize(2, innerRadius);
            if (innerRadius == -1) innerRatio = a.getFloat(3, innerRatio);
            thickness = a.getDimensionPixelSize(4, thickness);
            if (thickness == -1) thickRatio = a.getFloat(5, thickRatio);
            useRingLevel = a.getBoolean(6, useRingLevel);
            useLevel = useRingLevel;
        }
        if (a.hasValue(7)) tint = a.getColorStateList(7);
        mode = parseTintMode(a.getInt(8, -1), mode);
        a.recycle();
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) part(res, parser, set, theme);
        tinted = tint(tint, mode, getState());
        stale = true;
    }

    private void part(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException {
        TypedArray a;
        switch (parser.getName()) {
            case "size":
                a = obtainAttributes(res, theme, set, SIZE);
                width = a.getDimensionPixelSize(0, width);
                height = a.getDimensionPixelSize(1, height);
                break;
            case "gradient":
                a = obtainAttributes(res, theme, set, GRADIENT);
                gradient(a, parser);
                break;
            case "solid":
                a = obtainAttributes(res, theme, set, SOLID);
                if (a.hasValue(0)) {
                    solid = a.getColorStateList(0);
                    colors = null;
                }
                break;
            case "stroke":
                a = obtainAttributes(res, theme, set, STROKE);
                strokeWidth = a.getDimensionPixelSize(0, Math.max(0, strokeWidth));
                if (a.hasValue(1)) strokeColor = a.getColorStateList(1);
                dashWidth = a.getDimension(2, dashWidth);
                dashGap = a.getDimension(3, dashGap);
                break;
            case "corners":
                a = obtainAttributes(res, theme, set, CORNERS);
                radius = a.getDimensionPixelSize(0, (int) radius);
                int tl = a.getDimensionPixelSize(1, (int) radius), tr = a.getDimensionPixelSize(2, (int) radius);
                int br = a.getDimensionPixelSize(3, (int) radius), bl = a.getDimensionPixelSize(4, (int) radius);
                if (tl != radius || tr != radius || br != radius || bl != radius) radii = new float[] {tl, tl, tr, tr, br, br, bl, bl};
                break;
            case "padding":
                a = obtainAttributes(res, theme, set, PADDING);
                padding = new Rect(a.getDimensionPixelOffset(0, 0), a.getDimensionPixelOffset(1, 0), a.getDimensionPixelOffset(2, 0), a.getDimensionPixelOffset(3, 0));
                break;
            default:
                android.util.Log.w("drawable", "Bad element under <shape>: " + parser.getName());
                return;
        }
        a.recycle();
    }

    private static float part(TypedArray a, int index, float or) {
        TypedValue value = a.peekValue(index);
        return value == null ? or : value.type == TypedValue.TYPE_FRACTION ? value.getFraction(1, 1) : value.getFloat();
    }

    private void gradient(TypedArray a, XmlPullParser parser) throws XmlPullParserException {
        kind = a.getInt(0, kind);
        centerX = part(a, 5, centerX);
        centerY = part(a, 6, centerY);
        useLevel = a.getBoolean(8, useLevel);
        int start = a.getColor(2, 0), end = a.getColor(4, 0);
        solid = null;
        if (a.hasValue(3)) {
            colors = new int[] {start, a.getColor(3, 0), end};
            // The middle one is where the centre is, if that is not in the middle.
            positions = new float[] {0, centerX != 0.5f ? centerX : centerY, 1};
        } else {
            colors = new int[] {start, end};
            positions = null;
        }
        if (kind == LINEAR_GRADIENT && a.hasValue(1)) {
            int angle = ((int) a.getFloat(1, 0) % 360 + 360) % 360;
            if (angle % 45 != 0) throw new XmlPullParserException(parser.getPositionDescription() + "<gradient> tag requires 'angle' attribute to be a multiple of 45");
            Orientation[] ways = {Orientation.LEFT_RIGHT, Orientation.BL_TR, Orientation.BOTTOM_TOP, Orientation.BR_TL, Orientation.RIGHT_LEFT, Orientation.TR_BL,
                Orientation.TOP_BOTTOM, Orientation.TL_BR};
            way = ways[angle / 45];
        } else if (kind == LINEAR_GRADIENT) {
            way = Orientation.LEFT_RIGHT;
        }
        TypedValue far = a.peekValue(7);
        if (far == null) {
            if (kind == RADIAL_GRADIENT) throw new XmlPullParserException(parser.getPositionDescription() + "<gradient> tag requires 'gradientRadius' attribute with radial type");
        } else if (far.type == TypedValue.TYPE_FRACTION) {
            gradientRadius = far.getFraction(1, 1);
            radiusKind = far.getComplexUnit() == TypedValue.COMPLEX_UNIT_FRACTION_PARENT ? FRACTION_PARENT : FRACTION;
        } else {
            gradientRadius = far.type == TypedValue.TYPE_DIMENSION ? far.getDimension(a.getResources().getDisplayMetrics()) : far.getFloat();
            radiusKind = PIXELS;
        }
    }
}
