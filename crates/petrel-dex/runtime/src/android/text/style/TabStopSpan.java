// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

public interface TabStopSpan extends ParagraphStyle {
    int getTabStop();

    class Standard implements TabStopSpan {
        private final int offset;

        public Standard(int offset) {
            this.offset = offset;
        }

        public int getTabStop() { return offset; }
        public String toString() { return "TabStopSpan.Standard{tabOffset=" + offset + "}"; }
    }
}
