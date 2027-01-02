// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/**
 * Canvases, paths and pictures, which only the machine can look into. The Rust side of it is
 * `src/vm/native/draw.rs`. How something is painted comes as numbers, which `android.graphics.Paint` keeps.
 */
public final class Draw {
    private Draw() {}

    public static native Peer onScreen(int width, int height);
    public static native Peer onPicture(Peer picture);
    public static native int save(Peer canvas);
    public static native boolean restore(Peer canvas);
    public static native int depth(Peer canvas);
    public static native void fade(Peer canvas, float alpha);
    /** Saves, and puts what follows on a layer of its own until that is restored. */
    public static native void layer(Peer canvas, float[] box, int[] paint, Object[] more);
    public static native void translate(Peer canvas, float x, float y);
    public static native void concat(Peer canvas, float[] matrix);
    public static native void setMatrix(Peer canvas, float[] matrix);
    public static native void getMatrix(Peer canvas, float[] matrix);
    public static native boolean clip(Peer canvas, float left, float top, float right, float bottom);
    public static native boolean clipPath(Peer canvas, Peer path, boolean outside);
    public static native void bounds(Peer canvas, float[] out);
    public static native void box(Peer canvas, float left, float top, float right, float bottom, float rx, float ry, int[] paint, Object[] more);
    public static native void line(Peer canvas, float x, float y, float x2, float y2, int[] paint, Object[] more);
    public static native void path(Peer canvas, Peer path, int[] paint, Object[] more);
    public static native void color(Peer canvas, int color, int mode);
    public static native void picture(Peer canvas, Peer picture, float left, float top, float right, float bottom,
        float toLeft, float toTop, float toRight, float toBottom, int[] paint, Object[] more);
    public static native void text(Peer canvas, Object text, int from, int to, float x, float y, int[] paint, Object[] more);
    /** How far out of focus all that follows is, until this is 0 again. */
    public static native void soften(Peer canvas, float radius);
    /** The shadow of a shape, or of a box with round corners, that is this high. */
    public static native void cast(Peer canvas, Peer path, float left, float top, float right, float bottom, float radius, float high, int around, int lamp);
    public static native float textWidth(Object text, int from, int to, int[] paint);
    public static native Peer textPath(Object text, int from, int to, float x, float y, int[] paint);
    /** A canvas that only remembers. */
    public static native Peer tape(int width, int height);
    public static native void play(Peer canvas, Peer tape);
    /** How many tapes play each other here. */
    public static native int levels(Peer tape);
    public static native Peer newNode();
    public static native void fillNode(Peer node, Peer tape);
    /** What is drawn under a node, or null. */
    public static native void shadeNode(Peer node, Peer tape);
    /** Its size, opacity, whether it is cut to a box, and that box; then a shape to cut it to, or null. */
    public static native void placeNode(Peer node, float[] matrix, float[] about, Peer shape);
    /** Each effect is three numbers: its kind (0 blurs, 1 moves, 2 changes colours) and what it needs. */
    public static native void mixNode(Peer node, int[] paint, Object[] more, int[] effects, Object[] filters);
    public static native void playNode(Peer canvas, Peer node);
    public static native void show(Peer canvas);

    public static native Peer newPath();
    public static native Peer parsePath(String text);
    public static native Peer copyPath(Peer path);
    public static native void clearPath(Peer path);
    public static native void evenPath(Peer path, boolean even);
    public static native int countPath(Peer path);
    /** Adds a move (0), line (1), curve (2 and 3) or the way back to the start (4). */
    public static native void addPath(Peer path, int kind, float x, float y, float x2, float y2, float x3, float y3);
    public static native void addBox(Peer path, float left, float top, float right, float bottom, float[] radii, boolean backwards);
    public static native void addArc(Peer path, float left, float top, float right, float bottom, float start, float sweep, boolean join);
    public static native void joinPath(Peer path, Peer other, float[] matrix);
    public static native void movePath(Peer path, float[] matrix);
    public static native void boundsPath(Peer path, float[] out);
    public static native void lastPath(Peer path, float[] out);
    /** Each line of a path: how many points, whether it is closed, and the points. */
    public static native int[] flatPath(Peer path);

    public static native Peer newPicture(int width, int height, boolean opaque);
    public static native Peer copyPicture(Peer picture);
    public static native Peer readPicture(String name);
    public static native Peer decodePicture(byte[] bytes, int start, int count, int part);
    public static native String aboutPicture(byte[] bytes, int start, int count, int[] found);
    public static native Peer openFilm(byte[] bytes, int start, int count);
    public static native int[] filmTimes(Peer film);
    public static native Peer filmNext(Peer film);
    public static native int pictureWidth(Peer picture);
    public static native int pictureHeight(Peer picture);
    public static native long identity(Peer picture);
    public static native void getPixels(Peer picture, int[] out, int offset, int stride, int x, int y, int width, int height);
    public static native void setPixels(Peer picture, int[] in, int offset, int stride, int x, int y, int width, int height);
    public static native byte[] encodePicture(Peer picture);
}
