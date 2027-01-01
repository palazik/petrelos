// SPDX-License-Identifier: GPL-3.0-or-later
package android.renderscript;

public class Type extends BaseObj {
    final Element element;
    final int x, y;

    Type(Element element, int x, int y) {
        this.element = element;
        this.x = x;
        this.y = y;
    }

    public Element getElement() { return element; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getCount() { return Math.max(1, x) * Math.max(1, y); }

    public static class Builder {
        private final Element element;
        private int x = 1, y;

        public Builder(RenderScript script, Element element) {
            this.element = element;
        }

        public Builder setX(int x) { this.x = x; return this; }
        public Builder setY(int y) { this.y = y; return this; }
        public Type create() { return new Type(element, x, y); }
    }
}
