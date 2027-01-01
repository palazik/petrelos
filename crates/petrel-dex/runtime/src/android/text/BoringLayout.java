// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Paint;
import android.graphics.RectF;
import android.text.style.ParagraphStyle;

/** A single line, which is what most texts are. */
public class BoringLayout extends Layout implements TextUtils.EllipsizeCallback {
    public static class Metrics extends Paint.FontMetricsInt {
        public int width;

        public RectF getDrawingBoundingBox() { return new RectF(0, top, width, bottom); }
        public String toString() { return super.toString() + " width=" + width; }
    }

    private int bottom, below, topPadding, bottomPadding, dotsWidth, dots, dotted;
    private float wide;
    private boolean pad;
    private TextUtils.TruncateAt where;

    public BoringLayout(CharSequence source, TextPaint paint, int width, Alignment align, float mult, float add, Metrics metrics, boolean includePad) {
        super(source, paint, width, align, mult, add);
        init(metrics, includePad, null, width);
    }

    public BoringLayout(CharSequence source, TextPaint paint, int width, Alignment align, float mult, float add, Metrics metrics, boolean includePad,
            TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        super(source, paint, width, align, mult, add);
        init(metrics, includePad, ellipsize, ellipsizedWidth);
    }

    public BoringLayout(CharSequence source, TextPaint paint, int width, Alignment align, float mult, float add, Metrics metrics, boolean includePad,
            TextUtils.TruncateAt ellipsize, int ellipsizedWidth, boolean fallbackLineSpacing) {
        this(source, paint, width, align, mult, add, metrics, includePad, ellipsize, ellipsizedWidth);
    }

    public static BoringLayout make(CharSequence source, TextPaint paint, int width, Alignment align, float mult, float add, Metrics metrics, boolean includePad) {
        return new BoringLayout(source, paint, width, align, mult, add, metrics, includePad);
    }

    public static BoringLayout make(CharSequence source, TextPaint paint, int width, Alignment align, float mult, float add, Metrics metrics, boolean includePad,
            TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        return new BoringLayout(source, paint, width, align, mult, add, metrics, includePad, ellipsize, ellipsizedWidth);
    }

    public static BoringLayout make(CharSequence source, TextPaint paint, int width, Alignment align, Metrics metrics, boolean includePad,
            TextUtils.TruncateAt ellipsize, int ellipsizedWidth, boolean fallbackLineSpacing) {
        return new BoringLayout(source, paint, width, align, 1, 0, metrics, includePad, ellipsize, ellipsizedWidth);
    }

    public BoringLayout replaceOrMake(CharSequence source, TextPaint paint, int width, Alignment align, float mult, float add, Metrics metrics, boolean includePad) {
        return replaceOrMake(source, paint, width, align, mult, add, metrics, includePad, null, width);
    }

    public BoringLayout replaceOrMake(CharSequence source, TextPaint paint, int width, Alignment align, float mult, float add, Metrics metrics, boolean includePad,
            TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        set(source, paint, width, align, mult, add);
        init(metrics, includePad, ellipsize, ellipsizedWidth);
        return this;
    }

    public BoringLayout replaceOrMake(CharSequence source, TextPaint paint, int width, Alignment align, Metrics metrics, boolean includePad,
            TextUtils.TruncateAt ellipsize, int ellipsizedWidth, boolean fallbackLineSpacing) {
        return replaceOrMake(source, paint, width, align, 1, 0, metrics, includePad, ellipsize, ellipsizedWidth);
    }

    private void init(Metrics metrics, boolean pad, TextUtils.TruncateAt ellipsize, int dotsWidth) {
        this.pad = pad;
        this.dotsWidth = dotsWidth;
        where = ellipsize;
        dots = dotted = 0;
        wide = metrics.width;
        bottom = pad ? metrics.bottom - metrics.top : metrics.descent - metrics.ascent;
        below = pad ? metrics.bottom : metrics.descent;
        topPadding = pad ? metrics.top - metrics.ascent : 0;
        bottomPadding = pad ? metrics.bottom - metrics.descent : 0;
        if (ellipsize == null || ellipsize == TextUtils.TruncateAt.MARQUEE || metrics.width <= dotsWidth) return;
        TextUtils.ellipsize(getText(), getPaint(), dotsWidth, ellipsize, true, this);
        if (dotted > 0) wide = super.wide(0);
    }

    public static Metrics isBoring(CharSequence text, TextPaint paint) { return isBoring(text, paint, TextDirectionHeuristics.FIRSTSTRONG_LTR, null); }
    public static Metrics isBoring(CharSequence text, TextPaint paint, Metrics metrics) { return isBoring(text, paint, TextDirectionHeuristics.FIRSTSTRONG_LTR, metrics); }

    /** How large a text is if it is one line from left to right, or null. */
    public static Metrics isBoring(CharSequence text, TextPaint paint, TextDirectionHeuristic way, Metrics metrics) {
        int length = text.length();
        if (TextUtils.indexOf(text, '\n') >= 0 || TextUtils.indexOf(text, '\t') >= 0 || way != null && way.isRtl(text, 0, length)) return null;
        Metrics out = metrics == null ? new Metrics() : metrics;
        if (!(text instanceof Spanned)) {
            String whole = text.toString();
            paint.getFontMetricsInt(out);
            out.width = (int) Math.ceil(paint.measureText(whole, 0, length));
            return out;
        }
        if (((Spanned) text).getSpans(0, length, ParagraphStyle.class).length > 0) return null;
        Runs runs = new Runs(text, paint);
        runs.metrics(0, length, out);
        out.width = (int) Math.ceil(runs.width(0, length, 0));
        return out;
    }

    public static Metrics isBoring(CharSequence text, TextPaint paint, TextDirectionHeuristic way, boolean fallbackLineSpacing, Metrics metrics) {
        return isBoring(text, paint, way, metrics);
    }

    public void ellipsized(int start, int end) {
        dots = start;
        dotted = end - start;
    }

    public int getHeight() { return bottom; }
    public int getLineCount() { return 1; }
    public int getLineTop(int line) { return line == 0 ? 0 : bottom; }
    public int getLineDescent(int line) { return below; }
    public int getLineStart(int line) { return line == 0 ? 0 : getText().length(); }
    public int getLineForOffset(int offset) { return 0; }
    public int getLineForVertical(int vertical) { return 0; }
    public int getParagraphDirection(int line) { return DIR_LEFT_TO_RIGHT; }
    public boolean getLineContainsTab(int line) { return false; }
    public float getLineMax(int line) { return wide; }
    public float getLineWidth(int line) { return line == 0 ? wide : 0; }
    public final Directions getLineDirections(int line) { return DIRS_ALL_LEFT_TO_RIGHT; }
    public int getTopPadding() { return topPadding; }
    public int getBottomPadding() { return bottomPadding; }
    public int getEllipsisCount(int line) { return dotted; }
    public int getEllipsisStart(int line) { return dots; }
    public int getEllipsizedWidth() { return dotsWidth; }
    public TextUtils.TruncateAt getEllipsize() { return where; }
    public boolean isFontPaddingIncluded() { return pad; }
    public int getMaxLines() { return 1; }

    float wide(int line) { return wide; }
}
