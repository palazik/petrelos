// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Paint;
import android.graphics.text.LineBreakConfig;
import android.text.style.UpdateLayout;
import android.text.style.WrapTogetherSpan;
import java.lang.ref.WeakReference;

/** A layout that follows the changes of its text. Only the paragraphs that change are broken into lines again. */
public class DynamicLayout extends Layout {
    private static final int PRIORITY = 128;

    public static final class Builder {
        private CharSequence base, display;
        private TextPaint paint;
        private int width, dotsWidth, strategy, hyphens, justify;
        private Alignment align = Alignment.ALIGN_NORMAL;
        private TextDirectionHeuristic way = TextDirectionHeuristics.FIRSTSTRONG_LTR;
        private float times = 1, add;
        private boolean pad = true;
        private TextUtils.TruncateAt where;
        private LineBreakConfig config = LineBreakConfig.NONE;

        private Builder() {}

        public static Builder obtain(CharSequence base, TextPaint paint, int width) {
            Builder out = new Builder();
            out.base = out.display = base;
            out.paint = paint;
            out.width = out.dotsWidth = width;
            return out;
        }

        public Builder setDisplayText(CharSequence display) {
            this.display = display;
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

        public Builder setBreakStrategy(int strategy) {
            this.strategy = strategy;
            return this;
        }

        public Builder setHyphenationFrequency(int frequency) {
            hyphens = frequency;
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
        public DynamicLayout build() { return new DynamicLayout(this); }
    }

    private static final class Watcher implements TextWatcher, SpanWatcher {
        private final WeakReference<DynamicLayout> layout;

        Watcher(DynamicLayout layout) {
            this.layout = new WeakReference<>(layout);
        }

        private void reflow(CharSequence text, int where, int before, int after) {
            DynamicLayout one = layout.get();
            if (one != null) one.reflow(text, where, before, after);
            else if (text instanceof Spannable) ((Spannable) text).removeSpan(this);
        }

        public void beforeTextChanged(CharSequence text, int where, int before, int after) {}
        public void onTextChanged(CharSequence text, int where, int before, int after) { reflow(text, where, before, after); }
        public void afterTextChanged(Editable text) {}
        public void onSpanAdded(Spannable text, Object what, int start, int end) { if (what instanceof UpdateLayout) reflow(text, start, end - start, end - start); }
        public void onSpanRemoved(Spannable text, Object what, int start, int end) { onSpanAdded(text, what, start, end); }

        public void onSpanChanged(Spannable text, Object what, int start, int end, int start2, int end2) {
            if (!(what instanceof UpdateLayout)) return;
            int length = text.length();
            start = Math.min(start, length);
            end = Math.min(Math.max(start, end), length);
            reflow(text, start, end - start, end - start);
            reflow(text, start2, end2 - start2, end2 - start2);
        }
    }

    private final Lines lines = new Lines();
    private final CharSequence base, display;
    private final int strategy, hyphens;
    private final LineBreakConfig config;
    private int length;

    private DynamicLayout(Builder b) {
        super(b.display, b.paint, b.width, b.align, b.times, b.add);
        base = b.base;
        display = b.display;
        way = b.way == null ? TextDirectionHeuristics.FIRSTSTRONG_LTR : b.way;
        justify = b.justify;
        strategy = b.strategy;
        hyphens = b.hyphens;
        config = b.config;
        lines.runs = runs();
        lines.way = way;
        lines.width = b.width;
        lines.dotsWidth = b.where == null ? b.width : b.dotsWidth;
        lines.times = b.times;
        lines.add = b.add;
        lines.pad = b.pad;
        lines.where = b.where;
        length = display.length();
        lines.lay(0, length, true);
        if (!(base instanceof Spannable)) return;
        Spannable text = (Spannable) base;
        for (Watcher one : text.getSpans(0, text.length(), Watcher.class)) text.removeSpan(one);
        text.setSpan(new Watcher(this), 0, base.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE | PRIORITY << Spanned.SPAN_PRIORITY_SHIFT);
    }

    @Deprecated
    public DynamicLayout(CharSequence base, TextPaint paint, int width, Alignment align, float mult, float add, boolean includepad) {
        this(base, base, paint, width, align, mult, add, includepad);
    }

    @Deprecated
    public DynamicLayout(CharSequence base, CharSequence display, TextPaint paint, int width, Alignment align, float mult, float add, boolean includepad) {
        this(base, display, paint, width, align, mult, add, includepad, null, 0);
    }

    @Deprecated
    public DynamicLayout(CharSequence base, CharSequence display, TextPaint paint, int width, Alignment align, float mult, float add, boolean includepad,
            TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        this(Builder.obtain(base, paint, width).setDisplayText(display).setAlignment(align).setLineSpacing(add, mult).setIncludePad(includepad)
            .setEllipsize(ellipsize).setEllipsizedWidth(ellipsizedWidth));
    }

    public void reflow(CharSequence text, int where, int before, int after) {
        if (text != base) return;
        Runs runs = lines.runs = runs();
        runs.check(true);
        String whole = runs.whole;
        int now = whole.length();
        if (now - length != after - before) {
            // Something changed without being told, so nothing that is known can be kept.
            where = 0;
            before = length;
            after = now;
        }
        int start = where == 0 ? 0 : whole.lastIndexOf('\n', where - 1) + 1, end = whole.indexOf('\n', where + after);
        end = end < 0 ? now : end + 1;
        if (runs.spanned != null && (runs.heights || runs.margins)) {
            // Some paragraphs hang together.
            for (WrapTogetherSpan one : runs.spanned.getSpans(start, end, WrapTogetherSpan.class)) {
                int a = runs.spanned.getSpanStart(one), b = runs.spanned.getSpanEnd(one);
                if (a < start) start = a == 0 ? 0 : whole.lastIndexOf('\n', a - 1) + 1;
                if (b > end) end = whole.indexOf('\n', b - 1) < 0 ? now : whole.indexOf('\n', b - 1) + 1;
            }
        }
        int oldEnd = end - after + before, first = lines.lineOf(start), until = oldEnd >= length ? lines.count : lines.lineOf(oldEnd);
        Lines made = new Lines();
        made.like(lines);
        made.lay(start, end, end == now);
        lines.splice(first, until, made, after - before);
        if (start == 0) lines.topPadding = made.topPadding;
        if (end == now) lines.bottomPadding = made.bottomPadding;
        length = now;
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
    public int getBreakStrategy() { return strategy; }
    public int getHyphenationFrequency() { return hyphens; }
    public LineBreakConfig getLineBreakConfig() { return config; }

    float wide(int line) { return lines.wide[line]; }
}
