// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

/** How fast fingers move, from where they were in the last tenth of a second. */
public final class VelocityTracker {
    private static final int KEPT = 12, FINGERS = 4;
    private static final long REACH = 100;
    private static VelocityTracker spare;

    private final long[][] times = new long[FINGERS][KEPT];
    private final float[][] xs = new float[FINGERS][KEPT], ys = new float[FINGERS][KEPT];
    private final int[] next = new int[FINGERS], count = new int[FINGERS];
    private final float[] vx = new float[FINGERS], vy = new float[FINGERS];
    private int main;

    private VelocityTracker() {}

    public static synchronized VelocityTracker obtain() {
        VelocityTracker out = spare == null ? new VelocityTracker() : spare;
        spare = null;
        out.clear();
        return out;
    }

    public static VelocityTracker obtain(String strategy) { return obtain(); }

    public void recycle() { synchronized (VelocityTracker.class) { spare = this; } }

    public void clear() {
        for (int i = 0; i < FINGERS; i++) {
            count[i] = next[i] = 0;
            vx[i] = vy[i] = 0;
        }
    }

    public void addMovement(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            clear();
            main = event.getPointerId(0);
        }
        // Where a finger leaves the screen is where it was last.
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) return;
        for (int i = 0, n = event.getPointerCount(); i < n; i++) {
            int id = event.getPointerId(i);
            if (id >= FINGERS) continue;
            int at = next[id];
            times[id][at] = event.getEventTime();
            xs[id][at] = event.getX(i);
            ys[id][at] = event.getY(i);
            next[id] = (at + 1) % KEPT;
            if (count[id] < KEPT) count[id]++;
        }
    }

    public void computeCurrentVelocity(int units) { computeCurrentVelocity(units, Float.MAX_VALUE); }

    /** The line that fits best, where the newest places count most. */
    public void computeCurrentVelocity(int units, float most) {
        for (int id = 0; id < FINGERS; id++) {
            vx[id] = vy[id] = 0;
            int n = count[id];
            if (n < 2) continue;
            int last = (next[id] + KEPT - 1) % KEPT;
            long end = times[id][last];
            float weights = 0, t = 0, x = 0, y = 0, tt = 0, tx = 0, ty = 0;
            for (int k = 0; k < n; k++) {
                int at = (last + KEPT - k) % KEPT;
                float age = end - times[id][at];
                if (age > REACH) break;
                float w = 1 - age / (REACH + 40), when = -age, px = xs[id][at] - xs[id][last], py = ys[id][at] - ys[id][last];
                weights += w;
                t += w * when;
                x += w * px;
                y += w * py;
                tt += w * when * when;
                tx += w * when * px;
                ty += w * when * py;
            }
            float below = weights * tt - t * t;
            if (below < 1e-3f) continue;
            vx[id] = Math.max(-most, Math.min(most, (weights * tx - t * x) / below * units));
            vy[id] = Math.max(-most, Math.min(most, (weights * ty - t * y) / below * units));
        }
    }

    public float getXVelocity() { return getXVelocity(main); }
    public float getYVelocity() { return getYVelocity(main); }
    public float getXVelocity(int id) { return id < 0 || id >= FINGERS ? 0 : vx[id]; }
    public float getYVelocity(int id) { return id < 0 || id >= FINGERS ? 0 : vy[id]; }
    public boolean isAxisSupported(int axis) { return axis < 2; }
    public float getAxisVelocity(int axis) { return axis == 0 ? getXVelocity() : axis == 1 ? getYVelocity() : 0; }
    public float getAxisVelocity(int axis, int id) { return axis == 0 ? getXVelocity(id) : axis == 1 ? getYVelocity(id) : 0; }
}
