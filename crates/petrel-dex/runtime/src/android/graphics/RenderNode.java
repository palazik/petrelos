// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import petrel.Draw;
import petrel.Peer;

/** Something drawn once that can be put down often, in other places, sizes and turns, without drawing it again. */
public final class RenderNode {
    private static long count;
    /** Nodes of which the machine does not know everything yet. Others may have drawn them already. */
    private static final java.util.ArrayList<RenderNode> STALE = new java.util.ArrayList<>();

    final Peer peer = Draw.newNode();
    private final long id = ++count;
    private final String name;
    private RecordingCanvas canvas;
    private boolean full, stale;
    private int left, top, right, bottom;
    private float x, y, z, turn, turnX, turnY, scaleX = 1, scaleY = 1, px, py, alpha = 1, elevation, camera;
    private boolean pivot, clipToBounds = true, clipToOutline, overlaps = true, layer, dark = true;
    private int ambient = 0xff000000, spot = 0xff000000;
    private Rect clip;
    private Outline outline;
    private Paint paint;
    private RenderEffect effect;

    public RenderNode(String name) {
        this.name = name;
        changed(true);
    }

    public RecordingCanvas beginRecording(int width, int height) {
        if (canvas != null) throw new IllegalStateException("Recording currently in progress - missing #endRecording() call?");
        return canvas = new RecordingCanvas(width, height);
    }

    public RecordingCanvas beginRecording() { return beginRecording(getWidth(), getHeight()); }

    public void endRecording() {
        if (canvas == null) throw new IllegalStateException("No recording in progress, forgot to call #beginRecording()?");
        Draw.fillNode(peer, canvas.petrel);
        canvas = null;
        full = true;
    }

    public void discardDisplayList() {
        Draw.fillNode(peer, null);
        full = false;
    }

    public boolean hasDisplayList() { return full; }

    /** Not for apps: tells the machine how all nodes are now. */
    static void petrelSettle() {
        synchronized (STALE) {
            for (RenderNode node : STALE) {
                node.place();
                node.stale = false;
            }
            STALE.clear();
        }
    }

    private void place() {
        Matrix matrix = new Matrix();
        getMatrix(matrix);
        matrix.postTranslate(left, top);
        float w = getWidth(), h = getHeight();
        RectF box = clipToBounds ? new RectF(0, 0, w, h) : null;
        if (clip != null) {
            if (box == null) box = new RectF(clip);
            else if (!box.intersect(new RectF(clip))) box.setEmpty();
        }
        Path shape = null;
        if (clipToOutline && outline != null) {
            Rect flat = new Rect();
            shape = outline.petrelPath();
            if (shape == null && outline.getRect(flat)) {
                shape = new Path();
                shape.addRoundRect(new RectF(flat), outline.getRadius(), outline.getRadius(), Path.Direction.CW);
            }
        }
        float[] about = {w, h, alpha, box == null ? 0 : 1, box == null ? 0 : box.left, box == null ? 0 : box.top, box == null ? 0 : box.right, box == null ? 0 : box.bottom};
        Peer below = null;
        if (hasShadow()) {
            // It lies under the node, and is not cut by it.
            Canvas canvas = new Canvas();
            canvas.petrelStart(Math.max(1, getWidth()), Math.max(1, getHeight()));
            outline.petrelCast(canvas, elevation + z, ambient, spot);
            below = canvas.petrel;
        }
        Draw.shadeNode(peer, below);
        Draw.placeNode(peer, matrix.petrel, about, shape == null ? null : shape.petrel);
        // Faint things that lie on each other need a layer, or one would be seen through the other.
        Paint mix = layer ? paint == null ? new Paint() : paint : null;
        Draw.mixNode(peer, mix == null ? null : mix.petrel, mix == null ? null : mix.petrelMore(), effect == null ? null : effect.steps, effect == null ? null : effect.filters);
    }

    private boolean changed(boolean is) {
        if (is && !stale) {
            synchronized (STALE) {
                stale = true;
                STALE.add(this);
            }
        }
        return is;
    }

    public void getMatrix(Matrix out) {
        out.reset();
        float px = getPivotX(), py = getPivotY();
        out.setScale(scaleX * (float) Math.cos(Math.toRadians(turnY)), scaleY * (float) Math.cos(Math.toRadians(turnX)), px, py);
        out.postRotate(turn, px, py);
        out.postTranslate(x, y);
    }

    public void getInverseMatrix(Matrix out) {
        Matrix matrix = new Matrix();
        getMatrix(matrix);
        if (!matrix.invert(out)) out.reset();
    }

    public boolean hasIdentityMatrix() {
        Matrix matrix = new Matrix();
        getMatrix(matrix);
        return matrix.isIdentity();
    }

    public boolean setUseCompositingLayer(boolean on, Paint paint) {
        layer = on;
        this.paint = paint == null ? null : new Paint(paint);
        return changed(true);
    }

    public boolean getUseCompositingLayer() { return layer; }

    public boolean setRenderEffect(RenderEffect effect) {
        boolean other = this.effect != effect;
        this.effect = effect;
        return changed(other);
    }

    public boolean setClipRect(Rect box) {
        boolean other = !java.util.Objects.equals(clip, box);
        clip = box == null ? null : new Rect(box);
        return changed(other);
    }

    public boolean setOutline(Outline outline) {
        this.outline = outline == null ? null : new Outline(outline);
        return changed(true);
    }

    public boolean hasShadow() { return outline != null && !outline.isEmpty() && elevation + z > 0; }
    public boolean setProjectBackwards(boolean on) { return false; }
    public boolean setProjectionReceiver(boolean on) { return false; }

    public boolean setTranslationX(float value) {
        boolean other = x != value;
        x = value;
        return changed(other);
    }

    public float getTranslationX() { return x; }

    public boolean setTranslationY(float value) {
        boolean other = y != value;
        y = value;
        return changed(other);
    }

    public float getTranslationY() { return y; }

    public boolean setRotationZ(float value) {
        boolean other = turn != value;
        turn = value;
        return changed(other);
    }

    public float getRotationZ() { return turn; }

    public boolean setRotationX(float value) {
        boolean other = turnX != value;
        turnX = value;
        return changed(other);
    }

    public float getRotationX() { return turnX; }

    public boolean setRotationY(float value) {
        boolean other = turnY != value;
        turnY = value;
        return changed(other);
    }

    public float getRotationY() { return turnY; }

    public boolean setScaleX(float value) {
        boolean other = scaleX != value;
        scaleX = value;
        return changed(other);
    }

    public float getScaleX() { return scaleX; }

    public boolean setScaleY(float value) {
        boolean other = scaleY != value;
        scaleY = value;
        return changed(other);
    }

    public float getScaleY() { return scaleY; }

    public boolean setTranslationZ(float value) {
        boolean other = z != value;
        z = value;
        return changed(other);
    }

    public float getTranslationZ() { return z; }

    public boolean setElevation(float value) {
        boolean other = elevation != value;
        elevation = value;
        return changed(other);
    }

    public float getElevation() { return elevation; }

    public boolean setCameraDistance(float value) {
        boolean other = camera != value;
        camera = value;
        return changed(other);
    }

    public float getCameraDistance() { return camera; }

    public boolean setAmbientShadowColor(int value) {
        boolean other = ambient != value;
        ambient = value;
        return changed(other);
    }

    public int getAmbientShadowColor() { return ambient; }

    public boolean setSpotShadowColor(int value) {
        boolean other = spot != value;
        spot = value;
        return changed(other);
    }

    public int getSpotShadowColor() { return spot; }

    public boolean setClipToBounds(boolean value) {
        boolean other = clipToBounds != value;
        clipToBounds = value;
        return changed(other);
    }

    public boolean getClipToBounds() { return clipToBounds; }

    public boolean setClipToOutline(boolean value) {
        boolean other = clipToOutline != value;
        clipToOutline = value;
        return changed(other);
    }

    public boolean getClipToOutline() { return clipToOutline; }

    public boolean setHasOverlappingRendering(boolean value) {
        boolean other = overlaps != value;
        overlaps = value;
        return changed(other);
    }

    public boolean hasOverlappingRendering() { return overlaps; }

    public boolean setForceDarkAllowed(boolean value) {
        boolean other = dark != value;
        dark = value;
        return changed(other);
    }

    public boolean isForceDarkAllowed() { return dark; }

    public boolean setAlpha(float alpha) {
        alpha = Math.max(0, Math.min(1, alpha));
        boolean other = this.alpha != alpha;
        this.alpha = alpha;
        return changed(other);
    }

    public float getAlpha() { return alpha; }

    public boolean setPivotX(float x) {
        boolean other = !pivot || px != x;
        if (!pivot) py = getPivotY();
        pivot = true;
        px = x;
        return changed(other);
    }

    public boolean setPivotY(float y) {
        boolean other = !pivot || py != y;
        if (!pivot) px = getPivotX();
        pivot = true;
        py = y;
        return changed(other);
    }

    public float getPivotX() { return pivot ? px : getWidth() / 2f; }
    public float getPivotY() { return pivot ? py : getHeight() / 2f; }
    public boolean isPivotExplicitlySet() { return pivot; }

    public boolean resetPivot() {
        boolean was = pivot;
        pivot = false;
        return changed(was);
    }

    public int getLeft() { return left; }
    public int getTop() { return top; }
    public int getRight() { return right; }
    public int getBottom() { return bottom; }
    public int getWidth() { return right - left; }
    public int getHeight() { return bottom - top; }
    public boolean setPosition(Rect box) { return setPosition(box.left, box.top, box.right, box.bottom); }
    public boolean offsetLeftAndRight(int by) { return setPosition(left + by, top, right + by, bottom); }
    public boolean offsetTopAndBottom(int by) { return setPosition(left, top + by, right, bottom + by); }

    public boolean setPosition(int left, int top, int right, int bottom) {
        boolean other = this.left != left || this.top != top || this.right != right || this.bottom != bottom;
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
        return changed(other);
    }

    public long computeApproximateMemoryUsage() { return 1024; }
    public long getUniqueId() { return id; }
    public String toString() { return "RenderNode{" + name + "}"; }
}
