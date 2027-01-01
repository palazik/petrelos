// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** The shape of a view, to cut by. There are no shadows. */
public final class Outline {
    private final Rect box = new Rect();
    private float radius, alpha = 1;
    private Path path;

    public Outline() {}

    public Outline(Outline other) {
        set(other);
    }

    public void setEmpty() { box.setEmpty(); path = null; radius = 0; }
    public boolean isEmpty() { return box.isEmpty() && path == null; }
    public boolean canClip() { return path == null || path.isConvex(); }
    /** Not for apps: the shape if it is no box, or null. */
    public Path petrelPath() { return path; }
    public float getAlpha() { return alpha; }
    public void setAlpha(float alpha) { this.alpha = alpha; }
    public float getRadius() { return radius; }
    public boolean getRect(Rect out) { out.set(box); return path == null && !box.isEmpty(); }
    public void setRect(Rect r) { setRoundRect(r, 0); }
    public void setRect(int l, int t, int r, int b) { setRoundRect(l, t, r, b, 0); }
    public void setRoundRect(Rect r, float radius) { setRoundRect(r.left, r.top, r.right, r.bottom, radius); }
    public void setOval(Rect r) { setOval(r.left, r.top, r.right, r.bottom); }

    public void setOval(int l, int t, int r, int b) {
        if (r - l == b - t) {
            setRoundRect(l, t, r, b, (r - l) / 2f);
            return;
        }
        Path oval = new Path();
        oval.addOval(l, t, r, b, Path.Direction.CW);
        setPath(oval);
    }

    public void setConvexPath(Path path) { setPath(path); }

    public void setPath(Path path) {
        setEmpty();
        if (!path.isEmpty()) this.path = new Path(path);
    }

    public void offset(int x, int y) {
        box.offset(x, y);
        if (path != null) path.offset(x, y);
    }

    public void set(Outline other) {
        box.set(other.box);
        radius = other.radius;
        alpha = other.alpha;
        path = other.path == null ? null : new Path(other.path);
    }

    public void setRoundRect(int l, int t, int r, int b, float radius) {
        box.set(l, t, r, b);
        this.radius = radius;
        path = null;
    }
}
