// SPDX-License-Identifier: GPL-3.0-or-later
package android.window;

public final class BackEvent {
    public static final int EDGE_LEFT = 0, EDGE_RIGHT = 1, EDGE_NONE = 2;
    private final float x, y, progress;
    private final int edge;
    private final long time;

    public BackEvent(float x, float y, float progress, int edge) { this(x, y, progress, edge, 0); }

    public BackEvent(float x, float y, float progress, int edge, long time) {
        this.x = x;
        this.y = y;
        this.progress = progress;
        this.edge = edge;
        this.time = time;
    }

    public float getProgress() { return progress; }
    public float getTouchX() { return x; }
    public float getTouchY() { return y; }
    public int getSwipeEdge() { return edge; }
    public long getFrameTimeMillis() { return time; }
}
