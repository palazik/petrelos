// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import java.util.Arrays;

public abstract class SegmentFinder {
    public static final int DONE = -1;

    public abstract int previousStartBoundary(int offset);
    public abstract int previousEndBoundary(int offset);
    public abstract int nextStartBoundary(int offset);
    public abstract int nextEndBoundary(int offset);

    public static class PrescribedSegmentFinder extends SegmentFinder {
        private final int[] segments;

        /** Where the parts begin and end, one after the other. */
        public PrescribedSegmentFinder(int[] segments) {
            if (segments.length % 2 != 0) throw new IllegalArgumentException("the length of segments must be even");
            for (int i = 1; i < segments.length; i++) {
                if (segments[i] < segments[i - 1]) throw new IllegalArgumentException("the segments are not in order");
            }
            this.segments = segments;
        }

        private int before(int offset, int side) {
            for (int i = segments.length - 2 + side; i >= 0; i -= 2) if (segments[i] < offset) return segments[i];
            return DONE;
        }

        private int after(int offset, int side) {
            for (int i = side; i < segments.length; i += 2) if (segments[i] > offset) return segments[i];
            return DONE;
        }

        public int previousStartBoundary(int offset) { return before(offset, 0); }
        public int previousEndBoundary(int offset) { return before(offset, 1); }
        public int nextStartBoundary(int offset) { return after(offset, 0); }
        public int nextEndBoundary(int offset) { return after(offset, 1); }
        public String toString() { return Arrays.toString(segments); }
    }
}
