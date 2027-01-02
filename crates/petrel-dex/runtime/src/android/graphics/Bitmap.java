// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import petrel.Draw;
import petrel.Peer;

public final class Bitmap implements android.os.Parcelable {
    public static final int DENSITY_NONE = 0;

    public enum Config { ALPHA_8, RGB_565, ARGB_4444, ARGB_8888, RGBA_F16, HARDWARE }
    public enum CompressFormat { JPEG, PNG, WEBP }

    public static final Creator<Bitmap> CREATOR = new Creator<Bitmap>() {
        public Bitmap createFromParcel(android.os.Parcel in) { return in.readParcelable(null); }
        public Bitmap[] newArray(int size) { return new Bitmap[size]; }
    };

    /** Not for apps: what the machine gets. */
    public Peer petrel;
    private final int width, height;
    private final Config config;
    private final boolean mutable;
    private boolean recycled, alpha;
    private int density = android.content.res.Resources.petrelDensity();

    private Bitmap(Peer peer, Config config, boolean mutable) {
        petrel = peer;
        width = Draw.pictureWidth(peer);
        height = Draw.pictureHeight(peer);
        this.config = config;
        this.mutable = mutable;
        alpha = config != Config.RGB_565;
    }

    /** What a picture with parts to stretch says about them, or null. */
    public byte[] petrelChunk;
    public byte[] getNinePatchChunk() { return petrelChunk; }

    /** A picture from a file, or null if there was none. */
    public static Bitmap petrelOf(Peer peer, boolean mutable, int density) {
        if (peer == null) return null;
        Bitmap out = new Bitmap(peer, Config.ARGB_8888, mutable);
        if (density != 0) out.density = density;
        return out;
    }

    public static Bitmap createBitmap(int width, int height, Config config) {
        return new Bitmap(Draw.newPicture(width, height, config == Config.RGB_565), config == null ? Config.ARGB_8888 : config, true);
    }

    public static Bitmap createBitmap(int width, int height, Config config, boolean alpha) { return createBitmap(width, height, config); }
    public static Bitmap createBitmap(android.util.DisplayMetrics metrics, int width, int height, Config config) { return createBitmap(width, height, config); }

    public static Bitmap createBitmap(int[] colors, int width, int height, Config config) { return createBitmap(colors, 0, width, width, height, config); }

    public static Bitmap createBitmap(int[] colors, int offset, int stride, int width, int height, Config config) {
        Bitmap out = createBitmap(width, height, config);
        out.setPixels(colors, offset, stride, 0, 0, width, height);
        return out;
    }

    public static Bitmap createBitmap(Bitmap source) { return source; }
    public static Bitmap createBitmap(Bitmap source, int x, int y, int width, int height) { return createBitmap(source, x, y, width, height, null, false); }

    public static Bitmap createBitmap(Bitmap source, int x, int y, int width, int height, Matrix matrix, boolean smooth) {
        if (x < 0 || y < 0 || width <= 0 || height <= 0 || x + width > source.width || y + height > source.height) {
            throw new IllegalArgumentException("the part is not inside of the bitmap");
        }
        if (matrix == null) matrix = new Matrix();
        if (!source.mutable && width == source.width && height == source.height && matrix.isIdentity()) return source;
        RectF box = new RectF(0, 0, width, height);
        matrix.mapRect(box);
        Bitmap out = createBitmap(Math.max(1, Math.round(box.width())), Math.max(1, Math.round(box.height())), source.getConfig());
        out.density = source.density;
        Canvas canvas = new Canvas(out);
        canvas.translate(-box.left, -box.top);
        canvas.concat(matrix);
        Paint paint = new Paint(smooth ? Paint.FILTER_BITMAP_FLAG : 0);
        canvas.petrelDraw(source, x, y, x + width, y + height, 0, 0, width, height, paint);
        return out;
    }

    public static Bitmap createBitmap(Picture picture) {
        Bitmap out = createBitmap(Math.max(1, picture.getWidth()), Math.max(1, picture.getHeight()), Config.ARGB_8888);
        picture.draw(new Canvas(out));
        return out;
    }

    public static Bitmap createScaledBitmap(Bitmap source, int width, int height, boolean smooth) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height must be > 0");
        if (width == source.width && height == source.height && !source.mutable) return source;
        Bitmap out = createBitmap(width, height, source.getConfig());
        out.density = source.density;
        new Canvas(out).petrelDraw(source, 0, 0, source.width, source.height, 0, 0, width, height, new Paint(smooth ? Paint.FILTER_BITMAP_FLAG : 0));
        return out;
    }

    public Bitmap copy(Config config, boolean mutable) {
        check();
        Bitmap out = new Bitmap(Draw.copyPicture(petrel), config == null ? this.config : config, mutable);
        out.density = density;
        return out;
    }

    private void check() { if (recycled) throw new IllegalStateException("Can't use a recycled bitmap"); }

    public Bitmap extractAlpha() {
        int[] colors = new int[width * height];
        getPixels(colors, 0, width, 0, 0, width, height);
        for (int i = 0; i < colors.length; i++) colors[i] &= 0xff000000;
        return createBitmap(colors, width, height, Config.ARGB_8888);
    }

    /** Files are always PNG, whatever was asked for. */
    public boolean compress(CompressFormat format, int quality, java.io.OutputStream out) {
        check();
        try {
            out.write(Draw.encodePicture(petrel));
            return true;
        } catch (java.io.IOException e) {
            return false;
        }
    }

    public void eraseColor(int color) {
        Peer canvas = Draw.onPicture(petrel);
        Draw.color(canvas, color, PorterDuff.Mode.SRC.petrel);
    }

    public int getPixel(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) throw new IllegalArgumentException("x and y must be inside of the bitmap");
        int[] out = new int[1];
        Draw.getPixels(petrel, out, 0, 1, x, y, 1, 1);
        return out[0];
    }

    public void setPixel(int x, int y, int color) {
        if (!mutable) throw new IllegalStateException();
        if (x < 0 || y < 0 || x >= width || y >= height) throw new IllegalArgumentException("x and y must be inside of the bitmap");
        Draw.setPixels(petrel, new int[] {color}, 0, 1, x, y, 1, 1);
    }

    public void getPixels(int[] out, int offset, int stride, int x, int y, int width, int height) {
        check();
        Draw.getPixels(petrel, out, offset, stride, x, y, width, height);
    }

    public void setPixels(int[] in, int offset, int stride, int x, int y, int width, int height) {
        check();
        if (!mutable) throw new IllegalStateException();
        Draw.setPixels(petrel, in, offset, stride, x, y, width, height);
    }

    public void copyPixelsToBuffer(java.nio.Buffer out) {
        int[] colors = new int[width * height];
        getPixels(colors, 0, width, 0, 0, width, height);
        for (int color : colors) {
            int swapped = color & 0xff00ff00 | color >> 16 & 255 | (color & 255) << 16;
            if (out instanceof java.nio.IntBuffer) ((java.nio.IntBuffer) out).put(swapped);
            else ((java.nio.ByteBuffer) out).put((byte) swapped).put((byte) (swapped >> 8)).put((byte) (swapped >> 16)).put((byte) (swapped >> 24));
        }
    }

    public boolean sameAs(Bitmap other) {
        if (other == null || other.width != width || other.height != height) return false;
        int[] a = new int[width * height], b = new int[width * height];
        getPixels(a, 0, width, 0, 0, width, height);
        other.getPixels(b, 0, width, 0, 0, width, height);
        return java.util.Arrays.equals(a, b);
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public ColorSpace getColorSpace() { return config == Config.ALPHA_8 ? null : ColorSpace.get(ColorSpace.Named.SRGB); }
    public void setColorSpace(ColorSpace space) { if (space == null) throw new NullPointerException("The colorSpace cannot be set to null"); }
    public static Bitmap createBitmap(int width, int height, Config config, boolean alpha, ColorSpace space) { return createBitmap(width, height, config); }
    public static Bitmap createBitmap(android.util.DisplayMetrics metrics, int width, int height, Config config, boolean alpha, ColorSpace space) { return createBitmap(width, height, config); }
    public static Bitmap createBitmap(android.util.DisplayMetrics metrics, int width, int height, Config config, boolean alpha) { return createBitmap(width, height, config); }
    public Color getColor(int x, int y) { return Color.valueOf(getPixel(x, y)); }
    public Config getConfig() { return config; }
    public void setConfig(Config config) {}
    public boolean isMutable() { return mutable; }
    public boolean isRecycled() { return recycled; }
    public boolean hasAlpha() { return alpha; }
    public void setHasAlpha(boolean on) { alpha = on; }
    public boolean isPremultiplied() { return true; }
    public void setPremultiplied(boolean on) {}
    public boolean hasMipMap() { return false; }
    public void setHasMipMap(boolean on) {}
    public void prepareToDraw() {}
    public int getGenerationId() { return (int) Draw.identity(petrel); }
    public int getRowBytes() { return width * 4; }
    public int getByteCount() { return width * height * 4; }
    public int getAllocationByteCount() { return getByteCount(); }
    public int getDensity() { return density; }
    public void setDensity(int density) { this.density = density; }
    public int getScaledWidth(int target) { return scale(width, target); }
    public int getScaledHeight(int target) { return scale(height, target); }
    public int getScaledWidth(Canvas canvas) { return scale(width, canvas.getDensity()); }
    public int getScaledHeight(Canvas canvas) { return scale(height, canvas.getDensity()); }
    public int getScaledWidth(android.util.DisplayMetrics metrics) { return scale(width, metrics.densityDpi); }
    public int getScaledHeight(android.util.DisplayMetrics metrics) { return scale(height, metrics.densityDpi); }
    private int scale(int size, int target) { return density == 0 || target == 0 || density == target ? size : (size * target + density / 2) / density; }

    /** Gives back the memory. */
    public void recycle() {
        if (recycled) return;
        recycled = true;
        petrel = Draw.newPicture(1, 1, false);
    }

    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel out, int flags) { out.writeParcelable(this, flags); }

    /** No picture is kept in the memory of the graphics chip. */
    public android.hardware.HardwareBuffer getHardwareBuffer() {
        if (isRecycled()) throw new IllegalStateException("Can't getHardwareBuffer on a recycled bitmap!");
        throw new IllegalStateException("Can't getHardwareBuffer on a non-hardware bitmap");
    }

    public static Bitmap wrapHardwareBuffer(android.hardware.HardwareBuffer buffer, ColorSpace space) {
        if (buffer.isClosed()) throw new IllegalArgumentException("The buffer is closed");
        return null;
    }
}
