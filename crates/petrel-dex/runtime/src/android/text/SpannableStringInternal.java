// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

/** A text that stays, with spans that may change. */
abstract class SpannableStringInternal implements petrel.Changing {
    private final String text;
    final Spans spans = new Spans();

    SpannableStringInternal(CharSequence source, int start, int end, boolean watchers) {
        text = TextUtils.substring(source, start, end);
        if (source instanceof Spanned) spans.copy((Spanned) source, start, end, -start, watchers);
    }

    public final int petrelEdition() { return spans.edition; }
    public final int length() { return text.length(); }
    public final char charAt(int at) { return text.charAt(at); }
    public final String toString() { return text; }
    public final void getChars(int start, int end, char[] out, int at) { text.getChars(start, end, out, at); }

    /** For `Spannable`; only the kinds that may change make it public. */
    void setSpan(Object what, int start, int end, int flags) {
        Spans.check("setSpan", start, end, text.length());
        if (what == null) throw new IllegalArgumentException("Span is null");
        if ((flags & Spanned.SPAN_PARAGRAPH) == Spanned.SPAN_PARAGRAPH) {
            if (start != 0 && start != length() && charAt(start - 1) != '\n') throw new RuntimeException("PARAGRAPH span must start at paragraph boundary");
            if (end != 0 && end != length() && charAt(end - 1) != '\n') throw new RuntimeException("PARAGRAPH span must end at paragraph boundary");
        }
        int at = spans.findOften(what);
        if (at < 0) {
            spans.add(what, start, end, flags);
            if (spans.spanWatchers > 0) for (SpanWatcher one : spans.get(start, end, SpanWatcher.class)) one.onSpanAdded((Spannable) this, what, start, end);
            return;
        }
        int a = spans.from[at], b = spans.to[at];
        spans.from[at] = start;
        spans.to[at] = end;
        spans.flags[at] = flags;
        spans.edition++;
        if (spans.spanWatchers > 0) {
            for (SpanWatcher one : spans.get(Math.min(a, start), Math.max(b, end), SpanWatcher.class)) one.onSpanChanged((Spannable) this, what, a, b, start, end);
        }
    }

    void removeSpan(Object what) { removeSpan(what, 0); }

    public void removeSpan(Object what, int flags) {
        int at = spans.find(what);
        if (at < 0) return;
        int a = spans.from[at], b = spans.to[at];
        spans.remove(at);
        if (spans.spanWatchers > 0 && (flags & Spanned.SPAN_INTERMEDIATE) == 0) {
            for (SpanWatcher one : spans.get(a, b, SpanWatcher.class)) one.onSpanRemoved((Spannable) this, what, a, b);
        }
    }

    public int getSpanStart(Object what) { int at = spans.find(what); return at < 0 ? -1 : spans.from[at]; }
    public int getSpanEnd(Object what) { int at = spans.find(what); return at < 0 ? -1 : spans.to[at]; }
    public int getSpanFlags(Object what) { int at = spans.find(what); return at < 0 ? 0 : spans.flags[at]; }
    public <T> T[] getSpans(int start, int end, Class<T> type) { return spans.get(start, end, type); }
    public int nextSpanTransition(int start, int limit, Class type) { return spans.next(start, limit, type); }
    public boolean equals(Object other) { return other == this || Spans.same((Spanned) this, other); }
    public int hashCode() { return text.hashCode() * 31 + spans.count; }
}
