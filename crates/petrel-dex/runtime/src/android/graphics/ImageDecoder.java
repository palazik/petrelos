// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import android.content.ContentResolver;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.Size;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.Callable;
import petrel.Draw;
import petrel.Host;
import petrel.Peer;

/** Reads pictures, still ones and moving ones, as the app wants them. */
public final class ImageDecoder implements AutoCloseable {
    public static final int ALLOCATOR_DEFAULT = 0, ALLOCATOR_SOFTWARE = 1, ALLOCATOR_SHARED_MEMORY = 2, ALLOCATOR_HARDWARE = 3, MEMORY_POLICY_LOW_RAM = 0, MEMORY_POLICY_DEFAULT = 1;

    /** Something that gives the bytes of a file, when they are needed. */
    public abstract static class Source {
        Source() {}
        abstract byte[] read() throws IOException;
        int density() { return 0; }
        Resources resources() { return null; }
    }

    private interface Opens { InputStream open() throws Exception; }

    private static Source of(Resources resources, Opens what) {
        return new Source() {
            byte[] read() throws IOException {
                try (InputStream in = what.open()) {
                    if (in == null) throw new java.io.FileNotFoundException("There is nothing to read");
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] part = new byte[16384];
                    for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
                    return out.toByteArray();
                } catch (IOException | RuntimeException e) {
                    throw e;
                } catch (Exception e) {
                    throw new IOException(e);
                }
            }

            Resources resources() { return resources; }
        };
    }

    public static Source createSource(Resources resources, int id) {
        return new Source() {
            private final int[] found = new int[4];

            byte[] read() throws IOException {
                String path = Host.resource(id, found);
                if (path == null || found[0] != 3) throw new Resources.NotFoundException("Resource ID #0x" + Integer.toHexString(id));
                byte[] out = Host.packed(path);
                if (out == null) throw new java.io.FileNotFoundException(path);
                return out;
            }

            int density() { return found[3] == 0 ? 160 : found[3] >= 0xfffe ? 0 : found[3]; }
            Resources resources() { return resources; }
        };
    }

    public static Source createSource(ContentResolver resolver, Uri uri) { return of(null, () -> resolver.openInputStream(uri)); }
    public static Source createSource(ContentResolver resolver, Uri uri, Resources resources) { return of(resources, () -> resolver.openInputStream(uri)); }
    public static Source createSource(AssetManager assets, String name) { return of(null, () -> assets.open(name)); }
    public static Source createSource(File file) { return of(null, () -> new java.io.FileInputStream(file)); }
    public static Source createSource(Resources resources, InputStream in) { return of(resources, () -> in); }
    public static Source createSource(Callable<AssetFileDescriptor> file) { return of(null, () -> file.call().createInputStream()); }
    public static Source createSource(byte[] bytes) { return createSource(bytes, 0, bytes.length); }

    public static Source createSource(byte[] bytes, int start, int count) {
        if (start < 0 || count < 0 || start > bytes.length - count) throw new ArrayIndexOutOfBoundsException("invalid offset/length!");
        return of(null, () -> new java.io.ByteArrayInputStream(bytes, start, count));
    }

    public static Source createSource(ByteBuffer buffer) {
        ByteBuffer own = buffer.slice();
        return of(null, () -> {
            byte[] all = new byte[own.remaining()];
            own.duplicate().get(all);
            return new java.io.ByteArrayInputStream(all);
        });
    }

    public static class ImageInfo {
        private final ImageDecoder of;
        ImageInfo(ImageDecoder of) { this.of = of; }
        public Size getSize() { return new Size(of.wide, of.high); }
        public String getMimeType() { return of.kind; }
        public boolean isAnimated() { return of.moves; }
        public ColorSpace getColorSpace() { return ColorSpace.get(ColorSpace.Named.SRGB); }
    }

    public interface OnHeaderDecodedListener { void onHeaderDecoded(ImageDecoder decoder, ImageInfo info, Source source); }
    public interface OnPartialImageListener { boolean onPartialImage(DecodeException error); }

    public static class DecodeException extends IOException {
        public static final int SOURCE_EXCEPTION = 1, SOURCE_INCOMPLETE = 2, SOURCE_MALFORMED_DATA = 3;
        private final Source source;

        DecodeException(String text, Source source) {
            super(text);
            this.source = source;
        }

        public int getError() { return SOURCE_MALFORMED_DATA; }
        public Source getSource() { return source; }
    }

    private final Source source;
    private final byte[] bytes;
    private final int turned;
    private int wide, high, wantedWide, wantedHigh, part = 1, allocator, policy = MEMORY_POLICY_DEFAULT;
    private String kind;
    private boolean moves, plain, mutable, mask;
    private PostProcessor after;
    private OnPartialImageListener partly;
    private Rect crop;

    private ImageDecoder(Source source) throws IOException {
        this.source = source;
        bytes = source.read();
        int[] found = new int[3];
        kind = Draw.aboutPicture(bytes, 0, bytes.length, found);
        if (kind == null) throw new DecodeException("Failed to create image decoder with message 'unimplemented'Input contained an error.", source);
        turned = kind.equals("image/jpeg") ? new android.media.ExifInterface(new java.io.ByteArrayInputStream(bytes)).petrelTurn() : 1;
        wide = wantedWide = found[turned < 5 ? 0 : 1];
        high = wantedHigh = found[turned < 5 ? 1 : 0];
        moves = found[2] != 0;
    }

    public static boolean isMimeTypeSupported(String type) {
        return type.equalsIgnoreCase("image/png") || type.equalsIgnoreCase("image/jpeg") || type.equalsIgnoreCase("image/webp") || type.equalsIgnoreCase("image/gif");
    }

    public void setTargetSize(int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Dimensions must be positive! provided (" + width + ", " + height + ")");
        wantedWide = width;
        wantedHigh = height;
        part = 1;
    }

    public void setTargetSampleSize(int size) {
        if (size < 1) throw new IllegalArgumentException("sampleSize must be positive! provided " + size);
        setTargetSize(Math.max(1, wide / size), Math.max(1, high / size));
        part = size;
    }

    public void setAllocator(int kind) { allocator = kind; }
    public int getAllocator() { return allocator; }
    public void setUnpremultipliedRequired(boolean on) { plain = on; }
    public boolean isUnpremultipliedRequired() { return plain; }
    public void setPostProcessor(PostProcessor one) { after = one; }
    public PostProcessor getPostProcessor() { return after; }
    public void setOnPartialImageListener(OnPartialImageListener one) { partly = one; }
    public OnPartialImageListener getOnPartialImageListener() { return partly; }
    public void setCrop(Rect rect) { crop = rect; }
    public Rect getCrop() { return crop; }
    public void setMutableRequired(boolean on) { mutable = on; }
    public boolean isMutableRequired() { return mutable; }
    public void setMemorySizePolicy(int policy) { this.policy = policy; }
    public int getMemorySizePolicy() { return policy; }
    public void setDecodeAsAlphaMaskEnabled(boolean on) { mask = on; }
    public boolean isDecodeAsAlphaMaskEnabled() { return mask; }
    public void setTargetColorSpace(ColorSpace space) {}
    public void close() {}

    public static ImageInfo decodeHeader(Source source) throws IOException { return new ImageInfo(new ImageDecoder(source)); }

    private static ImageDecoder open(Source source, OnHeaderDecodedListener heard) throws IOException {
        ImageDecoder out = new ImageDecoder(source);
        if (heard != null) heard.onHeaderDecoded(out, new ImageInfo(out), source);
        if (out.crop != null && !new Rect(0, 0, out.wantedWide, out.wantedHigh).contains(out.crop)) throw new IllegalStateException("Subset " + out.crop + " not contained by scaled image bounds");
        return out;
    }

    private Bitmap read(boolean changes) throws IOException {
        // What gets much smaller is read smaller.
        int less = Math.max(part, Math.min(wide / wantedWide, high / wantedHigh));
        Peer peer = Draw.decodePicture(bytes, 0, bytes.length, Math.max(1, less));
        if (peer == null) throw new DecodeException("Failed to decode the picture", source);
        Bitmap out = Bitmap.petrelOf(peer, changes, 0);
        if (turned > 1) out = Bitmap.createBitmap(out, 0, 0, out.getWidth(), out.getHeight(), android.media.ExifInterface.petrelMatrix(turned), true);
        if (out.getWidth() != wantedWide || out.getHeight() != wantedHigh) out = Bitmap.createScaledBitmap(out, wantedWide, wantedHigh, true);
        if (crop != null) out = Bitmap.createBitmap(out, crop.left, crop.top, crop.width(), crop.height());
        if (changes && !out.isMutable()) out = out.copy(Bitmap.Config.ARGB_8888, true);
        return out;
    }

    public static Bitmap decodeBitmap(Source source) throws IOException { return decodeBitmap(source, null); }

    public static Bitmap decodeBitmap(Source source, OnHeaderDecodedListener heard) throws IOException {
        ImageDecoder decoder = open(source, heard);
        if (decoder.mutable && decoder.allocator == ALLOCATOR_HARDWARE) throw new IllegalStateException("Cannot make mutable HARDWARE Bitmap!");
        Bitmap out = decoder.read(decoder.mutable || decoder.after != null);
        if (decoder.after != null) decoder.after.onPostProcess(new Canvas(out));
        int density = source.density();
        out.setDensity(density == 0 ? Resources.petrelDensity() : density);
        return out;
    }

    public static Drawable decodeDrawable(Source source) throws IOException { return decodeDrawable(source, null); }

    public static Drawable decodeDrawable(Source source, OnHeaderDecodedListener heard) throws IOException {
        ImageDecoder decoder = open(source, heard);
        if (decoder.plain) throw new IllegalStateException("Cannot decode a Drawable with unpremultiplied pixels!");
        if (decoder.mutable) throw new IllegalStateException("Cannot decode a mutable Drawable!");
        int from = source.density();
        float scale = from == 0 ? 1 : (float) Resources.petrelDensity() / from;
        if (decoder.moves) {
            Peer film = Draw.openFilm(decoder.bytes, 0, decoder.bytes.length);
            if (film != null) return new AnimatedImageDrawable(film, Math.round(decoder.wantedWide * scale), Math.round(decoder.wantedHigh * scale), decoder.crop, decoder.after);
        }
        Bitmap out = decoder.read(decoder.after != null);
        if (decoder.after != null) decoder.after.onPostProcess(new Canvas(out));
        out.setDensity(from == 0 ? Resources.petrelDensity() : from);
        return new BitmapDrawable(source.resources(), out);
    }
}
