// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import petrel.Draw;
import petrel.Peer;

/** A GIF that an app moves by itself. */
public class Movie {
    private final Peer film;
    private final int[] times;
    private final int width, height;
    private int shown = -1, wanted;
    private Bitmap picture;

    private Movie(Peer film, int width, int height) {
        this.film = film;
        this.width = width;
        this.height = height;
        times = Draw.filmTimes(film);
    }

    public static Movie decodeByteArray(byte[] bytes, int start, int count) {
        int[] found = new int[3];
        if (!"image/gif".equals(Draw.aboutPicture(bytes, start, count, found))) return null;
        Peer film = Draw.openFilm(bytes, start, count);
        return film == null ? null : new Movie(film, found[0], found[1]);
    }

    public static Movie decodeStream(java.io.InputStream in) {
        if (in == null) return null;
        try {
            java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            byte[] part = new byte[8192];
            for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
            return decodeByteArray(all.toByteArray(), 0, all.size());
        } catch (java.io.IOException e) {
            return null;
        }
    }

    public static Movie decodeFile(String path) {
        try (java.io.InputStream in = new java.io.FileInputStream(path)) {
            return decodeStream(in);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    public int width() { return width; }
    public int height() { return height; }
    public boolean isOpaque() { return false; }

    public int duration() {
        int sum = 0;
        for (int i = 0; i < times.length - 1; i++) sum += times[i];
        return sum;
    }

    public boolean setTime(int time) {
        int next = 0;
        for (int sum = times[0]; next < times.length - 2 && sum <= time; ) sum += times[++next];
        boolean other = next != wanted || shown < 0;
        wanted = next;
        return other;
    }

    public void draw(Canvas canvas, float x, float y) { draw(canvas, x, y, null); }

    public void draw(Canvas canvas, float x, float y, Paint paint) {
        while (shown != wanted) {
            Peer one = Draw.filmNext(film);
            if (one == null) break;
            shown = (shown + 1) % (times.length - 1);
            picture = Bitmap.petrelOf(one, false, 0);
        }
        if (picture != null) canvas.drawBitmap(picture, x, y, paint);
    }
}
