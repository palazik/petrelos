// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.util.TypedValue;
import java.io.IOException;
import java.util.ArrayList;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;
import petrel.PathData;
import petrel.Tunable;

/** Groups of paths from an XML file. They are made for the size they are shown at, and then only drawn. */
public class VectorDrawable extends Drawable {
    private static final int[] LOOK = {android.R.attr.name, android.R.attr.width, android.R.attr.height, android.R.attr.viewportWidth,
        android.R.attr.viewportHeight, android.R.attr.alpha, android.R.attr.autoMirrored, android.R.attr.tint, android.R.attr.tintMode};
    private static final int[] GROUP = {android.R.attr.name, android.R.attr.rotation, android.R.attr.pivotX, android.R.attr.pivotY,
        android.R.attr.scaleX, android.R.attr.scaleY, android.R.attr.translateX, android.R.attr.translateY};
    private static final int[] PATH = {android.R.attr.name, android.R.attr.pathData, android.R.attr.fillColor, android.R.attr.strokeColor,
        android.R.attr.strokeWidth, android.R.attr.strokeAlpha, android.R.attr.fillAlpha, android.R.attr.trimPathStart, android.R.attr.trimPathEnd,
        android.R.attr.trimPathOffset, android.R.attr.strokeLineCap, android.R.attr.strokeLineJoin, android.R.attr.strokeMiterLimit,
        android.R.attr.fillType};
    private static final int[] CLIP = {android.R.attr.name, android.R.attr.pathData};
    private static final int[] GRADIENT = {android.R.attr.type, android.R.attr.startX, android.R.attr.startY, android.R.attr.endX, android.R.attr.endY,
        android.R.attr.centerX, android.R.attr.centerY, android.R.attr.gradientRadius, android.R.attr.tileMode, android.R.attr.startColor,
        android.R.attr.centerColor, android.R.attr.endColor};
    private static final int[] STOP = {android.R.attr.offset, android.R.attr.color};

    /** A colour: one, one for each state, or several that go over into each other. */
    private static final class Ink {
        ColorStateList colors;
        int kind, tile;
        float[] where, offsets;
        int[] stops;

        Shader shader(Matrix matrix) {
            Shader.TileMode mode = tile == 1 ? Shader.TileMode.REPEAT : tile == 2 ? Shader.TileMode.MIRROR : Shader.TileMode.CLAMP;
            Shader out = kind == 1 ? new RadialGradient(where[4], where[5], Math.max(1e-6f, where[6]), stops, offsets, mode)
                : kind == 2 ? new SweepGradient(where[4], where[5], stops, offsets)
                : new LinearGradient(where[0], where[1], where[2], where[3], stops, offsets, mode);
            out.setLocalMatrix(matrix);
            return out;
        }

        int color(int[] state) { return colors == null ? 0xff000000 : colors.getColorForState(state, colors.getDefaultColor()); }
    }

    private abstract static class Part implements Tunable {
        String name;
        VectorDrawable of;

        abstract Part copy(VectorDrawable of);

        final <T extends Part> T from(T out, VectorDrawable of) {
            out.name = name;
            out.of = of;
            if (name != null) of.names.put(name, out);
            return out;
        }

        final void changed() {
            of.own();
            of.stale = true;
            of.invalidateSelf();
        }

        public void petrelTune(String name, int value) { petrelTune(name, (float) value); }
        public void petrelTune(String name, float value) {}
        public void petrelTune(String name, Object value) {}
        public Object petrelTuned(String name) { return null; }
    }

    private static final class Group extends Part {
        final ArrayList<Part> parts = new ArrayList<>();
        float rotation, pivotX, pivotY, scaleX = 1, scaleY = 1, moveX, moveY;
        boolean clips;

        Group copy(VectorDrawable of) {
            Group out = from(new Group(), of);
            out.rotation = rotation;
            out.pivotX = pivotX;
            out.pivotY = pivotY;
            out.scaleX = scaleX;
            out.scaleY = scaleY;
            out.moveX = moveX;
            out.moveY = moveY;
            out.clips = clips;
            for (Part part : parts) out.parts.add(part.copy(of));
            return out;
        }

        Matrix inside(Matrix outside) {
            if (rotation == 0 && scaleX == 1 && scaleY == 1 && moveX == 0 && moveY == 0) return outside;
            Matrix out = new Matrix();
            out.postTranslate(-pivotX, -pivotY);
            out.postScale(scaleX, scaleY);
            out.postRotate(rotation);
            out.postTranslate(moveX + pivotX, moveY + pivotY);
            out.postConcat(outside);
            return out;
        }

        public void petrelTune(String name, float value) {
            switch (name) {
                case "rotation": rotation = value; break;
                case "pivotX": pivotX = value; break;
                case "pivotY": pivotY = value; break;
                case "scaleX": scaleX = value; break;
                case "scaleY": scaleY = value; break;
                case "translateX": moveX = value; break;
                case "translateY": moveY = value; break;
                default: return;
            }
            changed();
        }

        public Object petrelTuned(String name) {
            switch (name) {
                case "rotation": return rotation;
                case "pivotX": return pivotX;
                case "pivotY": return pivotY;
                case "scaleX": return scaleX;
                case "scaleY": return scaleY;
                case "translateX": return moveX;
                case "translateY": return moveY;
                default: return null;
            }
        }
    }

    private static final class Line extends Part {
        boolean clip, round;
        String text;
        PathData data;
        Path plain;
        Ink fill, stroke;
        float width, strokeAlpha = 1, fillAlpha = 1, trimStart, trimEnd = 1, trimOffset, miter = 4;
        int cap, join;

        /** What is drawn at the size that is shown. */
        Path shown;
        Paint inside, outline;

        Line copy(VectorDrawable of) {
            Line out = from(new Line(), of);
            out.clip = clip;
            out.round = round;
            out.text = text;
            out.data = data;
            out.plain = plain;
            out.fill = fill;
            out.stroke = stroke;
            out.width = width;
            out.strokeAlpha = strokeAlpha;
            out.fillAlpha = fillAlpha;
            out.trimStart = trimStart;
            out.trimEnd = trimEnd;
            out.trimOffset = trimOffset;
            out.miter = miter;
            out.cap = cap;
            out.join = join;
            return out;
        }

        private Path path() {
            if (plain == null) {
                plain = data != null ? data.path() : text == null ? new Path() : Path.petrelParse(text);
                if (round) plain.setFillType(Path.FillType.EVEN_ODD);
            }
            if (trimStart == 0 && trimEnd == 1) return plain;
            PathMeasure measure = new PathMeasure(plain, false);
            float all = measure.getLength(), from = (trimStart + trimOffset) % 1 * all, to = (trimEnd + trimOffset) % 1 * all;
            Path out = new Path();
            if (from > to) {
                measure.getSegment(from, all, out, true);
                measure.getSegment(0, to, out, true);
            } else {
                measure.getSegment(from, to, out, true);
            }
            return out;
        }

        private static int faded(int color, float part) { return color & 0xffffff | Math.round((color >>> 24) * Math.max(0, Math.min(1, part))) << 24; }

        void prepare(Matrix matrix) {
            shown = new Path();
            path().transform(matrix, shown);
            shown.setFillType(round ? Path.FillType.EVEN_ODD : Path.FillType.WINDING);
            if (clip) return;
            float whole = of.alpha / 255f;
            inside = fill == null || fillAlpha == 0 ? null : paint(fill, fillAlpha * whole, matrix);
            outline = stroke == null || strokeAlpha == 0 || width == 0 ? null : paint(stroke, strokeAlpha * whole, matrix);
            if (outline == null) return;
            float[] m = new float[9];
            matrix.getValues(m);
            outline.setStyle(Paint.Style.STROKE);
            outline.setStrokeWidth(width * (float) Math.sqrt(Math.abs(m[0] * m[4] - m[1] * m[3])));
            outline.setStrokeCap(Paint.Cap.values()[cap]);
            outline.setStrokeJoin(join == 1 ? Paint.Join.ROUND : join == 2 ? Paint.Join.BEVEL : Paint.Join.MITER);
            outline.setStrokeMiter(miter);
        }

        private Paint paint(Ink ink, float part, Matrix matrix) {
            Paint out = new Paint();
            out.setAntiAlias(of.smooth);
            if (ink.stops != null) {
                out.setShader(ink.shader(matrix));
                out.setAlpha(Math.round(255 * part));
            } else {
                int color = faded(ink.color(of.getState()), part);
                if (color >>> 24 == 0) return null;
                out.setColor(color);
            }
            out.setColorFilter(of.filter != null ? of.filter : of.tinted);
            return out;
        }

        public void petrelTune(String name, float value) {
            switch (name) {
                case "strokeWidth": width = value; break;
                case "strokeAlpha": strokeAlpha = value; break;
                case "fillAlpha": fillAlpha = value; break;
                case "trimPathStart": trimStart = value; break;
                case "trimPathEnd": trimEnd = value; break;
                case "trimPathOffset": trimOffset = value; break;
                default: return;
            }
            changed();
        }

        public void petrelTune(String name, int value) {
            boolean in = name.equals("fillColor");
            if (!in && !name.equals("strokeColor")) {
                petrelTune(name, (float) value);
                return;
            }
            Ink ink = new Ink();
            ink.colors = ColorStateList.valueOf(value);
            if (in) fill = ink;
            else stroke = ink;
            changed();
        }

        public void petrelTune(String name, Object value) {
            if (!name.equals("pathData") || !(value instanceof PathData)) return;
            data = (PathData) value;
            plain = null;
            changed();
        }

        public Object petrelTuned(String name) {
            switch (name) {
                case "strokeWidth": return width;
                case "strokeAlpha": return strokeAlpha;
                case "fillAlpha": return fillAlpha;
                case "trimPathStart": return trimStart;
                case "trimPathEnd": return trimEnd;
                case "trimPathOffset": return trimOffset;
                case "fillColor": return fill == null ? 0 : fill.color(of.getState());
                case "strokeColor": return stroke == null ? 0 : stroke.color(of.getState());
                case "pathData": return data != null ? data : text == null ? null : PathData.parse(text);
                default: return null;
            }
        }
    }

    /** The whole, for an animation of its alpha. */
    private final Part whole = new Part() {
        Part copy(VectorDrawable of) { return null; }

        public void petrelTune(String name, float value) { if (name.equals("alpha")) setAlpha(Math.round(Math.max(0, Math.min(1, value)) * 255)); }
        public Object petrelTuned(String name) { return name.equals("alpha") ? (Object) (alpha / 255f) : null; }
    };

    private final java.util.HashMap<String, Object> names = new java.util.HashMap<>();
    private Group root = new Group();
    private String name;
    private float width, height, portWidth, portHeight;
    private int alpha = 255;
    private boolean mirrored, smooth = true, stale = true;
    private ColorStateList tint;
    private PorterDuff.Mode mode = PorterDuff.Mode.SRC_IN;
    private PorterDuffColorFilter tinted;
    private ColorFilter filter;
    private int wide = -1, high = -1;

    public VectorDrawable() {
        root.of = this;
    }

    VectorDrawable copy(Resources res) {
        VectorDrawable out = new VectorDrawable();
        out.root = root.copy(out);
        out.name(name);
        out.width = width;
        out.height = height;
        out.portWidth = portWidth;
        out.portHeight = portHeight;
        out.alpha = alpha;
        out.mirrored = mirrored;
        out.smooth = smooth;
        out.tint = tint;
        out.mode = mode;
        out.tinted = tinted;
        out.filter = filter;
        return out;
    }

    private void name(String name) {
        this.name = name;
        if (name != null) names.put(name, whole);
    }

    /** The part with this name, or null. */
    Object target(String name) { return names.get(name); }

    public ConstantState getConstantState() { return kept(); }

    private void prepare(int w, int h) {
        stale = false;
        wide = w;
        high = h;
        Matrix matrix = new Matrix();
        matrix.setScale(w / portWidth, h / portHeight);
        prepare(root, matrix);
    }

    private static void prepare(Group group, Matrix outside) {
        Matrix matrix = group.inside(outside);
        for (int i = 0; i < group.parts.size(); i++) {
            Part part = group.parts.get(i);
            if (part instanceof Group) prepare((Group) part, matrix);
            else ((Line) part).prepare(matrix);
        }
    }

    private static void draw(Canvas canvas, Group group) {
        if (group.clips) canvas.save();
        ArrayList<Part> parts = group.parts;
        for (int i = 0, n = parts.size(); i < n; i++) {
            Part part = parts.get(i);
            if (part instanceof Group) {
                draw(canvas, (Group) part);
                continue;
            }
            Line line = (Line) part;
            if (line.clip) {
                canvas.clipPath(line.shown);
            } else {
                if (line.inside != null) canvas.drawPath(line.shown, line.inside);
                if (line.outline != null) canvas.drawPath(line.shown, line.outline);
            }
        }
        if (group.clips) canvas.restore();
    }

    public void draw(Canvas canvas) {
        Rect box = getBounds();
        int w = box.width(), h = box.height();
        if (w <= 0 || h <= 0 || portWidth <= 0 || portHeight <= 0 || alpha == 0) return;
        if (stale || w != wide || h != high) prepare(w, h);
        canvas.save();
        canvas.translate(box.left, box.top);
        if (mirrored && getLayoutDirection() == 1) {
            canvas.translate(w, 0);
            canvas.scale(-1, 1);
        }
        draw(canvas, root);
        canvas.restore();
    }

    private void changed() {
        own();
        stale = true;
        invalidateSelf();
    }

    public int getAlpha() { return alpha; }

    public void setAlpha(int alpha) {
        if (this.alpha == alpha) return;
        this.alpha = alpha;
        changed();
    }

    public void setColorFilter(ColorFilter filter) {
        if (this.filter == filter) return;
        this.filter = filter;
        changed();
    }

    public ColorFilter getColorFilter() { return filter; }

    public void setTintList(ColorStateList tint) {
        if (this.tint == tint) return;
        this.tint = tint;
        tinted = tint(tint, mode, getState());
        changed();
    }

    public void setTintMode(PorterDuff.Mode mode) {
        if (this.mode == mode) return;
        this.mode = mode;
        tinted = tint(tint, mode, getState());
        changed();
    }

    private static boolean stateful(Group group) {
        for (Part part : group.parts) {
            if (part instanceof Group ? stateful((Group) part) : stateful(((Line) part).fill) || stateful(((Line) part).stroke)) return true;
        }
        return false;
    }

    private static boolean stateful(Ink ink) { return ink != null && ink.colors != null && ink.colors.isStateful(); }
    public boolean isStateful() { return tint != null && tint.isStateful() || stateful(root); }

    protected boolean onStateChange(int[] state) {
        if (!isStateful()) return false;
        tinted = tint(tint, mode, state);
        stale = true;
        invalidateSelf();
        return true;
    }

    public int getOpacity() { return alpha == 0 ? PixelFormat.TRANSPARENT : PixelFormat.TRANSLUCENT; }
    public int getIntrinsicWidth() { return (int) Math.ceil(width); }
    public int getIntrinsicHeight() { return (int) Math.ceil(height); }
    public float getPixelSize() { return width == 0 || height == 0 || portWidth == 0 || portHeight == 0 ? 1 : Math.min(portWidth / width, portHeight / height); }
    public void setAutoMirrored(boolean on) { if (mirrored != on) { mirrored = on; changed(); } }
    public boolean isAutoMirrored() { return mirrored; }
    public void setAntiAlias(boolean on) { smooth = on; changed(); }

    public static VectorDrawable create(Resources res, int id) {
        Drawable out = res.getDrawable(id);
        return out instanceof VectorDrawable ? (VectorDrawable) out : null;
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        names.clear();
        root = new Group();
        root.of = this;
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        name(a.getString(0));
        width = a.getDimension(1, width);
        height = a.getDimension(2, height);
        portWidth = a.getFloat(3, portWidth);
        portHeight = a.getFloat(4, portHeight);
        alpha = Math.round(a.getFloat(5, alpha / 255f) * 255);
        mirrored = a.getBoolean(6, mirrored);
        if (a.hasValue(7)) tint = a.getColorStateList(7);
        mode = parseTintMode(a.getInt(8, -1), mode);
        String where = a.getPositionDescription();
        a.recycle();
        if (portWidth <= 0) throw new XmlPullParserException(where + "<vector> tag requires viewportWidth > 0");
        if (portHeight <= 0) throw new XmlPullParserException(where + "<vector> tag requires viewportHeight > 0");
        if (width <= 0) throw new XmlPullParserException(where + "<vector> tag requires width > 0");
        if (height <= 0) throw new XmlPullParserException(where + "<vector> tag requires height > 0");
        tinted = tint(tint, mode, getState());
        parts(root, res, parser, set, theme);
        stale = true;
    }

    private void parts(Group group, Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            switch (parser.getName()) {
                case "group": {
                    Group one = new Group();
                    TypedArray a = obtainAttributes(res, theme, set, GROUP);
                    one.name = a.getString(0);
                    one.rotation = a.getFloat(1, 0);
                    one.pivotX = a.getFloat(2, 0);
                    one.pivotY = a.getFloat(3, 0);
                    one.scaleX = a.getFloat(4, 1);
                    one.scaleY = a.getFloat(5, 1);
                    one.moveX = a.getFloat(6, 0);
                    one.moveY = a.getFloat(7, 0);
                    a.recycle();
                    add(group, one);
                    parts(one, res, parser, set, theme);
                    break;
                }
                case "path": {
                    Line one = new Line();
                    TypedArray a = obtainAttributes(res, theme, set, PATH);
                    one.name = a.getString(0);
                    one.text = a.getString(1);
                    one.fill = ink(a, 2, res, theme);
                    one.stroke = ink(a, 3, res, theme);
                    one.width = a.getFloat(4, 0);
                    one.strokeAlpha = a.getFloat(5, 1);
                    one.fillAlpha = a.getFloat(6, 1);
                    one.trimStart = a.getFloat(7, 0);
                    one.trimEnd = a.getFloat(8, 1);
                    one.trimOffset = a.getFloat(9, 0);
                    one.cap = a.getInt(10, 0);
                    one.join = a.getInt(11, 0);
                    one.miter = a.getFloat(12, 4);
                    one.round = a.getInt(13, 0) == 1;
                    a.recycle();
                    add(group, one);
                    break;
                }
                case "clip-path": {
                    Line one = new Line();
                    TypedArray a = obtainAttributes(res, theme, set, CLIP);
                    one.name = a.getString(0);
                    one.text = a.getString(1);
                    a.recycle();
                    one.clip = group.clips = true;
                    add(group, one);
                    break;
                }
            }
        }
    }

    private void add(Group group, Part one) {
        one.of = this;
        group.parts.add(one);
        if (one.name != null) names.put(one.name, one);
    }

    private static Ink ink(TypedArray a, int index, Resources res, Resources.Theme theme) throws XmlPullParserException, IOException {
        TypedValue value = a.peekValue(index);
        if (value == null || value.type == TypedValue.TYPE_NULL) return null;
        Ink out = new Ink();
        String path = value.type == TypedValue.TYPE_STRING && value.string != null ? value.string.toString() : "";
        if (!path.endsWith(".xml")) {
            out.colors = a.getColorStateList(index);
            return out;
        }
        try (android.content.res.XmlResourceParser parser = petrel.BlockParser.open(path)) {
            int type = parser.getEventType();
            while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = parser.next();
            if (!"gradient".equals(parser.getName())) {
                out.colors = a.getColorStateList(index);
                return out;
            }
            TypedArray g = obtainAttributes(res, theme, parser, GRADIENT);
            out.kind = g.getInt(0, 0);
            out.where = new float[7];
            for (int i = 0; i < 7; i++) out.where[i] = g.getFloat(i + 1, 0);
            out.tile = g.getInt(8, 0);
            boolean three = g.hasValue(10);
            int first = g.getColor(9, 0), middle = g.getColor(10, 0), last = g.getColor(11, 0);
            g.recycle();
            ArrayList<float[]> offsets = new ArrayList<>();
            ArrayList<Integer> colors = new ArrayList<>();
            for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
                if (!parser.getName().equals("item")) continue;
                TypedArray s = obtainAttributes(res, theme, parser, STOP);
                offsets.add(new float[] {s.getFloat(0, 0)});
                colors.add(s.getColor(1, 0));
                s.recycle();
            }
            if (colors.size() == 0) {
                out.stops = three ? new int[] {first, middle, last} : new int[] {first, last};
                return out;
            }
            // A single colour is needed twice to go from one to the other.
            int n = Math.max(2, colors.size());
            out.stops = new int[n];
            out.offsets = new float[n];
            for (int i = 0; i < n; i++) {
                int at = Math.min(i, colors.size() - 1);
                out.stops[i] = colors.get(at);
                out.offsets[i] = colors.size() == 1 ? i : offsets.get(at)[0];
            }
            return out;
        }
    }
}
