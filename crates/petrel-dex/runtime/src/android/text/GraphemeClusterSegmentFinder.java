// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public class GraphemeClusterSegmentFinder extends SegmentFinder {
    private final CharSequence text;

    public GraphemeClusterSegmentFinder(CharSequence text, TextPaint paint) {
        this.text = text;
    }

    public int previousStartBoundary(int offset) { return offset <= 0 ? DONE : Clusters.before(text, offset); }
    public int previousEndBoundary(int offset) { return previousStartBoundary(offset) <= 0 ? DONE : Clusters.before(text, offset); }
    public int nextEndBoundary(int offset) { return offset >= text.length() ? DONE : Clusters.after(text, offset); }

    public int nextStartBoundary(int offset) {
        int next = nextEndBoundary(offset);
        return next >= text.length() ? DONE : next;
    }
}
