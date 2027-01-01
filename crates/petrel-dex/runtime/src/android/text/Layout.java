// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.text.LineBreakConfig;
import android.text.style.AlignmentSpan;
import android.text.style.LeadingMarginSpan;
import android.text.style.LineBackgroundSpan;
import java.util.List;

/**
 * Lines of text, and where each letter of them is. Letters always stand from left to right here; the direction of a
 * paragraph only says at which side it begins.
 */
public abstract class Layout {
    public static final int BREAK_STRATEGY_SIMPLE = 0, BREAK_STRATEGY_HIGH_QUALITY = 1, BREAK_STRATEGY_BALANCED = 2, HYPHENATION_FREQUENCY_NONE = 0,
        HYPHENATION_FREQUENCY_NORMAL = 1, HYPHENATION_FREQUENCY_FULL = 2, HYPHENATION_FREQUENCY_NORMAL_FAST = 3, HYPHENATION_FREQUENCY_FULL_FAST = 4,
        JUSTIFICATION_MODE_NONE = 0, JUSTIFICATION_MODE_INTER_WORD = 1, JUSTIFICATION_MODE_INTER_CHARACTER = 2, DIR_LEFT_TO_RIGHT = 1, DIR_RIGHT_TO_LEFT = -1,
        TEXT_SELECTION_LAYOUT_RIGHT_TO_LEFT = 0, TEXT_SELECTION_LAYOUT_LEFT_TO_RIGHT = 1;
    public static final float DEFAULT_LINESPACING_MULTIPLIER = 1, DEFAULT_LINESPACING_ADDITION = 0;

    public enum Alignment { ALIGN_NORMAL, ALIGN_OPPOSITE, ALIGN_CENTER, ALIGN_LEFT, ALIGN_RIGHT }

    public static class Directions {
        private final boolean rtl;

        Directions(boolean rtl) {
            this.rtl = rtl;
        }

        public int getRunCount() { return 1; }
        public int getRunStart(int run) { return 0; }
        public int getRunLength(int run) { return 0x3ffffff; }
        public int getRunLevel(int run) { return rtl ? 1 : 0; }
        public boolean isRunRtl(int run) { return rtl; }
    }

    public interface TextInclusionStrategy {
        boolean isSegmentInside(RectF segment, RectF area);
    }

    public interface SelectionRectangleConsumer {
        void accept(float left, float top, float right, float bottom, int layout);
    }

    public static final Directions DIRS_ALL_LEFT_TO_RIGHT = new Directions(false), DIRS_ALL_RIGHT_TO_LEFT = new Directions(true);
    public static final TextInclusionStrategy INCLUSION_STRATEGY_ANY_OVERLAP = (segment, area) -> RectF.intersects(segment, area),
        INCLUSION_STRATEGY_CONTAINS_CENTER = (segment, area) -> area.contains(segment.centerX(), segment.centerY()),
        INCLUSION_STRATEGY_CONTAINS_ALL = (segment, area) -> area.contains(segment);

    private CharSequence text;
    private TextPaint paint;
    private int width;
    private Alignment align = Alignment.ALIGN_NORMAL;
    private float times, add;
    private Runs runs;
    private Rect area;
    TextDirectionHeuristic way = TextDirectionHeuristics.FIRSTSTRONG_LTR;
    int justify;

    protected Layout(CharSequence text, TextPaint paint, int width, Alignment align, float spacingMult, float spacingAdd) {
        if (width < 0) throw new IllegalArgumentException("Layout: " + width + " < 0");
        set(text, paint, width, align, spacingMult, spacingAdd);
    }

    final void set(CharSequence text, TextPaint paint, int width, Alignment align, float times, float add) {
        if (text != this.text || paint != this.paint) runs = null;
        this.text = text;
        this.paint = paint;
        this.width = width;
        this.align = align == null ? Alignment.ALIGN_NORMAL : align;
        this.times = times;
        this.add = add;
    }

    final Runs runs() {
        if (runs == null) runs = new Runs(text, paint);
        else runs.check(false);
        return runs;
    }

    /** How wide the paragraphs of a text are when none of them is broken. */
    public static float getDesiredWidth(CharSequence source, TextPaint paint) { return getDesiredWidth(source, 0, source.length(), paint); }

    public static float getDesiredWidth(CharSequence source, int start, int end, TextPaint paint) {
        Runs runs = new Runs(source, paint);
        float most = 0;
        for (int at = start; at <= end; ) {
            int next = runs.whole.indexOf('\n', at);
            if (next < 0 || next > end) next = end;
            runs.stops(at, next);
            float wide = runs.width(at, next, 0);
            if (runs.margins) for (LeadingMarginSpan one : runs.paragraph(at, next, LeadingMarginSpan.class)) wide += one.getLeadingMargin(true);
            most = Math.max(most, wide);
            at = next + 1;
        }
        return most;
    }

    public static float getDesiredWidth(CharSequence source, int start, int end, TextPaint paint, TextDirectionHeuristic way) { return getDesiredWidth(source, start, end, paint); }

    public static float getDesiredWidthWithLimit(CharSequence source, int start, int end, TextPaint paint, TextDirectionHeuristic way, float limit, boolean bounds) {
        return Math.min(limit, getDesiredWidth(source, start, end, paint));
    }

    public void draw(Canvas canvas) { draw(canvas, null, null, 0); }

    public void draw(Canvas canvas, Path highlight, Paint paint, int offset) {
        if (runs != null) runs.check(true);
        long range = getLineRangeForDraw(canvas);
        int first = TextUtils.unpackRangeStartFromLong(range), last = TextUtils.unpackRangeEndFromLong(range);
        if (last < 0) return;
        drawBackground(canvas, highlight, paint, offset, first, last);
        drawText(canvas, first, last);
    }

    public void draw(Canvas canvas, List<Path> paths, List<Paint> paints, Path selection, Paint paint, int offset) {
        if (runs != null) runs.check(true);
        long range = getLineRangeForDraw(canvas);
        int first = TextUtils.unpackRangeStartFromLong(range), last = TextUtils.unpackRangeEndFromLong(range);
        if (last < 0) return;
        drawBackground(canvas, null, null, offset, first, last);
        if (paths != null) for (int i = 0; i < paths.size(); i++) highlight(canvas, paths.get(i), paints.get(i), offset);
        highlight(canvas, selection, paint, offset);
        drawText(canvas, first, last);
    }

    public void drawText(Canvas canvas) {
        long range = getLineRangeForDraw(canvas);
        if (TextUtils.unpackRangeEndFromLong(range) >= 0) drawText(canvas, TextUtils.unpackRangeStartFromLong(range), TextUtils.unpackRangeEndFromLong(range));
    }

    public void drawBackground(Canvas canvas) {
        long range = getLineRangeForDraw(canvas);
        if (TextUtils.unpackRangeEndFromLong(range) >= 0) drawBackground(canvas, null, null, 0, TextUtils.unpackRangeStartFromLong(range), TextUtils.unpackRangeEndFromLong(range));
    }

    /** The first and the last line that can be seen, as the two halves of a number; the last is -1 if there is none. */
    public long getLineRangeForDraw(Canvas canvas) {
        if (area == null) area = new Rect();
        if (!canvas.getClipBounds(area)) return TextUtils.packRangeInLong(0, -1);
        int count = getLineCount(), top = Math.max(area.top, 0), bottom = Math.min(getLineTop(count), area.bottom);
        if (top >= bottom) return TextUtils.packRangeInLong(0, -1);
        if (count == 1) return 0;
        return TextUtils.packRangeInLong(getLineForVertical(top), Math.min(count - 1, getLineForVertical(bottom)));
    }

    private static void highlight(Canvas canvas, Path path, Paint paint, int offset) {
        if (path == null) return;
        if (offset != 0) canvas.translate(0, offset);
        canvas.drawPath(path, paint);
        if (offset != 0) canvas.translate(0, -offset);
    }

    public void drawBackground(Canvas canvas, Path path, Paint highlight, int offset, int first, int last) {
        if (runs().grounds) {
            for (int line = first; line <= last; line++) {
                int start = getLineStart(line), end = getLineStart(line + 1), bottom = getLineTop(line + 1);
                for (LineBackgroundSpan one : runs.paragraph(start, end, LineBackgroundSpan.class)) {
                    one.drawBackground(canvas, paint, 0, width, getLineTop(line), bottom - getLineDescent(line), bottom, text, start, end, line);
                }
            }
        }
        highlight(canvas, path, highlight, offset);
    }

    public void drawText(Canvas canvas, int first, int last) {
        Runs runs = runs();
        Paint.Align side = paint.getTextAlign();
        if (side != Paint.Align.LEFT) paint.setTextAlign(Paint.Align.LEFT);
        String whole = runs.whole;
        int length = whole.length(), next = getLineStart(first), bottom = getLineTop(first);
        for (int line = first; line <= last; line++) {
            int start = next, top = bottom;
            next = Math.min(length, getLineStart(line + 1));
            bottom = getLineTop(line + 1);
            int base = bottom - getLineDescent(line), end = next;
            if (runs.margins) margins(canvas, line, start, next, top, base, bottom);
            if (end > start && whole.charAt(end - 1) == '\n') end--;
            int cut = getEllipsisCount(line);
            if (end <= start && cut == 0) continue;
            float x = left(line);
            if (cut == 0 && !runs.fancy && !runs.tabs && justify == 0) {
                canvas.drawText(whole, start, end, x, base, paint);
                continue;
            }
            int low = bottom - getLineExtra(line);
            runs.stops(paragraphStart(start), next);
            if (cut == 0) {
                runs.draw(canvas, start, end, x, x, top, base, low, stretch(line));
                continue;
            }
            int from = Math.min(end, start + getEllipsisStart(line)), to = Math.min(end, from + cut);
            float at = runs.draw(canvas, start, from, x, x, top, base, low, 0);
            at += runs.dots(canvas, TextUtils.getEllipsisString(getEllipsize()), from, at, top, base, low);
            runs.draw(canvas, to, end, at, x, top, base, low, 0);
        }
        if (side != Paint.Align.LEFT) paint.setTextAlign(side);
    }

    private int paragraphStart(int at) { return at == 0 ? 0 : runs.whole.lastIndexOf('\n', at - 1) + 1; }

    private void margins(Canvas canvas, int line, int start, int end, int top, int base, int bottom) {
        int dir = getParagraphDirection(line), x = dir > 0 ? 0 : width, from = paragraphStart(start);
        for (LeadingMarginSpan one : runs.paragraph(from, end, LeadingMarginSpan.class)) {
            one.drawLeadingMargin(canvas, paint, x, dir, top, base, bottom, text, start, end, start == from, this);
            x += dir * one.getLeadingMargin(beginning(one, line, start == from));
        }
    }

    /** Whether a line gets the margin for first lines. */
    private boolean beginning(LeadingMarginSpan one, int line, boolean first) {
        if (!(one instanceof LeadingMarginSpan.LeadingMarginSpan2)) return first;
        return line < getLineForOffset(runs.spanned.getSpanStart(one)) + ((LeadingMarginSpan.LeadingMarginSpan2) one).getLeadingMarginLineCount();
    }

    private int margin(int line) {
        if (!runs().margins) return 0;
        int start = getLineStart(line), from = paragraphStart(start), out = 0;
        for (LeadingMarginSpan one : runs.paragraph(from, getLineStart(line + 1), LeadingMarginSpan.class)) out += one.getLeadingMargin(beginning(one, line, start == from));
        return out;
    }

    /** What the spaces of a line get so that it goes up to the edge. */
    private float stretch(int line) {
        if (justify == 0) return 0;
        int start = getLineStart(line), end = getLineStart(line + 1);
        String whole = runs().whole;
        if (end <= start || end >= whole.length() || whole.charAt(end - 1) == '\n' || getEllipsisCount(line) > 0) return 0;
        end = Lines.trim(whole, start, end);
        int spaces = 0;
        for (int i = start; i < end; i++) if (whole.charAt(i) == ' ') spaces++;
        float rest = width - margin(line) - leftIndent(line) - rightIndent(line) - wide(line);
        return spaces == 0 || rest <= 0 ? 0 : rest / spaces;
    }

    int leftIndent(int line) { return 0; }
    int rightIndent(int line) { return 0; }

    /** How wide the letters of a line are, without spaces at the end. */
    float wide(int line) {
        int start = getLineStart(line);
        return along(line, Lines.trim(runs().whole, start, getLineVisibleEnd(line)));
    }

    /** How far a letter is from the first one of its line. */
    private float along(int line, int offset) {
        Runs runs = runs();
        int start = getLineStart(line), cut = getEllipsisCount(line);
        offset = Math.max(start, Math.min(runs.whole.length(), offset));
        if (runs.tabs) runs.stops(paragraphStart(start), getLineStart(line + 1));
        if (cut == 0) {
            float stretch = stretch(line), out = runs.width(start, offset, 0);
            if (stretch != 0) for (int i = start; i < offset; i++) if (runs.whole.charAt(i) == ' ') out += stretch;
            return out;
        }
        int from = start + getEllipsisStart(line), to = from + cut;
        if (offset <= from) return runs.width(start, offset, 0);
        float out = runs.width(start, from, 0) + runs.dots(null, TextUtils.getEllipsisString(getEllipsize()), from, 0, 0, 0, 0);
        return offset <= to ? out : out + runs.width(to, offset, out);
    }

    /** Where the first letter of a line is. */
    private float left(int line) {
        boolean ltr = getParagraphDirection(line) > 0;
        Alignment to = runs().aligned ? getParagraphAlignment(line) : align;
        boolean left = to == Alignment.ALIGN_LEFT || to == (ltr ? Alignment.ALIGN_NORMAL : Alignment.ALIGN_OPPOSITE);
        int margin = margin(line), from = leftIndent(line) + (ltr ? margin : 0);
        if (left) return from;
        int until = width - rightIndent(line) - (ltr ? 0 : margin);
        float wide = wide(line);
        if (justify != 0 && stretch(line) > 0) return from;
        return to == Alignment.ALIGN_CENTER ? (float) Math.floor(from + (until - from - wide) / 2) : until - wide;
    }

    public final CharSequence getText() { return text; }
    public final TextPaint getPaint() { return paint; }
    public final int getWidth() { return width; }
    public int getEllipsizedWidth() { return width; }

    public final void increaseWidthTo(int width) {
        if (width < this.width) throw new RuntimeException("attempted to reduce Layout width");
        this.width = width;
    }

    public int getHeight() { return getLineTop(getLineCount()); }
    public int getHeight(boolean cap) { return getHeight(); }
    public final Alignment getAlignment() { return align; }
    public final float getSpacingMultiplier() { return times; }
    public final float getSpacingAdd() { return add; }
    public final float getLineSpacingMultiplier() { return times; }
    public final float getLineSpacingAmount() { return add; }
    public final TextDirectionHeuristic getTextDirectionHeuristic() { return way; }
    public TextUtils.TruncateAt getEllipsize() { return null; }
    public boolean isFontPaddingIncluded() { return true; }
    public boolean isFallbackLineSpacingEnabled() { return false; }
    public int getMaxLines() { return Integer.MAX_VALUE; }
    public int getBreakStrategy() { return BREAK_STRATEGY_SIMPLE; }
    public int getHyphenationFrequency() { return HYPHENATION_FREQUENCY_NONE; }
    public int[] getLeftIndents() { return null; }
    public int[] getRightIndents() { return null; }
    public int getJustificationMode() { return justify; }
    public LineBreakConfig getLineBreakConfig() { return LineBreakConfig.NONE; }
    public boolean getUseBoundsForWidth() { return false; }
    public boolean getShiftDrawingOffsetForStartOverhang() { return false; }
    public Paint.FontMetrics getMinimumFontMetrics() { return null; }

    public abstract int getLineCount();
    public abstract int getLineTop(int line);
    public abstract int getLineDescent(int line);
    public abstract int getLineStart(int line);
    public abstract int getParagraphDirection(int line);
    public abstract boolean getLineContainsTab(int line);
    public abstract Directions getLineDirections(int line);
    public abstract int getTopPadding();
    public abstract int getBottomPadding();
    public abstract int getEllipsisStart(int line);
    public abstract int getEllipsisCount(int line);

    public int getLineBounds(int line, Rect bounds) {
        if (bounds != null) bounds.set(0, getLineTop(line), width, getLineTop(line + 1));
        return getLineBaseline(line);
    }

    public RectF computeDrawingBoundingBox() {
        float left = 0, right = 0;
        for (int i = 0; i < getLineCount(); i++) {
            left = i == 0 ? getLineLeft(i) : Math.min(left, getLineLeft(i));
            right = Math.max(right, getLineRight(i));
        }
        return new RectF(left, 0, right, getHeight());
    }

    public int getStartHyphenEdit(int line) { return 0; }
    public int getEndHyphenEdit(int line) { return 0; }
    public int getIndentAdjust(int line, Alignment align) { return align == Alignment.ALIGN_LEFT ? leftIndent(line) : align == Alignment.ALIGN_RIGHT ? -rightIndent(line) : (leftIndent(line) - rightIndent(line)) / 2; }
    public boolean isLevelBoundary(int offset) { return false; }
    public boolean isRtlCharAt(int offset) { return false; }
    public long getRunRange(int offset) { int line = getLineForOffset(offset); return TextUtils.packRangeInLong(getLineStart(line), getLineEnd(line)); }

    /** Where the cursor is that stands before a letter. */
    public float getPrimaryHorizontal(int offset) {
        int line = getLineForOffset(offset);
        return left(line) + along(line, offset);
    }

    public float getPrimaryHorizontal(int offset, boolean clamped) { return clamped ? Math.min(width, getPrimaryHorizontal(offset)) : getPrimaryHorizontal(offset); }
    public float getSecondaryHorizontal(int offset) { return getPrimaryHorizontal(offset); }
    public float getSecondaryHorizontal(int offset, boolean clamped) { return getPrimaryHorizontal(offset, clamped); }

    public void fillCharacterBounds(int start, int end, float[] out, int at) {
        if (start < 0 || end < start || end > text.length()) throw new IndexOutOfBoundsException("Invalid range: " + start + ", " + end);
        for (int i = start; i < end; i++, at += 4) {
            int line = getLineForOffset(i);
            out[at] = getPrimaryHorizontal(i);
            out[at + 1] = getLineTop(line);
            out[at + 2] = left(line) + along(line, i + 1);
            out[at + 3] = getLineBottom(line);
        }
    }

    public float getLineLeft(int line) { return left(line); }
    public float getLineRight(int line) { return left(line) + wide(line); }
    public float getLineMax(int line) { return margin(line) + wide(line); }
    public float getLineWidth(int line) { return margin(line) + along(line, getLineEnd(line)); }

    public int getLineForVertical(int vertical) {
        int low = 0, high = getLineCount();
        while (high - low > 1) {
            int middle = low + high >> 1;
            if (getLineTop(middle) > vertical) high = middle;
            else low = middle;
        }
        return low;
    }

    public int getLineForOffset(int offset) {
        int low = 0, high = getLineCount();
        while (high - low > 1) {
            int middle = low + high >> 1;
            if (getLineStart(middle) > offset) high = middle;
            else low = middle;
        }
        return low;
    }

    /** The place between two letters that is nearest to a place on the screen. */
    public int getOffsetForHorizontal(int line, float x) {
        Runs runs = runs();
        int start = getLineStart(line), end = getLineEnd(line), last = line == getLineCount() - 1 ? end : TextUtils.getOffsetBefore(text, end);
        last = Math.max(start, last);
        float rest = x - left(line);
        int cut = getEllipsisCount(line), from = start;
        if (cut > 0) {
            int until = start + getEllipsisStart(line), to = until + cut;
            if (to >= last || rest <= along(line, until)) {
                last = Math.min(last, until);
            } else {
                from = to;
                rest -= along(line, to);
            }
        }
        if (rest <= 0 || last <= from) return from;
        if (runs.tabs) runs.stops(paragraphStart(start), getLineStart(line + 1));
        float stretch = cut > 0 ? 0 : stretch(line);
        if (stretch != 0) {
            int at = from;
            while (at < last && along(line, Clusters.after(runs.whole, at)) <= rest) at = Clusters.after(runs.whole, at);
            int next = Math.min(last, Clusters.after(runs.whole, at));
            return rest - along(line, at) > along(line, next) - rest ? next : at;
        }
        int at = runs.lastThatFits(from, last, rest);
        if (at >= last) return last;
        int next = Math.min(last, TextUtils.getOffsetAfter(text, at));
        return rest - runs.width(from, at, 0) > runs.width(from, next, 0) - rest ? next : at;
    }

    public int getOffsetForHorizontal(int line, float x, boolean primary) { return getOffsetForHorizontal(line, x); }

    /** From where to where the text goes that lies in a box, or null if nothing does. */
    public int[] getRangeForRect(RectF box, SegmentFinder segments, TextInclusionStrategy strategy) {
        int first = -1, last = -1;
        RectF part = new RectF();
        for (int line = getLineForVertical((int) Math.max(0, box.top)); line < getLineCount() && getLineTop(line) < box.bottom; line++) {
            int start = getLineStart(line), end = getLineVisibleEnd(line), until = segments.nextEndBoundary(start);
            while (until != SegmentFinder.DONE) {
                int from = segments.previousStartBoundary(until);
                if (from >= end) break;
                int a = Math.max(start, from), b = Math.min(end, until);
                if (a < b) {
                    part.set(left(line) + along(line, a), getLineTop(line), left(line) + along(line, b), getLineBottom(line));
                    if (strategy.isSegmentInside(part, box)) {
                        if (first < 0) first = from;
                        last = until;
                    }
                }
                until = segments.nextEndBoundary(until);
            }
        }
        return first < 0 ? null : new int[] {first, last};
    }

    public final int getLineEnd(int line) { return getLineStart(line + 1); }

    public int getLineVisibleEnd(int line) {
        int start = getLineStart(line), end = getLineStart(line + 1);
        if (line == getLineCount() - 1) return end;
        String whole = runs().whole;
        if (end > start && whole.charAt(end - 1) == '\n') return end - 1;
        return Lines.trim(whole, start, end);
    }

    public final int getLineBottom(int line) { return getLineTop(line + 1); }
    public int getLineBottom(int line, boolean spacing) { return getLineTop(line + 1) - (spacing ? 0 : getLineExtra(line)); }
    public final int getLineBaseline(int line) { return getLineTop(line + 1) - getLineDescent(line); }
    public final int getLineAscent(int line) { return getLineTop(line) - getLineBaseline(line); }
    public int getLineExtra(int line) { return 0; }
    public int getOffsetToLeftOf(int offset) { return TextUtils.getOffsetBefore(text, offset); }
    public int getOffsetToRightOf(int offset) { return TextUtils.getOffsetAfter(text, offset); }

    /** Whether a cursor after the spaces at the end of a line has to stay inside. */
    public boolean shouldClampCursor(int line) {
        Alignment to = getParagraphAlignment(line);
        return to == Alignment.ALIGN_LEFT || to == Alignment.ALIGN_NORMAL && getParagraphDirection(line) > 0;
    }

    public void getCursorPath(int point, Path out, CharSequence editingBuffer) {
        out.reset();
        int line = getLineForOffset(point);
        float x = Math.max(0.5f, getPrimaryHorizontal(point, shouldClampCursor(line)) - 0.5f);
        out.moveTo(x, getLineTop(line));
        out.lineTo(x, getLineBottom(line, false));
    }

    public void getSelectionPath(int start, int end, Path out) {
        out.reset();
        getSelection(start, end, (left, top, right, bottom, layout) -> out.addRect(left, top, right, bottom, Path.Direction.CW));
    }

    public final void getSelection(int start, int end, SelectionRectangleConsumer consumer) {
        if (start == end) return;
        if (end < start) {
            int other = end;
            end = start;
            start = other;
        }
        int first = getLineForOffset(start), last = getLineForOffset(end), kind = TEXT_SELECTION_LAYOUT_LEFT_TO_RIGHT;
        float from = left(first) + along(first, start);
        int top = getLineTop(first);
        if (first == last) {
            consumer.accept(from, top, left(first) + along(first, end), getLineBottom(first, false), kind);
            return;
        }
        // The lines before the last one are chosen up to the edge.
        consumer.accept(from, top, Math.max(width, from), getLineBottom(first), kind);
        if (last > first + 1) consumer.accept(0, getLineTop(first + 1), width, getLineBottom(last - 1), kind);
        float until = left(last) + along(last, end);
        if (until > 0) consumer.accept(Math.min(0, left(last)), getLineTop(last), until, getLineBottom(last, false), kind);
    }

    public final Alignment getParagraphAlignment(int line) {
        if (!runs().aligned) return align;
        int start = getLineStart(line);
        AlignmentSpan[] all = runs.paragraph(start, getLineStart(line + 1), AlignmentSpan.class);
        return all.length == 0 ? align : all[all.length - 1].getAlignment();
    }

    public final int getParagraphLeft(int line) { return getParagraphDirection(line) < 0 ? 0 : margin(line); }
    public final int getParagraphRight(int line) { return getParagraphDirection(line) > 0 ? width : width - margin(line); }
    protected final boolean isSpanned() { return text instanceof Spanned; }
}
