// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.style.AlignmentSpan;
import android.text.style.CharacterStyle;
import android.text.style.LeadingMarginSpan;
import android.text.style.LineBackgroundSpan;
import android.text.style.LineHeightSpan;
import android.text.style.MetricAffectingSpan;
import android.text.style.ParagraphStyle;
import android.text.style.ReplacementSpan;
import android.text.style.TabStopSpan;
import java.util.Arrays;

/** Measures and draws parts of a line in which letters may look different. */
final class Runs {
    final CharSequence text;
    final TextPaint paint;
    /** The letters alone. */
    String whole;
    /** What there is at all, so that plain texts skip the rest. */
    boolean fancy, sized, tabs, margins, aligned, heights, grounds;
    Spanned spanned;
    private int edition;
    /** Where the looks change, what is set on each part, and what is shown instead of it. */
    private int[] edges;
    private CharacterStyle[][] styles;
    private ReplacementSpan[] instead;
    private boolean replaced;
    private TextPaint work;
    private Paint ground;
    /** Where tabs of the paragraph at hand go to, or null. */
    int[] stops;

    Runs(CharSequence text, TextPaint paint) {
        this.text = text;
        this.paint = paint;
        if (text instanceof Spanned) spanned = (Spanned) text;
        look();
    }

    static int edition(CharSequence text) {
        if (text instanceof petrel.Changing) return ((petrel.Changing) text).petrelEdition();
        return text instanceof Spanned ? -1 : 0;
    }

    /** Looks again if something changed, or might have. */
    void check(boolean always) {
        int now = spanned == null && !(text instanceof petrel.Changing) ? edition : edition(text);
        if (now != edition || now == -1 && always) look();
    }

    private void look() {
        whole = text.toString();
        edition = edition(text);
        tabs = whole.indexOf('\t') >= 0;
        fancy = sized = margins = aligned = heights = grounds = replaced = false;
        edges = null;
        if (spanned == null) return;
        int length = whole.length();
        for (ParagraphStyle one : spanned.getSpans(0, length, ParagraphStyle.class)) {
            if (one instanceof LeadingMarginSpan) margins = true;
            if (one instanceof AlignmentSpan) aligned = true;
            if (one instanceof LineHeightSpan) heights = true;
            if (one instanceof LineBackgroundSpan) grounds = true;
        }
        CharacterStyle[] all = spanned.getSpans(0, length, CharacterStyle.class);
        int n = 0;
        int[] from = new int[all.length], to = new int[all.length], marks = new int[all.length * 2 + 2];
        for (CharacterStyle one : all) {
            int a = Math.max(0, spanned.getSpanStart(one)), b = Math.min(length, spanned.getSpanEnd(one));
            if (a >= b) continue;
            all[n] = one;
            from[n] = a;
            to[n] = b;
            marks[2 * n + 2] = a;
            marks[2 * n++ + 3] = b;
            if (one instanceof MetricAffectingSpan) sized = true;
            if (one instanceof ReplacementSpan) replaced = true;
        }
        if (n == 0) return;
        fancy = true;
        marks[1] = length;
        Arrays.sort(marks, 0, 2 * n + 2);
        int m = 0;
        for (int i = 0; i < 2 * n + 2; i++) if (i == 0 || marks[i] != marks[m - 1]) marks[m++] = marks[i];
        if (replaced) {
            // What is replaced is one thing, whatever else is set on a part of it.
            for (int k = 0; k < n; k++) {
                if (!(all[k] instanceof ReplacementSpan)) continue;
                int left = 0;
                for (int i = 0; i < m; i++) if (marks[i] <= from[k] || marks[i] >= to[k]) marks[left++] = marks[i];
                m = left;
            }
        }
        edges = Arrays.copyOf(marks, m);
        styles = new CharacterStyle[m][];
        instead = new ReplacementSpan[m];
        int[] counts = new int[m];
        for (int k = 0; k < n; k++) for (int i = run(from[k]); i < m && edges[i] < to[k]; i++) counts[i]++;
        for (int i = 0; i < m; i++) if (counts[i] > 0) styles[i] = new CharacterStyle[counts[i]];
        Arrays.fill(counts, 0);
        for (int k = 0; k < n; k++) {
            for (int i = run(from[k]); i < m && edges[i] < to[k]; i++) {
                styles[i][counts[i]++] = all[k];
                if (all[k] instanceof ReplacementSpan) instead[i] = (ReplacementSpan) all[k];
            }
        }
    }

    /** The part in which a letter is. */
    private int run(int at) {
        int i = Arrays.binarySearch(edges, at);
        return i >= 0 ? i : -i - 2;
    }

    /** Whether a line must not end here. */
    boolean inside(int at) {
        if (!replaced) return false;
        int r = run(at);
        return instead[r] != null && edges[r] != at;
    }

    /** How the letters of a part look, or null if they are as all. */
    private TextPaint dressed(int r, boolean draw) {
        CharacterStyle[] all = styles[r];
        if (all == null) return null;
        TextPaint out = work;
        if (out == null) out = work = new TextPaint();
        out.set(paint);
        for (CharacterStyle one : all) {
            if (one instanceof ReplacementSpan) continue;
            if (draw) one.updateDrawState(out);
            else if (one instanceof MetricAffectingSpan) ((MetricAffectingSpan) one).updateMeasureState(out);
        }
        return out;
    }

    private float tab(float x) {
        if (stops != null) for (int one : stops) if (one > x) return one;
        float step = Math.max(20, 4 * paint.measureText(" "));
        return ((int) (x / step) + 1) * step;
    }

    /** How wide a part is that begins at `x` of its line. */
    float width(int start, int end, float x) {
        if (start >= end) return 0;
        if (!sized && !tabs) return paint.measureText(whole, start, end);
        return go(null, start, end, x, 0, 0, 0, 0, 0) - x;
    }

    /** Draws a part, and gives the place after it, if something has to be known about it. */
    float draw(Canvas canvas, int start, int end, float x, float origin, int top, int base, int bottom, float stretch) {
        if (start >= end) return x;
        return go(canvas, start, end, x - origin, origin, top, base, bottom, stretch) + origin;
    }

    /** Adds the space that lines made even have between words. */
    private float gaps(int start, int end, float stretch) {
        if (stretch == 0) return 0;
        int n = 0;
        for (int i = start; i < end; i++) if (whole.charAt(i) == ' ') n++;
        return n * stretch;
    }

    private float go(Canvas canvas, int start, int end, float x, float origin, int top, int base, int bottom, float stretch) {
        int r = edges == null ? 0 : run(start);
        for (int at = start; at < end; r++) {
            int until = edges == null ? end : Math.min(end, edges[r + 1]);
            TextPaint with = edges == null || !sized && canvas == null ? null : dressed(r, canvas != null);
            if (with == null) with = paint;
            if (edges != null && instead[r] != null) {
                if (at == edges[r] && until == edges[r + 1]) {
                    int wide = instead[r].getSize(with, text, at, until, null);
                    if (canvas != null) {
                        ground(canvas, with, x + origin, wide, top, bottom);
                        instead[r].draw(canvas, text, at, until, x + origin, top, base, bottom, with);
                    }
                    x += wide;
                }
                at = until;
                continue;
            }
            while (at < until) {
                int next = tabs ? whole.indexOf('\t', at) : -1;
                if (next == at) {
                    float to = tab(x);
                    if (canvas != null) ground(canvas, with, x + origin, to - x, top, bottom);
                    x = to;
                    at++;
                    continue;
                }
                if (next < 0 || next > until) next = until;
                x = piece(canvas, at, next, x, origin, top, base, bottom, stretch, with);
                at = next;
            }
        }
        return x;
    }

    private void ground(Canvas canvas, TextPaint with, float x, float wide, int top, int bottom) {
        if (with.bgColor == 0) return;
        if (ground == null) ground = new Paint();
        ground.setColor(with.bgColor);
        canvas.drawRect(x, top, x + wide, bottom, ground);
    }

    private float piece(Canvas canvas, int at, int next, float x, float origin, int top, int base, int bottom, float stretch, TextPaint with) {
        float wide = with.measureText(whole, at, next) + gaps(at, next, stretch);
        if (canvas == null) return x + wide;
        ground(canvas, with, x + origin, wide, top, bottom);
        float y = base + with.baselineShift;
        if (with.underlineColor != 0) {
            if (ground == null) ground = new Paint();
            ground.setColor(with.underlineColor);
            float line = y + with.getUnderlinePosition();
            canvas.drawRect(x + origin, line, x + origin + wide, line + with.getUnderlineThickness(), ground);
        }
        if (stretch == 0) {
            canvas.drawText(whole, at, next, x + origin, y, with);
            return x + wide;
        }
        for (int i = at; i < next; ) {
            int space = whole.indexOf(' ', i), word = space < 0 || space >= next ? next : space + 1;
            canvas.drawText(whole, i, word, x + origin, y, with);
            x += with.measureText(whole, i, word) + gaps(i, word, stretch);
            i = word;
        }
        return x;
    }

    /** The sign for what is left out looks as the first letter of that. */
    float dots(Canvas canvas, String dots, int at, float x, int top, int base, int bottom) {
        TextPaint with = null;
        if (edges != null && at < whole.length()) with = dressed(run(at), canvas != null);
        if (with == null) with = paint;
        float wide = with.measureText(dots);
        if (canvas != null) {
            ground(canvas, with, x, wide, top, bottom);
            canvas.drawText(dots, x, base + with.baselineShift, with);
        }
        return wide;
    }

    /** Makes room for the highest and the lowest letters of a part. */
    void metrics(int start, int end, Paint.FontMetricsInt out) {
        if (!sized || start >= end) {
            paint.getFontMetricsInt(out);
            return;
        }
        Paint.FontMetricsInt one = new Paint.FontMetricsInt();
        out.top = out.ascent = out.descent = out.bottom = 0;
        for (int r = run(start); r < edges.length - 1 && edges[r] < end; r++) {
            TextPaint with = dressed(r, false);
            if (with == null) with = paint;
            with.getFontMetricsInt(one);
            if (instead[r] != null) instead[r].getSize(with, text, edges[r], edges[r + 1], one);
            int shift = with.baselineShift, up = Math.min(0, shift), down = Math.max(0, shift);
            out.top = Math.min(out.top, one.top + up);
            out.ascent = Math.min(out.ascent, one.ascent + up);
            out.descent = Math.max(out.descent, one.descent + down);
            out.bottom = Math.max(out.bottom, one.bottom + down);
        }
    }

    /** The last place up to which a part is not wider than `room`. */
    int lastThatFits(int start, int end, float room) {
        int low = start, high = end;
        float least = 0, most = width(start, end, 0);
        if (most <= room) return end;
        for (int turn = 0; high - low > 1; turn++) {
            int middle = turn > 5 || most <= least ? low + high >> 1 : low + (int) ((room - least) * (high - low) / (most - least));
            middle = Math.max(low + 1, Math.min(high - 1, middle));
            float wide = width(start, middle, 0);
            if (wide <= room) {
                low = middle;
                least = wide;
            } else {
                high = middle;
                most = wide;
            }
        }
        while (low > start && (!Clusters.borders(whole, low) || inside(low))) low--;
        return low;
    }

    /** The first place from which on a part is not wider than `room`. */
    int firstThatFits(int start, int end, float room) {
        int low = start, high = end;
        if (width(start, end, 0) <= room) return start;
        while (high - low > 1) {
            int middle = low + high >> 1;
            if (width(middle, end, 0) <= room) high = middle;
            else low = middle;
        }
        while (high < end && (!Clusters.borders(whole, high) || inside(high))) high++;
        return high;
    }

    /** What is set on the paragraph that begins here. */
    <T> T[] paragraph(int start, int end, Class<T> type) {
        if (spanned == null) return null;
        T[] out = spanned.getSpans(start, end, type);
        if (start != end || start == 0) return out;
        return TextUtils.removeEmptySpans(out, spanned, type);
    }

    void stops(int start, int end) {
        stops = null;
        if (!tabs || spanned == null) return;
        TabStopSpan[] all = paragraph(start, end, TabStopSpan.class);
        if (all.length == 0) return;
        stops = new int[all.length];
        for (int i = 0; i < all.length; i++) stops[i] = all[i].getTabStop();
        Arrays.sort(stops);
    }
}
