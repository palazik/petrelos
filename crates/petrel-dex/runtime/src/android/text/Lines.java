// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Paint;
import android.text.style.LeadingMarginSpan;
import android.text.style.LineHeightSpan;
import java.util.Arrays;

/** Where the lines of a text begin, and how it is broken into them. */
final class Lines {
    static final int TAB = 1, RTL = 2;

    /** For each line its first letter, its top, and how far it goes below where the letters stand, with the extra space; one more for the end. */
    int[] start = new int[5], top = new int[5], descent = new int[5], extra = new int[5], dots = new int[5], dotted = new int[5], marks = new int[5];
    /** How wide the letters are, without spaces at the end. */
    float[] wide = new float[5];
    int count, topPadding, bottomPadding;
    boolean full;

    Runs runs;
    TextDirectionHeuristic way;
    int width, dotsWidth, most = Integer.MAX_VALUE;
    float times = 1, add;
    boolean pad = true;
    TextUtils.TruncateAt where;
    int[] leftIndents, rightIndents;

    private final Paint.FontMetricsInt fm = new Paint.FontMetricsInt();
    private int plainTop, plainAscent, plainDescent, plainBottom;
    private LineHeightSpan[] heights;
    private int[] heightStarts;
    /** How wide the line that `breakAt` found is. */
    private float found;

    private void room() {
        int size = start.length;
        if (count + 2 < size) return;
        size *= 2;
        start = Arrays.copyOf(start, size);
        top = Arrays.copyOf(top, size);
        descent = Arrays.copyOf(descent, size);
        extra = Arrays.copyOf(extra, size);
        dots = Arrays.copyOf(dots, size);
        dotted = Arrays.copyOf(dotted, size);
        marks = Arrays.copyOf(marks, size);
        wide = Arrays.copyOf(wide, size);
    }

    /** How the lines of `other` are made. */
    void like(Lines other) {
        runs = other.runs;
        way = other.way;
        width = other.width;
        dotsWidth = other.dotsWidth;
        times = other.times;
        add = other.add;
        pad = other.pad;
        where = other.where;
        leftIndents = other.leftIndents;
        rightIndents = other.rightIndents;
    }

    int lineOf(int offset) {
        int low = 0, high = count;
        while (high - low > 1) {
            int middle = low + high >> 1;
            if (start[middle] > offset) high = middle;
            else low = middle;
        }
        return low;
    }

    int lineAt(int y) {
        int low = 0, high = count;
        while (high - low > 1) {
            int middle = low + high >> 1;
            if (top[middle] > y) high = middle;
            else low = middle;
        }
        return low;
    }

    /** Breaks whole paragraphs. `tail` is whether the text ends there. */
    void lay(int from, int to, boolean tail) {
        String text = runs.whole;
        runs.paint.getFontMetricsInt(fm);
        plainTop = fm.top;
        plainAscent = fm.ascent;
        plainDescent = fm.descent;
        plainBottom = fm.bottom;
        int at = from;
        do {
            int next = text.indexOf('\n', at), end = next < 0 || next >= to ? to : next + 1;
            paragraph(at, end);
            at = end;
        } while (at < to && !full);
        if (tail && !full && from < to && text.charAt(to - 1) == '\n' && count < most) paragraph(to, to);
    }

    private static int indent(int[] list, int line) { return list == null || list.length == 0 ? 0 : list[Math.min(line, list.length - 1)]; }
    int indents(int line) { return indent(leftIndents, line) + indent(rightIndents, line); }
    int leftIndent(int line) { return indent(leftIndents, line); }
    int rightIndent(int line) { return indent(rightIndents, line); }

    private void paragraph(int from, int to) {
        String text = runs.whole;
        int length = text.length(), end = to > from && text.charAt(to - 1) == '\n' ? to - 1 : to;
        int first = 0, rest = 0, firsts = 1, begin = count;
        heights = null;
        runs.stops(from, to);
        if (runs.margins) {
            for (LeadingMarginSpan one : runs.paragraph(from, to, LeadingMarginSpan.class)) {
                first += one.getLeadingMargin(true);
                rest += one.getLeadingMargin(false);
                if (one instanceof LeadingMarginSpan.LeadingMarginSpan2) {
                    int from2 = runs.spanned.getSpanStart(one), before = from2 < from ? begin - lineOf(from2) : 0;
                    firsts = Math.max(firsts, ((LeadingMarginSpan.LeadingMarginSpan2) one).getLeadingMarginLineCount() - before);
                }
            }
        }
        if (runs.heights) {
            heights = runs.paragraph(from, to, LineHeightSpan.class);
            heightStarts = new int[heights.length];
            for (int i = 0; i < heights.length; i++) {
                int at = runs.spanned.getSpanStart(heights[i]);
                heightStarts[i] = at < from && count > 0 && at >= start[0] ? top[lineOf(at)] : top[count];
            }
        }
        int mark = way != null && to > from && way.isRtl(text, from, to - from) ? RTL : 0;
        boolean end2 = where == TextUtils.TruncateAt.END || where == TextUtils.TruncateAt.END_SMALL;
        boolean may = where != null && (end2 || most == 1 && where != TextUtils.TruncateAt.MARQUEE);
        int at = from;
        do {
            int margin = count - begin < firsts ? first : rest, room = width - margin - indents(count), stop = trim(text, at, end);
            float all = runs.width(at, stop, 0);
            if (may && count + 1 >= most && (all > dotsRoom(margin) || to < length)) {
                line(at, to, end, all, mark, dotsRoom(margin));
                full = true;
                return;
            }
            if (all <= room) {
                boolean only = where != null && where != TextUtils.TruncateAt.MARQUEE && to == length && (count == 0 || end2);
                line(at, to, end, all, mark, only ? dotsRoom(margin) : -1);
                return;
            }
            int next = breakAt(text, at, stop, room, all);
            line(at, next, next, found, mark, -1);
            at = next;
        } while (at < trim(text, at, end));
        // Spaces that are left over stay on the line before.
        if (at < to) start[count] = to;
    }

    private int dotsRoom(int margin) { return Math.min(width, dotsWidth) - margin - indents(count); }

    static int trim(String text, int from, int to) {
        while (to > from && space(text.charAt(to - 1))) to--;
        return to;
    }

    private static boolean space(char c) { return c == ' ' || c == '\t' || c == '\u3000' || c >= '\u2000' && c <= '\u200a' && c != '\u2007' || c == '\u1680' || c == '\u205f'; }

    private static boolean wideLetter(char c) { return c >= '\u2e80' && c <= '\ud7af' || c >= '\uf900' && c <= '\ufaff' || c >= '\uff01' && c <= '\uff9f'; }

    /** Whether a line may end before this letter. */
    private boolean breaks(String text, int at) {
        char before = text.charAt(at - 1), after = text.charAt(at);
        if (space(after)) return false;
        boolean out;
        if (space(before) || before == '\u200b') {
            out = true;
        } else if (before == '-' || before == '\u2010' || before == '\u2013') {
            out = !(after >= '0' && after <= '9') && at > 1 && !space(text.charAt(at - 2)) && after != '-' && Character.isLetterOrDigit(after);
        } else if (before == '\u2014' || before == '/') {
            out = Character.isLetter(after);
        } else if (before == '\ufffc' || after == '\ufffc') {
            out = "\u00a0\u2060,.!?:;)".indexOf(after) < 0 && before != '\u00a0' && before != '\u2060' && before != '(';
        } else if (before < '\u2e80' && after < '\u2e80') {
            return false;
        } else if (wideLetter(before) || wideLetter(after)) {
            out = "\u3001\u3002\uff0c\uff0e\uff01\uff1f\uff1a\uff1b\u300d\u300f\uff09\u3011\u3015\u3009\u300b\u30fc\u3005\u3041\u3043\u3045\u3047\u3049\u3063\u3083\u3085\u3087\u30a1\u30a3\u30a5\u30a7\u30a9\u30c3\u30e3\u30e5\u30e7)],.!?:;\u201d\u2019\u00a0\u2060".indexOf(after) < 0
                && "\u300c\u300e\uff08\u3010\u3014\u3008\u300a([\u201c\u2018\u00a0\u2060".indexOf(before) < 0;
        } else {
            return false;
        }
        return out && !runs.inside(at);
    }

    /** The last place between words where a line of `room` may end; `all` is how wide the whole rest is, up to `stop`. */
    private int breakAt(String text, int at, int stop, int room, float all) {
        float each = all / (stop - at);
        int fit = at, over = stop, guess = at + (int) (room / each);
        found = 0;
        while (over - fit >= 2) {
            guess = Math.max(fit + 1, Math.min(over - 1, guess));
            int next = guess;
            while (next > fit && !breaks(text, next)) next--;
            if (next <= fit) {
                next = guess + 1;
                while (next < over && !breaks(text, next)) next++;
                if (next >= over) break;
            }
            float wide = runs.width(at, trim(text, at, next), 0);
            if (wide <= room) {
                fit = next;
                found = wide;
                guess = next + (int) ((room - wide) / each);
            } else {
                over = next;
                guess = at + (int) ((next - at) * (room / wide));
            }
        }
        if (fit > at) return fit;
        // Not even one word fits.
        fit = runs.lastThatFits(at, over, room);
        if (fit <= at) {
            fit = Clusters.after(text, at);
            while (fit < stop && runs.inside(fit)) fit++;
        }
        found = runs.width(at, fit, 0);
        return fit;
    }

    /** Adds a line. What does not fit into `limit` is left out, if that is not below zero. */
    private void line(int from, int to, int end, float all, int mark, int limit) {
        room();
        String text = runs.whole;
        int length = text.length(), n = count, v = top[n];
        if (runs.sized) {
            runs.metrics(from, end > from ? end : Math.min(length, from + 1), fm);
        } else {
            fm.top = plainTop;
            fm.ascent = plainAscent;
            fm.descent = plainDescent;
            fm.bottom = plainBottom;
        }
        if (heights != null) {
            for (int i = 0; i < heights.length; i++) {
                LineHeightSpan one = heights[i];
                if (runs.spanned.getSpanStart(one) >= to && to > from || runs.spanned.getSpanEnd(one) < from) continue;
                if (one instanceof LineHeightSpan.WithDensity) {
                    ((LineHeightSpan.WithDensity) one).chooseHeight(runs.text, from, to, heightStarts[i], v, fm, runs.paint);
                } else {
                    one.chooseHeight(runs.text, from, to, heightStarts[i], v, fm);
                }
            }
        }
        dots[n] = dotted[n] = 0;
        boolean cut = limit >= 0 && (all > limit || to < length && count + 1 >= most);
        if (cut) {
            leaveOut(from, end, to, limit);
            all = wide[n];
        }
        boolean last = cut && count + 1 >= most || to == length && (from == length || text.charAt(length - 1) != '\n');
        int above = fm.ascent, below = fm.descent;
        if (from == 0) {
            topPadding = fm.top - fm.ascent;
            if (pad) above = fm.top;
        }
        if (last) {
            bottomPadding = fm.bottom - fm.descent;
            if (pad) below = fm.bottom;
        }
        int more = 0;
        if (!last && (times != 1 || add != 0)) {
            double exact = (below - above) * (times - 1.0) + add;
            more = exact >= 0 ? (int) (exact + 0.5) : -(int) (-exact + 0.5);
        }
        start[n] = from;
        descent[n] = below + more;
        extra[n] = more;
        wide[n] = all;
        int tab = runs.tabs ? text.indexOf('\t', from) : -1;
        marks[n] = tab >= 0 && tab < end ? mark | TAB : mark;
        count++;
        start[count] = to;
        top[count] = v + below - above + more;
    }

    private void leaveOut(int from, int end, int to, int limit) {
        String sign = TextUtils.getEllipsisString(where);
        float room = limit - runs.dots(null, sign, from, 0, 0, 0, 0);
        int left = from, right = to;
        if (room > 0 && where == TextUtils.TruncateAt.START) {
            right = runs.firstThatFits(from, end, room);
        } else if (room > 0 && where == TextUtils.TruncateAt.MIDDLE) {
            right = runs.firstThatFits(from, end, room / 2);
            left = runs.lastThatFits(from, right, room - runs.width(right, end, 0));
        } else if (room > 0) {
            left = runs.lastThatFits(from, end, room);
        }
        dots[count] = left - from;
        dotted[count] = right - left;
        wide[count] = runs.width(from, left, 0) + limit - room + runs.width(right, end, 0);
    }

    /** Puts other lines in the place of some, and moves those after them by a number of letters. */
    void splice(int first, int after, Lines other, int letters) {
        int grown = other.count - (after - first), rest = count - after + 1, high = top[first];
        int down = high + other.top[other.count] - top[after];
        int size = count + grown + 2;
        if (size > start.length) {
            int keep = count;
            count = size * 3 / 2;
            while (start.length < count + 2) room();
            count = keep;
        }
        int[][] all = {start, top, descent, extra, dots, dotted, marks}, come = {other.start, other.top, other.descent, other.extra, other.dots, other.dotted, other.marks};
        for (int i = 0; i < all.length; i++) {
            System.arraycopy(all[i], after, all[i], after + grown, rest);
            System.arraycopy(come[i], 0, all[i], first, other.count);
        }
        System.arraycopy(wide, after, wide, after + grown, rest);
        System.arraycopy(other.wide, 0, wide, first, other.count);
        count += grown;
        if (high != 0) for (int i = first; i < after + grown; i++) top[i] += high;
        if (letters != 0 || down != 0) {
            for (int i = after + grown; i <= count; i++) {
                start[i] += letters;
                top[i] += down;
            }
        }
    }
}
