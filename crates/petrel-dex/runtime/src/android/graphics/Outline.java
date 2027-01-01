// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** The shape of a view for its shadow. Only boxes, and there are no shadows. */
public final class Outline {
    private final Rect box = new Rect();
    private float radius, alpha = 1;
    private boolean path;

    public Outline() {}

    public Outline(Outline other) {
        set(other);
    }

    public void setEmpty() { box.setEmpty(); path = false; radius = 0; }
    public boolean isEmpty() { return box.isEmpty() && !path; }
    public boolean canClip() { return !path; }
    public float getAlpha() { return alpha; }
    public void setAlpha(float alpha) { this.alpha = alpha; }
    public float getRadius() { return radius; }
    public boolean getRect(Rect out) { out.set(box); return !box.isEmpty(); }
    public void setRect(Rect r) { setRoundRect(r, 0); }
    public void setRect(int l, int t, int r, int b) { setRoundRect(l, t, r, b, 0); }
    public void setRoundRect(Rect r, float radius) { setRoundRect(r.left, r.top, r.right, r.bottom, radius); }
    public void setOval(Rect r) { setOval(r.left, r.top, r.right, r.bottom); }
    public void setOval(int l, int t, int r, int b) { setRoundRect(l, t, r, b, Math.min(r - l, b - t) / 2f); }
    public void setConvexPath(Path path) { this.path = true; }
    public void setPath(Path path) { this.path = true; }
    public void offset(int x, int y) { box.offset(x, y); }

    public void set(Outline other) {
        box.set(other.box);
        radius = other.radius;
        alpha = other.alpha;
        path = other.path;
    }

    public void setRoundRect(int l, int t, int r, int b, float radius) {
        box.set(l, t, r, b);
        this.radius = radius;
        path = false;
    }
}
