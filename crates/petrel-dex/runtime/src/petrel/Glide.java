// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/**
 * Movement along one line: a glide that is slowed by something like air and ground together, a spring that
 * brings back what went too far, and a plain way from here to there. All times are in milliseconds.
 *
 * The glide slows by `c * v^(1 - a)`. So it lasts `T ~ v^a`, and the way left is `(1 - t/T)^(1 + 1/a)` of it all.
 */
public final class Glide {
    private static final double A = 0.72, N = 1 + 1 / A;
    /** How many milliseconds a glide of 1000 dp per second lasts with Android's usual friction. */
    private static final double TIME = 520, FRICTION = 0.015;
    private static final int STILL = 0, GLIDE = 1, SPRING = 2, WAY = 3;

    private int state = STILL;
    private long begin;
    private double distance, duration, edge, out, speed, stiff;
    private int start, end, now, min, max, over;
    private float friction = (float) FRICTION, velocity;

    public static int time(double velocity, float friction) {
        double v = Math.abs(velocity) / Host.density() / 1000;
        return v == 0 ? 0 : (int) (TIME * Math.pow(v * FRICTION / Math.max(friction, 1e-5), A));
    }

    /** How far a glide goes. It has the sign of the velocity. */
    public static double length(double velocity, int time) { return velocity * time / 1000 / N; }
    /** The part of the way after a part of the time. */
    public static double part(double t) { return t >= 1 ? 1 : 1 - Math.pow(1 - t, N); }
    /** The part of the first velocity after a part of the time. */
    public static double speed(double t) { return t >= 1 ? 0 : Math.pow(1 - t, N - 1); }
    /** The part of the time after a part of the way. */
    public static double when(double part) { return part >= 1 ? 1 : 1 - Math.pow(1 - part, 1 / N); }

    public void friction(float value) { friction = value; }
    public boolean still() { return state == STILL; }
    public int now() { return now; }
    public int start() { return start; }
    public int end() { return end; }
    public float velocity() { return velocity; }
    public boolean outside() { return state == SPRING; }
    public void stop() { state = STILL; }
    public int duration() { return (int) duration; }

    /** Goes to the end at once. */
    public void finish() {
        now = end;
        velocity = 0;
        state = STILL;
    }

    /** Where a way is at the moment is told with `at`. */
    public void way(int from, int delta, long time, int lasts) {
        state = WAY;
        start = now = from;
        end = from + delta;
        begin = time;
        duration = lasts;
        velocity = 0;
    }

    public void at(float part) { now = start + Math.round(part * (end - start)); }

    public void end(int value) {
        if (state == GLIDE && end != start) distance *= (double) (value - start) / (end - start);
        end = value;
        if (state == STILL) state = WAY;
    }

    public void extend(int by) { duration += by; }

    public boolean back(int from, int lowest, int highest, long time) {
        state = STILL;
        start = now = end = from;
        duration = 0;
        velocity = 0;
        if (from >= lowest && from <= highest) return false;
        spring(from < lowest ? lowest : highest, from, 0, 0, time);
        return true;
    }

    public void fling(int from, int v, int lowest, int highest, int beyond, long time) {
        start = now = end = from;
        begin = time;
        min = lowest;
        max = highest;
        over = beyond;
        velocity = v;
        duration = 0;
        state = STILL;
        int lasts = time(v, friction);
        double way = length(v, lasts);
        boolean low = from < lowest, high = from > highest;
        if (low || high) {
            // From outside only a strong throw gets back in by itself.
            boolean in = low ? v > 0 && from + way > lowest : v < 0 && from + way < highest;
            if (!in) {
                spring(low ? lowest : highest, from, v, beyond, time);
                return;
            }
        }
        if (v == 0) return;
        state = GLIDE;
        speed = v;
        distance = way;
        duration = lasts;
        end = (int) Math.round(Math.max(Math.min(from + way, Integer.MAX_VALUE), Integer.MIN_VALUE));
        int stop = Math.max(Math.min(end, highest), lowest);
        if (stop != end) {
            end = stop;
            duration = lasts * when((stop - (double) from) / way);
        }
        edge = lasts;
    }

    /** What an app found out itself: here is the edge. */
    public void reached(int from, int border, int beyond, long time) {
        if (state != GLIDE) return;
        over = beyond;
        spring(border, from, velocity, beyond, time);
    }

    /** A spring that does not swing. It starts at `from` with a velocity and goes at most `beyond` past the edge. */
    private void spring(int border, int from, float v, int beyond, long time) {
        state = SPRING;
        begin = time;
        start = from;
        now = from;
        end = border;
        out = from - border;
        speed = v / 1000;
        velocity = v;
        stiff = 0.0135;
        if (out * v >= 0) {
            if (beyond > 0) stiff = Math.max(stiff, Math.abs(speed) / (Math.E * beyond));
            else speed = 0;
        }
        double size = Math.abs(out) + Math.abs(speed) / stiff;
        duration = (Math.log(Math.max(size, 1)) + 3.2) / stiff;
    }

    /** Moves on. False when it has ended, and then it is where it had to go. */
    public boolean move(long time) {
        if (state == STILL) return false;
        double t = time - begin;
        if (state == GLIDE) {
            if (t < duration) {
                now = (int) Math.round(start + distance * part(t / edge));
                velocity = (float) (speed * speed(t / edge));
                return true;
            }
            velocity = (float) (speed * speed(duration / edge));
            now = end;
            if (over > 0 && (end == min || end == max) && Math.abs(velocity) > 1) {
                spring(end, end, velocity, over, begin + (long) duration);
                return move(time);
            }
            state = STILL;
            return false;
        }
        if (state == SPRING && t < duration) {
            double slope = speed + stiff * out, fade = Math.exp(-stiff * t);
            now = (int) Math.round(end + (out + slope * t) * fade);
            velocity = (float) ((slope - stiff * (out + slope * t)) * fade * 1000);
            return true;
        }
        finish();
        return false;
    }
}
