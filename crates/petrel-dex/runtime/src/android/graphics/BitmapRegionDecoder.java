// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import android.os.ParcelFileDescriptor;
import java.io.ByteArrayOutputStream;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Parts of a large picture. Each part is taken from the file anew, so only its own pixels stay. */
public final class BitmapRegionDecoder {
    private byte[] file;
    private final int width, height;
    /** What was read last, and how much smaller than the file it is. Apps ask for neighbours. */
    private Bitmap last;
    private int lastPart;

    private BitmapRegionDecoder(byte[] file) throws IOException {
        BitmapFactory.Options about = new BitmapFactory.Options();
        about.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(file, 0, file.length, about);
        if (about.outWidth <= 0) throw new IOException("Image format not supported");
        this.file = file;
        width = about.outWidth;
        height = about.outHeight;
    }

    private static byte[] all(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] part = new byte[8192];
        for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
        return out.toByteArray();
    }

    public static BitmapRegionDecoder newInstance(byte[] file, int start, int count, boolean share) throws IOException { return newInstance(file, start, count); }
    public static BitmapRegionDecoder newInstance(byte[] file, int start, int count) throws IOException { return new BitmapRegionDecoder(java.util.Arrays.copyOfRange(file, start, start + count)); }
    public static BitmapRegionDecoder newInstance(FileDescriptor file, boolean share) throws IOException { return newInstance(new FileInputStream(file)); }
    public static BitmapRegionDecoder newInstance(ParcelFileDescriptor file) throws IOException { return newInstance(new FileInputStream(file.getFileDescriptor())); }
    public static BitmapRegionDecoder newInstance(InputStream in, boolean share) throws IOException { return newInstance(in); }
    public static BitmapRegionDecoder newInstance(InputStream in) throws IOException { return new BitmapRegionDecoder(all(in)); }
    public static BitmapRegionDecoder newInstance(String path, boolean share) throws IOException { return newInstance(path); }
    public static BitmapRegionDecoder newInstance(String path) throws IOException { try (InputStream in = new FileInputStream(path)) { return newInstance(in); } }

    public synchronized Bitmap decodeRegion(Rect area, BitmapFactory.Options options) {
        if (file == null) throw new IllegalStateException("decodeRegion called on recycled region decoder");
        if (area.right <= 0 || area.bottom <= 0 || area.left >= width || area.top >= height) throw new IllegalArgumentException("rectangle is outside the image");
        int part = options == null ? 1 : Math.max(1, options.inSampleSize);
        if (last == null || lastPart != part) {
            BitmapFactory.Options how = new BitmapFactory.Options();
            how.inSampleSize = part;
            last = null;
            last = BitmapFactory.decodeByteArray(file, 0, file.length, how);
            lastPart = part;
        }
        if (last == null) return null;
        Bitmap out = Bitmap.createBitmap(Math.max(1, area.width() / part), Math.max(1, area.height() / part), Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(last, -area.left / part, -area.top / part, null);
        if (options != null) {
            options.outWidth = out.getWidth();
            options.outHeight = out.getHeight();
        }
        return out;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public synchronized void recycle() { file = null; last = null; }
    public synchronized boolean isRecycled() { return file == null; }
}
