// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Arrays;

/** A text that can change, with a gap where it was changed last. */
public class SpannableStringBuilder implements CharSequence, GetChars, Spannable, Editable, Appendable, GraphicsOperations, petrel.Changing {
    private static final InputFilter[] NO_FILTERS = {};

    final Spans spans = new Spans();
    private char[] letters;
    /** The gap is at `gap`, and as long as the letters do not fill their array. */
    private int gap, length, depth;
    private String whole;
    private InputFilter[] filters = NO_FILTERS;

    public SpannableStringBuilder() {
        this("");
    }

    public SpannableStringBuilder(CharSequence text) {
        this(text, 0, text.length());
    }

    public SpannableStringBuilder(CharSequence text, int start, int end) {
        Spans.check("SpannableStringBuilder", start, end, text.length());
        length = gap = end - start;
        letters = new char[length + 16];
        TextUtils.getChars(text, start, end, letters, 0);
        if (text instanceof Spanned) spans.copy((Spanned) text, start, end, -start, false);
    }

    public static SpannableStringBuilder valueOf(CharSequence source) {
        return source instanceof SpannableStringBuilder ? (SpannableStringBuilder) source : new SpannableStringBuilder(source);
    }

    public char charAt(int at) {
        if (at < 0 || at >= length) throw new IndexOutOfBoundsException("charAt: " + at + (at < 0 ? " < 0" : " >= length " + length));
        return letters[at < gap ? at : at + letters.length - length];
    }

    public int length() { return length; }
    public int petrelEdition() { return spans.edition; }

    /** Makes the gap begin at a place and have room for some more letters. */
    private void room(int at, int more) {
        int free = letters.length - length;
        if (free < more) {
            char[] now = new char[Math.max(length + more + 16, letters.length * 2)];
            int rest = length - gap;
            System.arraycopy(letters, 0, now, 0, gap);
            System.arraycopy(letters, letters.length - rest, now, now.length - rest, rest);
            letters = now;
            free = letters.length - length;
        }
        if (at < gap) System.arraycopy(letters, at, letters, at + free, gap - at);
        else if (at > gap) System.arraycopy(letters, gap + free, letters, gap, at - gap);
        gap = at;
    }

    public SpannableStringBuilder insert(int where, CharSequence text, int start, int end) { return replace(where, where, text, start, end); }
    public SpannableStringBuilder insert(int where, CharSequence text) { return replace(where, where, text, 0, text.length()); }
    public SpannableStringBuilder append(CharSequence text) { return replace(length, length, text, 0, text.length()); }
    public SpannableStringBuilder append(CharSequence text, int start, int end) { return replace(length, length, text, start, end); }
    public SpannableStringBuilder append(char text) { return append(String.valueOf(text)); }
    public SpannableStringBuilder replace(int start, int end, CharSequence text) { return replace(start, end, text, 0, text.length()); }

    public SpannableStringBuilder append(CharSequence text, Object what, int flags) {
        int start = length;
        append(text);
        setSpan(what, start, length, flags);
        return this;
    }

    public SpannableStringBuilder delete(int start, int end) {
        SpannableStringBuilder out = replace(start, end, "", 0, 0);
        if (length == 0 && letters.length > 4096) {
            letters = new char[16];
            gap = 0;
        }
        return out;
    }

    public void clear() {
        replace(0, length, "", 0, 0);
        for (int i = spans.count - 1; i >= 0; i--) {
            if (spans.what[i] instanceof NoCopySpan) continue;
            Object what = spans.what[i];
            int a = spans.from[i], b = spans.to[i];
            spans.remove(i);
            removed(what, a, b);
        }
    }

    public void clearSpans() {
        for (int i = spans.count - 1; i >= 0; i--) {
            Object what = spans.what[i];
            int a = spans.from[i], b = spans.to[i];
            spans.remove(i);
            removed(what, a, b);
        }
    }

    public SpannableStringBuilder replace(int start, int end, CharSequence text, int from, int to) {
        Spans.check("replace", start, end, length);
        for (InputFilter filter : filters) {
            CharSequence other = filter.filter(text, from, to, this, start, end);
            if (other != null) {
                text = other;
                from = 0;
                to = other.length();
            }
        }
        int old = end - start, now = to - from;
        if (old == 0 && now == 0) return this;
        TextWatcher[] watchers = spans.textWatchers == 0 ? null : getSpans(start, start + old, TextWatcher.class);
        if (watchers != null) {
            depth++;
            for (TextWatcher one : watchers) one.beforeTextChanged(this, start, old, now);
            depth--;
        }
        int[] before = spans.spanWatchers == 0 ? null : places();
        Object[] tags = before == null ? null : Arrays.copyOf(spans.what, spans.count);
        // A cursor inside of what goes away keeps its place in proportion.
        int a = 0, b = 0, aFlags = 0, bFlags = 0;
        boolean keep = old > 0 && now > 0;
        int s = keep ? getSpanStart(Selection.SELECTION_START) : -1, e = keep ? getSpanStart(Selection.SELECTION_END) : -1;
        boolean moveStart = s > start && s < end, moveEnd = e > start && e < end;

        change(start, end, text, from, to);

        if (moveStart) put(Selection.SELECTION_START, start + (int) ((long) (s - start) * now / old));
        if (moveEnd) put(Selection.SELECTION_END, start + (int) ((long) (e - start) * now / old));
        if (watchers != null) {
            depth++;
            for (TextWatcher one : watchers) one.onTextChanged(this, start, old, now);
            for (TextWatcher one : watchers) one.afterTextChanged(this);
            depth--;
        }
        if (before != null) tell(tags, before, start, end, now - old);
        return this;
    }

    private void put(Object tag, int at) {
        int i = spans.find(tag);
        if (i >= 0) spans.from[i] = spans.to[i] = at;
    }

    private int[] places() {
        int[] out = new int[spans.count * 2];
        System.arraycopy(spans.from, 0, out, 0, spans.count);
        System.arraycopy(spans.to, 0, out, spans.count, spans.count);
        return out;
    }

    /** Tells of spans that are not just a bit further on because of what was written before them. */
    private void tell(Object[] tags, int[] before, int start, int end, int grown) {
        int n = tags.length;
        for (int i = 0; i < n; i++) {
            int a = before[i], b = before[n + i], at = i < spans.count && spans.what[i] == tags[i] ? i : spans.find(tags[i]);
            if (at < 0) continue;
            int a2 = spans.from[at], b2 = spans.to[at];
            if (a2 == (a > end ? a + grown : a) && b2 == (b > end ? b + grown : b)) continue;
            if (a2 != a || b2 != b) changed(tags[i], a, b, a2, b2);
        }
    }

    /** Where a place goes when a part of the text is replaced. */
    private static int moved(int at, boolean point, int start, int end, int now) {
        if (at < start) return at;
        if (at > end) return at + now - (end - start);
        if (start == end || at > start && at < end) return point ? start + now : start;
        return at == start ? start : start + now;
    }

    private void change(int start, int end, CharSequence text, int from, int to) {
        int old = end - start, now = to - from;
        boolean spanned = text instanceof Spanned;
        // What is copied may be a part of this very text.
        Spans come = null;
        if (spanned) {
            come = new Spans();
            come.copy((Spanned) text, from, to, start - from, false);
        }
        char[] self = null;
        if (text == this) {
            self = new char[now];
            getChars(from, to, self, 0);
        }
        for (int i = spans.count - 1; i >= 0; i--) {
            int a = spans.from[i], b = spans.to[i];
            if (b < start) continue;
            int flags = spans.flags[i], kind = flags & SPAN_POINT_MARK_MASK;
            if (old > 0 && kind == SPAN_EXCLUSIVE_EXCLUSIVE && a >= start && b <= end && (now == 0 || a > start || b < end)) {
                Object what = spans.what[i];
                spans.remove(i);
                removed(what, a, b);
                continue;
            }
            if (kind == SPAN_PARAGRAPH) {
                a = a <= start ? a : a < end ? start + now : a + now - old;
                if (b > start || old > 0) b = b < end ? start + now : b + now - old;
                else if (b > 0 && charAt(b - 1) != '\n') b += now;
            } else {
                a = moved(a, (flags & 0x20) != 0, start, end, now);
                b = moved(b, (flags & 2) != 0, start, end, now);
            }
            spans.from[i] = a;
            spans.to[i] = Math.max(a, b);
        }
        room(start, Math.max(0, now - old));
        // The gap lies before what goes away, so taking that away only makes the gap longer.
        length -= old;
        if (self != null) System.arraycopy(self, 0, letters, start, now);
        else TextUtils.getChars(text, from, to, letters, start);
        gap += now;
        length += now;
        whole = null;
        spans.edition++;
        boundaries(start, start + now);
        if (come != null) {
            for (int i = 0; i < come.count; i++) {
                if (spans.find(come.what[i]) < 0) setSpan(come.what[i], come.from[i], come.to[i], come.flags[i] & ~SPAN_PARAGRAPH | paragraph(come, i));
            }
        }
    }

    /** A span for paragraphs that no longer fits to one becomes an ordinary one. */
    private int paragraph(Spans come, int i) {
        int kind = come.flags[i] & SPAN_PARAGRAPH;
        return kind != SPAN_PARAGRAPH || border(come.from[i]) && border(come.to[i]) ? kind : SPAN_EXCLUSIVE_EXCLUSIVE;
    }

    private boolean border(int at) { return at == 0 || at == length || charAt(at - 1) == '\n'; }

    /** Spans for paragraphs go to the next end of one. */
    private void boundaries(int start, int end) {
        for (int i = 0; i < spans.count; i++) {
            if ((spans.flags[i] & SPAN_PARAGRAPH) != SPAN_PARAGRAPH) continue;
            int a = spans.from[i], b = spans.to[i];
            while (!border(a)) a++;
            while (!border(b)) b++;
            spans.from[i] = a;
            spans.to[i] = Math.max(a, b);
        }
    }

    public void setSpan(Object what, int start, int end, int flags) {
        Spans.check("setSpan", start, end, length);
        if (what == null) throw new IllegalArgumentException("Span is null");
        int kind = flags & SPAN_POINT_MARK_MASK;
        if (kind == SPAN_PARAGRAPH) {
            if (!border(start)) throw new RuntimeException("PARAGRAPH span must start at paragraph boundary (" + start + " follows " + charAt(start - 1) + ")");
            if (!border(end)) throw new RuntimeException("PARAGRAPH span must end at paragraph boundary (" + end + " follows " + charAt(end - 1) + ")");
        }
        if (kind == SPAN_EXCLUSIVE_EXCLUSIVE && start == end) {
            android.util.Log.e("SpannableStringBuilder", "SPAN_EXCLUSIVE_EXCLUSIVE spans cannot have a zero length");
            return;
        }
        int at = spans.findOften(what);
        if (at < 0) {
            spans.add(what, start, end, flags);
            if (spans.spanWatchers > 0) for (SpanWatcher one : getSpans(start, end, SpanWatcher.class)) one.onSpanAdded(this, what, start, end);
            return;
        }
        int a = spans.from[at], b = spans.to[at];
        spans.from[at] = start;
        spans.to[at] = end;
        spans.flags[at] = flags;
        spans.edition++;
        if (spans.spanWatchers > 0) changed(what, a, b, start, end);
    }

    private void changed(Object what, int a, int b, int start, int end) {
        for (SpanWatcher one : getSpans(Math.min(Math.min(a, start), length), Math.min(Math.max(b, end), length), SpanWatcher.class)) {
            one.onSpanChanged(this, what, a, b, start, end);
        }
    }

    private void removed(Object what, int start, int end) {
        if (spans.spanWatchers > 0) for (SpanWatcher one : getSpans(start, end, SpanWatcher.class)) one.onSpanRemoved(this, what, start, end);
    }

    public void removeSpan(Object what) { removeSpan(what, 0); }

    public void removeSpan(Object what, int flags) {
        int at = spans.find(what);
        if (at < 0) return;
        int a = spans.from[at], b = spans.to[at];
        spans.remove(at);
        if ((flags & SPAN_INTERMEDIATE) == 0) removed(what, a, b);
    }

    public int getSpanStart(Object what) { int at = spans.find(what); return at < 0 ? -1 : spans.from[at]; }
    public int getSpanEnd(Object what) { int at = spans.find(what); return at < 0 ? -1 : spans.to[at]; }
    public int getSpanFlags(Object what) { int at = spans.find(what); return at < 0 ? 0 : spans.flags[at]; }
    public <T> T[] getSpans(int start, int end, Class<T> type) { return spans.get(start, end, type); }
    public <T> T[] getSpans(int start, int end, Class<T> type, boolean sorted) { return spans.get(start, end, type); }
    public int nextSpanTransition(int start, int limit, Class type) { return spans.next(start, limit, type); }
    public CharSequence subSequence(int start, int end) { return new SpannableStringBuilder(this, start, end); }

    public void getChars(int start, int end, char[] out, int at) {
        Spans.check("getChars", start, end, length);
        int first = Math.max(0, Math.min(end, gap) - start), free = letters.length - length;
        if (first > 0) System.arraycopy(letters, start, out, at, first);
        if (end > gap) System.arraycopy(letters, start + first + free, out, at + first, end - start - first);
    }

    public String toString() {
        if (whole == null) whole = substring(0, length);
        return whole;
    }

    public String substring(int start, int end) {
        Spans.check("substring", start, end, length);
        if (end <= gap) return new String(letters, start, end - start);
        if (start >= gap) return new String(letters, start + letters.length - length, end - start);
        char[] out = new char[end - start];
        getChars(start, end, out, 0);
        return new String(out);
    }

    public int getTextWatcherDepth() { return depth; }
    public void drawText(Canvas canvas, int start, int end, float x, float y, Paint paint) { canvas.drawText(toString(), start, end, x, y, paint); }
    public float measureText(int start, int end, Paint paint) { return paint.measureText(toString(), start, end); }
    public int getTextWidths(int start, int end, float[] widths, Paint paint) { return paint.getTextWidths(toString(), start, end, widths); }

    @Deprecated
    public int getTextRunCursor(int from, int to, int direction, int offset, int where, Paint paint) {
        return getTextRunCursor(from, to, direction != 0, offset, where, paint);
    }

    public int getTextRunCursor(int from, int to, boolean rtl, int offset, int where, Paint paint) {
        return paint.getTextRunCursor(toString(), from, to, rtl, offset, where);
    }

    public void setFilters(InputFilter[] filters) {
        if (filters == null) throw new IllegalArgumentException();
        this.filters = filters;
    }

    public InputFilter[] getFilters() { return filters; }
    public boolean equals(Object other) { return other == this || Spans.same(this, other); }
    public int hashCode() { return toString().hashCode() * 31 + spans.count; }
}
