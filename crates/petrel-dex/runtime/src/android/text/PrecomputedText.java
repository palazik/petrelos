// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.text.LineBreakConfig;
import java.util.ArrayList;

/** A text that was looked at before. Here that costs so little that only the paragraphs are known. */
public class PrecomputedText implements Spannable, petrel.Changing {
    public static final class Params {
        private final TextPaint paint;
        private final TextDirectionHeuristic way;
        private final int strategy, hyphens;
        private final LineBreakConfig config;

        public static class Builder {
            private final TextPaint paint;
            private TextDirectionHeuristic way = TextDirectionHeuristics.FIRSTSTRONG_LTR;
            private int strategy = Layout.BREAK_STRATEGY_HIGH_QUALITY, hyphens = Layout.HYPHENATION_FREQUENCY_NORMAL;
            private LineBreakConfig config = LineBreakConfig.NONE;

            public Builder(TextPaint paint) {
                this.paint = paint;
            }

            public Builder(Params from) {
                paint = from.paint;
                way = from.way;
                strategy = from.strategy;
                hyphens = from.hyphens;
                config = from.config;
            }

            public Builder setBreakStrategy(int strategy) {
                this.strategy = strategy;
                return this;
            }

            public Builder setHyphenationFrequency(int frequency) {
                hyphens = frequency;
                return this;
            }

            public Builder setTextDirection(TextDirectionHeuristic way) {
                this.way = way;
                return this;
            }

            public Builder setLineBreakConfig(LineBreakConfig config) {
                this.config = config;
                return this;
            }

            public Params build() { return new Params(this); }
        }

        private Params(Builder b) {
            paint = b.paint;
            way = b.way;
            strategy = b.strategy;
            hyphens = b.hyphens;
            config = b.config;
        }

        public TextPaint getTextPaint() { return paint; }
        public TextDirectionHeuristic getTextDirection() { return way; }
        public int getBreakStrategy() { return strategy; }
        public int getHyphenationFrequency() { return hyphens; }
        public LineBreakConfig getLineBreakConfig() { return config; }

        public boolean equals(Object other) {
            if (!(other instanceof Params)) return false;
            Params one = (Params) other;
            TextPaint a = paint, b = one.paint;
            return one.way == way && one.strategy == strategy && one.hyphens == hyphens && a.getTextSize() == b.getTextSize() && a.getTextScaleX() == b.getTextScaleX()
                && a.getTextSkewX() == b.getTextSkewX() && a.getLetterSpacing() == b.getLetterSpacing() && a.getFlags() == b.getFlags()
                && (a.getTypeface() == null ? b.getTypeface() == null : a.getTypeface().equals(b.getTypeface()));
        }

        public int hashCode() { return (Float.hashCode(paint.getTextSize()) * 31 + strategy) * 31 + hyphens; }
        public String toString() { return "{textSize=" + paint.getTextSize() + ", textDir=" + way + ", breakStrategy=" + strategy + ", hyphenationFrequency=" + hyphens + "}"; }
    }

    private final SpannableString text;
    private final Params params;
    private final int[] ends;

    private PrecomputedText(CharSequence text, Params params) {
        this.text = new SpannableString(text, true);
        this.params = params;
        ArrayList<Integer> all = new ArrayList<>();
        String whole = this.text.toString();
        for (int at = 0; at < whole.length(); ) {
            int next = whole.indexOf('\n', at);
            at = next < 0 ? whole.length() : next + 1;
            all.add(at);
        }
        ends = new int[all.size()];
        for (int i = 0; i < ends.length; i++) ends[i] = all.get(i);
    }

    public static PrecomputedText create(CharSequence text, Params params) {
        if (text == null || params == null) throw new NullPointerException();
        return new PrecomputedText(text, params);
    }

    public CharSequence getText() { return text; }
    public int getStart() { return 0; }
    public int getEnd() { return text.length(); }
    public Params getParams() { return params; }
    public int getParagraphCount() { return ends.length; }

    public int getParagraphStart(int index) {
        if (index < 0 || index >= ends.length) throw new IllegalArgumentException("paraIndex out of range: " + index);
        return index == 0 ? 0 : ends[index - 1];
    }

    public int getParagraphEnd(int index) {
        if (index < 0 || index >= ends.length) throw new IllegalArgumentException("paraIndex out of range: " + index);
        return ends[index];
    }

    public float getWidth(int start, int end) { return new Runs(text, params.paint).width(start, end, 0); }
    public void getFontMetricsInt(int start, int end, Paint.FontMetricsInt out) { new Runs(text, params.paint).metrics(start, end, out); }

    public void getBounds(int start, int end, Rect out) {
        Paint.FontMetricsInt fm = new Paint.FontMetricsInt();
        getFontMetricsInt(start, end, fm);
        out.set(0, fm.ascent, (int) Math.ceil(getWidth(start, end)), fm.descent);
    }

    private static void plain(Object what) {
        if (what instanceof android.text.style.MetricAffectingSpan) throw new IllegalArgumentException("MetricAffectingSpan can not be set to or removed from PrecomputedText.");
    }

    public void setSpan(Object what, int start, int end, int flags) {
        plain(what);
        text.setSpan(what, start, end, flags);
    }

    public void removeSpan(Object what) {
        plain(what);
        text.removeSpan(what);
    }

    public int petrelEdition() { return text.petrelEdition(); }
    public <T> T[] getSpans(int start, int end, Class<T> type) { return text.getSpans(start, end, type); }
    public int getSpanStart(Object tag) { return text.getSpanStart(tag); }
    public int getSpanEnd(Object tag) { return text.getSpanEnd(tag); }
    public int getSpanFlags(Object tag) { return text.getSpanFlags(tag); }
    public int nextSpanTransition(int start, int limit, Class type) { return text.nextSpanTransition(start, limit, type); }
    public int length() { return text.length(); }
    public char charAt(int at) { return text.charAt(at); }
    public CharSequence subSequence(int start, int end) { return create(text.subSequence(start, end), params); }
    public String toString() { return text.toString(); }
}
