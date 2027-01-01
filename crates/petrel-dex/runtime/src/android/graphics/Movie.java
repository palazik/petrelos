// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** Moving pictures cannot be read. */
public class Movie {
    public static Movie decodeStream(java.io.InputStream in) { return null; }
    public int width() { return 0; }
    public int height() { return 0; }
    public int duration() { return 0; }
    public boolean setTime(int time) { return false; }
    public void draw(Canvas canvas, float x, float y) {}
}
