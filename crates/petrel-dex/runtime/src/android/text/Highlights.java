// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Paint;
import java.util.ArrayList;

public class Highlights {
    private final ArrayList<Paint> paints;
    private final ArrayList<int[]> ranges;

    private Highlights(Builder from) {
        paints = new ArrayList<>(from.paints);
        ranges = new ArrayList<>(from.ranges);
    }

    public int getSize() { return paints.size(); }
    public Paint getPaint(int index) { return paints.get(index); }
    public int[] getRanges(int index) { return ranges.get(index); }

    public static final class Builder {
        private final ArrayList<Paint> paints = new ArrayList<>();
        private final ArrayList<int[]> ranges = new ArrayList<>();

        public Builder addRange(Paint paint, int start, int end) {
            if (start > end) throw new IllegalArgumentException("start must not be larger than end: " + start + ", " + end);
            return addRanges(paint, start, end);
        }

        public Builder addRanges(Paint paint, int... places) {
            if (places.length % 2 == 1) throw new IllegalArgumentException("Flatten ranges must have even numbered elements");
            paints.add(paint);
            ranges.add(places);
            return this;
        }

        public Highlights build() { return new Highlights(this); }
    }
}
