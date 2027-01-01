// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Paint;
import android.graphics.text.LineBreakConfig;

/** A layout for a text that does not change any more. */
public class StaticLayout extends Layout {
    public static final class Builder {
        private CharSequence text;
        private int start, end, width, dotsWidth, most = Integer.MAX_VALUE, strategy, hyphens, justify;
        private TextPaint paint;
        private Alignment align = Alignment.ALIGN_NORMAL;
        private TextDirectionHeuristic way = TextDirectionHeuristics.FIRSTSTRONG_LTR;
        private float times = 1, add;
        private boolean pad = true;
        private TextUtils.TruncateAt where;
        private int[] left, right;
        private LineBreakConfig config = LineBreakConfig.NONE;

        private Builder() {}

        public static Builder obtain(CharSequence source, int start, int end, TextPaint paint, int width) {
            Builder out = new Builder();
            out.setText(source, start, end);
            out.paint = paint;
            return out.setWidth(width);
        }

        public Builder setText(CharSequence source) { return setText(source, 0, source.length()); }

        public Builder setText(CharSequence source, int start, int end) {
            text = source;
            this.start = start;
            this.end = end;
            return this;
        }

        public Builder setPaint(TextPaint paint) {
            this.paint = paint;
            return this;
        }

        public Builder setWidth(int width) {
            this.width = width;
            if (where == null) dotsWidth = width;
            return this;
        }

        public Builder setAlignment(Alignment alignment) {
            align = alignment;
            return this;
        }

        public Builder setTextDirection(TextDirectionHeuristic way) {
            this.way = way;
            return this;
        }

        public Builder setLineSpacing(float add, float mult) {
            this.add = add;
            times = mult;
            return this;
        }

        public Builder setIncludePad(boolean on) {
            pad = on;
            return this;
        }

        public Builder setUseLineSpacingFromFallbacks(boolean on) { return this; }

        public Builder setEllipsizedWidth(int width) {
            dotsWidth = width;
            return this;
        }

        public Builder setEllipsize(TextUtils.TruncateAt where) {
            this.where = where;
            return this;
        }

        public Builder setMaxLines(int most) {
            this.most = most;
            return this;
        }

        public Builder setBreakStrategy(int strategy) {
            this.strategy = strategy;
            return this;
        }

        public Builder setHyphenationFrequency(int frequency) {
            hyphens = frequency;
            return this;
        }

        public Builder setIndents(int[] left, int[] right) {
            this.left = left;
            this.right = right;
            return this;
        }

        public Builder setJustificationMode(int mode) {
            justify = mode;
            return this;
        }

        public Builder setLineBreakConfig(LineBreakConfig config) {
            this.config = config;
            return this;
        }

        public Builder setUseBoundsForWidth(boolean on) { return this; }
        public Builder setShiftDrawingOffsetForStartOverhang(boolean on) { return this; }
        public Builder setMinimumFontMetrics(Paint.FontMetrics metrics) { return this; }
        public StaticLayout build() { return new StaticLayout(this); }
    }

    private final Lines lines = new Lines();
    private final int strategy, hyphens, start;
    private final LineBreakConfig config;

    private StaticLayout(Builder b) {
        super(b.text, b.paint, b.width, b.align, b.times, b.add);
        way = b.way == null ? TextDirectionHeuristics.FIRSTSTRONG_LTR : b.way;
        justify = b.justify;
        strategy = b.strategy;
        hyphens = b.hyphens;
        config = b.config;
        start = b.start;
        lines.runs = runs();
        lines.way = way;
        lines.width = b.width;
        lines.dotsWidth = b.where == null ? b.width : b.dotsWidth;
        lines.times = b.times;
        lines.add = b.add;
        lines.pad = b.pad;
        lines.where = b.where;
        lines.most = Math.max(1, b.most);
        lines.leftIndents = b.left;
        lines.rightIndents = b.right;
        lines.lay(b.start, b.end, true);
    }

    @Deprecated
    public StaticLayout(CharSequence source, TextPaint paint, int width, Alignment align, float mult, float add, boolean includepad) {
        this(source, 0, source.length(), paint, width, align, mult, add, includepad);
    }

    @Deprecated
    public StaticLayout(CharSequence source, int start, int end, TextPaint paint, int width, Alignment align, float mult, float add, boolean includepad) {
        this(source, start, end, paint, width, align, mult, add, includepad, null, 0);
    }

    @Deprecated
    public StaticLayout(CharSequence source, int start, int end, TextPaint paint, int width, Alignment align, float mult, float add, boolean includepad,
            TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        this(source, start, end, paint, width, align, TextDirectionHeuristics.FIRSTSTRONG_LTR, mult, add, includepad, ellipsize, ellipsizedWidth, Integer.MAX_VALUE);
    }

    @Deprecated
    public StaticLayout(CharSequence source, int start, int end, TextPaint paint, int width, Alignment align, TextDirectionHeuristic way, float mult, float add,
            boolean includepad, TextUtils.TruncateAt ellipsize, int ellipsizedWidth, int maxLines) {
        this(Builder.obtain(source, start, end, paint, width).setAlignment(align).setTextDirection(way).setLineSpacing(add, mult).setIncludePad(includepad)
            .setEllipsize(ellipsize).setEllipsizedWidth(ellipsizedWidth).setMaxLines(maxLines));
    }

    public int getLineForVertical(int vertical) { return lines.lineAt(vertical); }
    public int getLineForOffset(int offset) { return lines.lineOf(offset); }
    public int getLineCount() { return lines.count; }
    public int getLineTop(int line) { return lines.top[line]; }
    public int getLineExtra(int line) { return lines.extra[line]; }
    public int getLineDescent(int line) { return lines.descent[line]; }
    public int getLineStart(int line) { return lines.start[line]; }
    public int getParagraphDirection(int line) { return (lines.marks[line] & Lines.RTL) != 0 ? DIR_RIGHT_TO_LEFT : DIR_LEFT_TO_RIGHT; }
    public boolean getLineContainsTab(int line) { return (lines.marks[line] & Lines.TAB) != 0; }
    public final Directions getLineDirections(int line) { return getParagraphDirection(line) < 0 ? DIRS_ALL_RIGHT_TO_LEFT : DIRS_ALL_LEFT_TO_RIGHT; }
    public int getTopPadding() { return lines.topPadding; }
    public int getBottomPadding() { return lines.bottomPadding; }
    public int getEllipsisStart(int line) { return lines.dots[line]; }
    public int getEllipsisCount(int line) { return lines.dotted[line]; }
    public int getEllipsizedWidth() { return lines.dotsWidth; }
    public TextUtils.TruncateAt getEllipsize() { return lines.where; }
    public boolean isFontPaddingIncluded() { return lines.pad; }
    public int getMaxLines() { return lines.most; }
    public int getBreakStrategy() { return strategy; }
    public int getHyphenationFrequency() { return hyphens; }
    public int[] getLeftIndents() { return lines.leftIndents; }
    public int[] getRightIndents() { return lines.rightIndents; }
    public LineBreakConfig getLineBreakConfig() { return config; }

    /** With `cap`, only as high as the lines that are wanted at most. */
    public int getHeight(boolean cap) { return getLineTop(cap ? Math.min(lines.count, lines.most) : lines.count); }

    int leftIndent(int line) { return lines.leftIndent(line); }
    int rightIndent(int line) { return lines.rightIndent(line); }
    float wide(int line) { return lines.wide[line]; }
}
