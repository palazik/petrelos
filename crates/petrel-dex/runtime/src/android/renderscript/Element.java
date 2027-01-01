// SPDX-License-Identifier: GPL-3.0-or-later
package android.renderscript;

public class Element extends BaseObj {
    private final int bytes;

    private Element(int bytes) {
        this.bytes = bytes;
    }

    public int getBytesSize() { return bytes; }
    public boolean isCompatible(Element other) { return other.bytes == bytes; }
    public static Element U8_4(RenderScript script) { return new Element(4); }
    public static Element RGBA_8888(RenderScript script) { return new Element(4); }
    public static Element U8(RenderScript script) { return new Element(1); }
    public static Element A_8(RenderScript script) { return new Element(1); }
}
