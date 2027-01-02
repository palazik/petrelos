// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import android.content.res.Resources;
import java.io.IOException;
import java.io.InputStream;
import petrel.Draw;
import petrel.Files;
import petrel.Host;
import petrel.Peer;

public class BitmapFactory {
    public static class Options {
        public ColorSpace inPreferredColorSpace, outColorSpace;
        public boolean inJustDecodeBounds, inMutable, inScaled = true, inPurgeable, inInputShareable, inDither,
            inPremultiplied = true, inPreferQualityOverSpeed, mCancel;
        public int inSampleSize, inDensity, inTargetDensity, inScreenDensity, outWidth, outHeight;
        public Bitmap.Config inPreferredConfig = Bitmap.Config.ARGB_8888, outConfig;
        public Bitmap inBitmap;
        public String outMimeType;
        public byte[] inTempStorage;

        public void requestCancelDecode() { mCancel = true; }
    }

    private static Bitmap nothing(Options options) {
        if (options != null) {
            options.outWidth = options.outHeight = -1;
            options.outMimeType = null;
        }
        return null;
    }

    /** What a file says of itself is enough when the app only wants to know how large the picture is. */
    private static Bitmap read(byte[] bytes, int start, int count, int density, Options options) {
        int part = options == null ? 1 : Math.max(1, options.inSampleSize);
        int[] found = new int[3];
        String kind = Draw.aboutPicture(bytes, start, count, found);
        if (kind == null) return nothing(options);
        if (options != null) options.outMimeType = kind;
        if (options != null && options.inJustDecodeBounds) return finish(null, Math.max(1, found[0] / part), Math.max(1, found[1] / part), density, options);
        Peer picture = Draw.decodePicture(bytes, start, count, part);
        return picture == null ? nothing(options) : finish(picture, Draw.pictureWidth(picture), Draw.pictureHeight(picture), density, options);
    }

    private static Bitmap finish(Peer picture, int width, int height, int density, Options options) {
        int target = Resources.petrelDensity();
        float scale = density == 0 ? 1 : (float) target / density;
        boolean mutable = false;
        if (options != null) {
            if (!options.inScaled && density != 0) scale = scale * density / target;
            if (options.inDensity != 0 && options.inTargetDensity != 0 && density == 0) scale = scale * options.inTargetDensity / options.inDensity;
            mutable = options.inMutable;
            options.outColorSpace = ColorSpace.get(ColorSpace.Named.SRGB);
            options.outConfig = Bitmap.Config.ARGB_8888;
        }
        int w = Math.max(1, Math.round(width * scale)), h = Math.max(1, Math.round(height * scale));
        if (options != null) {
            options.outWidth = w;
            options.outHeight = h;
            if (options.inJustDecodeBounds) return null;
        }
        Bitmap all = Bitmap.petrelOf(picture, mutable, target);
        return w == width && h == height ? all : Bitmap.createScaledBitmap(all, w, h, true);
    }

    public static Bitmap decodeResource(Resources resources, int id) { return decodeResource(resources, id, null); }

    public static Bitmap decodeResource(Resources resources, int id, Options options) {
        int[] out = new int[4];
        String path = Host.resource(id, out);
        if (out[0] != 3) throw new Resources.NotFoundException("Resource ID #0x" + Integer.toHexString(id));
        if (path.startsWith("@petrel/") || path.endsWith(".xml")) return null;
        byte[] bytes = Host.packed(path);
        return bytes == null ? nothing(options) : read(bytes, 0, bytes.length, out[3] == 0 ? 160 : out[3] >= 0xfffe ? 0 : out[3], options);
    }

    public static Bitmap decodeByteArray(byte[] bytes, int start, int count) { return decodeByteArray(bytes, start, count, null); }

    public static Bitmap decodeByteArray(byte[] bytes, int start, int count, Options options) {
        return read(bytes, start, count, 0, options);
    }

    public static Bitmap decodeStream(InputStream in) { return decodeStream(in, null, null); }

    public static Bitmap decodeStream(InputStream in, Rect padding, Options options) {
        if (in == null) return null;
        try {
            java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            byte[] part = new byte[8192];
            // Something that reads the size first wants to go back afterwards.
            if (in.markSupported()) in.mark(1 << 20);
            for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
            return decodeByteArray(all.toByteArray(), 0, all.size(), options);
        } catch (IOException e) {
            return null;
        }
    }

    public static Bitmap decodeFile(String path) { return decodeFile(path, null); }

    public static Bitmap decodeFile(String path, Options options) {
        try {
            byte[] all = Files.all(path);
            return decodeByteArray(all, 0, all.length, options);
        } catch (IOException e) {
            return null;
        }
    }

    public static Bitmap decodeFileDescriptor(java.io.FileDescriptor file) { return decodeFileDescriptor(file, null, null); }

    public static Bitmap decodeFileDescriptor(java.io.FileDescriptor file, Rect padding, Options options) {
        return decodeStream(new java.io.FileInputStream(file), padding, options);
    }
}
