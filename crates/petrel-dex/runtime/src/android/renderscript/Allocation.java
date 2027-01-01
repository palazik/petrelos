// SPDX-License-Identifier: GPL-3.0-or-later
package android.renderscript;

import android.graphics.Bitmap;

public class Allocation extends BaseObj {
    public enum MipmapControl {MIPMAP_NONE, MIPMAP_FULL, MIPMAP_ON_SYNC_TO_TEXTURE}

    public static final int USAGE_SCRIPT = 1, USAGE_GRAPHICS_TEXTURE = 2, USAGE_SHARED = 128;
    private final Type type;
    int[] pixels;

    private Allocation(Type type) {
        this.type = type;
        pixels = new int[type.getCount()];
    }

    public static Allocation createFromBitmap(RenderScript script, Bitmap from) {
        Allocation out = new Allocation(new Type(Element.RGBA_8888(script), from.getWidth(), from.getHeight()));
        out.copyFrom(from);
        return out;
    }

    public static Allocation createFromBitmap(RenderScript script, Bitmap from, MipmapControl mipmaps, int usage) { return createFromBitmap(script, from); }
    public static Allocation createTyped(RenderScript script, Type type) { return new Allocation(type); }
    public static Allocation createTyped(RenderScript script, Type type, int usage) { return new Allocation(type); }
    public Type getType() { return type; }
    public Element getElement() { return type.getElement(); }
    public int getBytesSize() { return pixels.length * type.getElement().getBytesSize(); }

    private void check(Bitmap one) { if (one.getWidth() != type.getX() || one.getHeight() != Math.max(1, type.getY())) throw new IllegalArgumentException("Cannot update allocation from bitmap, sizes mismatch"); }

    public void copyFrom(Bitmap from) {
        check(from);
        from.getPixels(pixels, 0, type.getX(), 0, 0, type.getX(), from.getHeight());
    }

    public void copyTo(Bitmap to) {
        check(to);
        to.setPixels(pixels, 0, type.getX(), 0, 0, type.getX(), to.getHeight());
    }

    public void syncAll(int source) {}
}
