// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** Walks along the lines of a path. */
public class PathMeasure {
    public static final int POSITION_MATRIX_FLAG = 1, TANGENT_MATRIX_FLAG = 2;

    /** The lines one after the other: how many points, whether closed, and the points. */
    private int[] flat = new int[0];
    private int at, points;
    private boolean closed, force;
    /** How far it is to each point of the line. */
    private float[] far = new float[0];

    public PathMeasure() {}

    public PathMeasure(Path path, boolean force) {
        setPath(path, force);
    }

    public void setPath(Path path, boolean force) {
        flat = path == null ? new int[0] : petrel.Draw.flatPath(path.petrel);
        this.force = force;
        at = 0;
        measure();
    }

    private float x(int i) { return Float.intBitsToFloat(flat[at + 2 + 2 * (i % points)]); }
    private float y(int i) { return Float.intBitsToFloat(flat[at + 3 + 2 * (i % points)]); }

    private void measure() {
        points = at < flat.length ? flat[at] : 0;
        closed = points > 0 && (flat[at + 1] != 0 || force);
        int stops = points == 0 ? 0 : closed ? points + 1 : points;
        far = new float[stops];
        for (int i = 1; i < stops; i++) far[i] = far[i - 1] + (float) Math.hypot(x(i) - x(i - 1), y(i) - y(i - 1));
    }

    public boolean nextContour() {
        if (points == 0) return false;
        at += 2 + 2 * points;
        measure();
        return points > 0;
    }

    public float getLength() { return far.length == 0 ? 0 : far[far.length - 1]; }
    public boolean isClosed() { return closed; }

    /** The line piece in which a place is. */
    private int piece(float distance) {
        int i = java.util.Arrays.binarySearch(far, distance);
        i = i < 0 ? -i - 1 : i;
        return Math.max(1, Math.min(far.length - 1, i));
    }

    public boolean getPosTan(float distance, float[] place, float[] way) {
        if (far.length < 2 || getLength() == 0) return false;
        distance = Math.max(0, Math.min(getLength(), distance));
        int i = piece(distance);
        float length = far[i] - far[i - 1], part = length == 0 ? 0 : (distance - far[i - 1]) / length;
        float dx = x(i) - x(i - 1), dy = y(i) - y(i - 1);
        if (place != null) {
            place[0] = x(i - 1) + dx * part;
            place[1] = y(i - 1) + dy * part;
        }
        if (way != null) {
            way[0] = length == 0 ? 1 : dx / length;
            way[1] = length == 0 ? 0 : dy / length;
        }
        return true;
    }

    public boolean getMatrix(float distance, Matrix out, int flags) {
        float[] place = new float[2], way = new float[2];
        if (!getPosTan(distance, place, way)) return false;
        out.reset();
        if ((flags & TANGENT_MATRIX_FLAG) != 0) out.setSinCos(way[1], way[0]);
        if ((flags & POSITION_MATRIX_FLAG) != 0) out.postTranslate(place[0], place[1]);
        return true;
    }

    public boolean getSegment(float start, float end, Path out, boolean move) {
        start = Math.max(0, start);
        end = Math.min(getLength(), end);
        float[] place = new float[2];
        if (start > end || !getPosTan(start, place, null)) return false;
        if (move || out.isEmpty()) out.moveTo(place[0], place[1]);
        else out.lineTo(place[0], place[1]);
        for (int i = piece(start); i < far.length && far[i] < end; i++) if (far[i] > start) out.lineTo(x(i), y(i));
        getPosTan(end, place, null);
        out.lineTo(place[0], place[1]);
        return true;
    }
}
