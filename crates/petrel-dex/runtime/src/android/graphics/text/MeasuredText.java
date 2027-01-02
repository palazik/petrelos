// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.text;

import android.graphics.Paint;
import android.graphics.Rect;
import java.util.ArrayList;

/** A text in pieces that look different, and how wide each letter of it is. */
public class MeasuredText {
    /** One piece. What takes the place of text has a width, and no letters. */
    private static final class Run {
        final int start, end;
        final Paint paint;
        final boolean letters;
        Run(int start, int end, Paint paint, boolean letters) { this.start = start; this.end = end; this.paint = new Paint(paint); this.letters = letters; }
    }

    private final char[] text;
    private final ArrayList<Run> runs;
    private final float[] widths;

    private MeasuredText(char[] text, ArrayList<Run> runs, float[] widths) { this.text = text; this.runs = runs; this.widths = widths; }

    private void check(int start, int end) {
        if (start < 0 || start > text.length) throw new IllegalArgumentException("start(" + start + ") must be 0 <= start <= " + text.length);
        if (end < 0 || end > text.length) throw new IllegalArgumentException("end(" + end + ") must be 0 <= end <= " + text.length);
        if (start > end) throw new IllegalArgumentException("start(" + start + ") is larger than end(" + end + ")");
    }

    public float getWidth(int start, int end) {
        check(start, end);
        float sum = 0;
        for (int i = start; i < end; i++) sum += widths[i];
        return sum;
    }

    public float getCharWidthAt(int index) {
        if (index < 0 || index >= text.length) throw new IllegalArgumentException("offset(" + index + ") is out of range of [0, " + (text.length - 1) + "]");
        return widths[index];
    }

    public void getBounds(int start, int end, Rect out) {
        check(start, end);
        out.setEmpty();
        float x = 0;
        Rect one = new Rect();
        for (Run run : runs) {
            int from = Math.max(start, run.start), to = Math.min(end, run.end);
            if (from >= to) continue;
            if (run.letters) {
                run.paint.getTextBounds(text, from, to - from, one);
                one.offset(Math.round(x), 0);
                out.union(one);
            }
            x += getWidth(from, to);
        }
    }

    public void getFontMetricsInt(int start, int end, Paint.FontMetricsInt out) {
        check(start, end);
        boolean any = false;
        Paint.FontMetricsInt one = new Paint.FontMetricsInt();
        for (Run run : runs) {
            if (!run.letters || Math.max(start, run.start) >= Math.min(end, run.end)) continue;
            run.paint.getFontMetricsInt(one);
            out.top = any ? Math.min(out.top, one.top) : one.top;
            out.ascent = any ? Math.min(out.ascent, one.ascent) : one.ascent;
            out.descent = any ? Math.max(out.descent, one.descent) : one.descent;
            out.bottom = any ? Math.max(out.bottom, one.bottom) : one.bottom;
            any = true;
        }
    }

    public static final class Builder {
        public static final int HYPHENATION_MODE_NONE = 0, HYPHENATION_MODE_NORMAL = 1, HYPHENATION_MODE_FAST = 2;
        private final char[] text;
        private final ArrayList<Run> runs = new ArrayList<>();
        private final float[] widths;
        private int at;
        private boolean done;

        public Builder(char[] text) {
            if (text == null) throw new NullPointerException();
            this.text = text;
            widths = new float[text.length];
        }

        public Builder(MeasuredText from) { this(from.text); }

        private void next(Paint paint, int length) {
            if (paint == null) throw new NullPointerException();
            if (length <= 0) throw new IllegalArgumentException("length can not be negative");
            if (at + length > text.length) throw new IllegalArgumentException("Style exceeds the text length");
        }

        public Builder appendStyleRun(Paint paint, int length, boolean rtl) { return appendStyleRun(paint, null, length, rtl); }

        public Builder appendStyleRun(Paint paint, LineBreakConfig how, int length, boolean rtl) {
            next(paint, length);
            float[] out = new float[length];
            paint.getTextWidths(text, at, length, out);
            System.arraycopy(out, 0, widths, at, length);
            runs.add(new Run(at, at += length, paint, true));
            return this;
        }

        public Builder appendReplacementRun(Paint paint, int length, float width) {
            next(paint, length);
            widths[at] = width;
            runs.add(new Run(at, at += length, paint, false));
            return this;
        }

        public Builder setComputeHyphenation(boolean on) { return this; }
        public Builder setComputeHyphenation(int mode) { return this; }
        public Builder setComputeLayout(boolean on) { return this; }

        public MeasuredText build() {
            if (done) throw new IllegalStateException("Builder can not be reused.");
            done = true;
            if (at != text.length) throw new IllegalStateException("Style info has not been provided for all text.");
            return new MeasuredText(text, runs, widths);
        }
    }
    public char[] petrelText() { return text; }
}
