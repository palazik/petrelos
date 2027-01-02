// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Movie;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Base64;

/** A picture with three parts that are shown for 40, 120 and 80 milliseconds. */
public class Films extends Activity {
    private static final String GIF = "R0lGODlhGAAQAIIAAAAAAAsNBII8/cfdAcJrMIh1NAAAAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQJBAAAACwAAAAAGAAQAAAIUAABCBxIUGCAgwcHKFRYsKFBhAgXMmwooKIAiBglDihosSJGiBoJdrT4MUBIkSM9gpToMKUAhzAHjoxJs6bNmzhz6tzJs6fPnwIJCBUqsEBAACH5BAkMAAAALAAAAAAYABAAggAAAF+XPdgOceuUC3ewdthhmwAAAAAAAAhPAAEIHEiwoMGDCBMqXMgwYYCHDxsWhEhRokCKGC1irChRwMYAAgcwFEASowAAA0QuJMmyZUqVK1uSRJmyY8uBNS0eLKBzZ8+fBQkIFTowIAAh+QQJCAAAACwAAAAAGAAQAIIAAACdyVcs4De9+g/UWLsAAAAAAAAAAAAIUAABCBxIsKDBgwgLBli4MGFChhAdGoRIUSJBihEtDsQYQKPCjB5DihxJsqRIAShRHhzAkiUBAgRTpjTYsuZLgTJnEqzJ82ZOlTt5trwJ4GdAADs=";

    private LinearLayout all;

    private void say(String text) {
        TextView line = new TextView(this);
        line.setText(text);
        all.addView(line);
    }

    private static int sum(Drawable picture) {
        Bitmap out = Bitmap.createBitmap(24, 16, Bitmap.Config.ARGB_8888);
        picture.setBounds(0, 0, 24, 16);
        picture.draw(new Canvas(out));
        int[] all = new int[24 * 16];
        out.getPixels(all, 0, 24, 0, 0, 24, 16);
        return java.util.Arrays.hashCode(all);
    }

    protected void onCreate(Bundle state) {
        super.onCreate(state);
        all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        setContentView(all);
        byte[] bytes = Base64.getDecoder().decode(GIF);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        say(options.outWidth + " " + options.outHeight + " " + options.outMimeType);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 4;
        Bitmap small = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        say(small.getWidth() + " " + small.getHeight());
        Movie movie = Movie.decodeByteArray(bytes, 0, bytes.length);
        say(movie.duration() + " " + movie.setTime(0) + " " + movie.setTime(30) + " " + movie.setTime(50) + " " + movie.setTime(230));
        ImageView view = new ImageView(this);
        all.addView(view, new LinearLayout.LayoutParams(240, 160));
        // Only after the first layout is it known how large a view is.
        view.post(() -> say("size " + (view.getWidth() > 0)));
        try {
            AnimatedImageDrawable film = (AnimatedImageDrawable) ImageDecoder.decodeDrawable(ImageDecoder.createSource(bytes), (decoder, info, source) -> say(info.getSize() + " " + info.isAnimated()));
            view.setImageDrawable(film);
            int first = sum(film);
            film.setRepeatCount(1);
            film.registerAnimationCallback(new android.graphics.drawable.Animatable2.AnimationCallback() {
                @Override public void onAnimationEnd(Drawable drawable) { say("over " + film.isRunning() + " " + (sum(film) == first)); }
            });
            film.start();
            long start = android.os.SystemClock.uptimeMillis();
            int[] last = {first};
            view.postOnAnimation(new Runnable() {
                public void run() {
                    int now = sum(film);
                    if (now != last[0]) say("next after " + (android.os.SystemClock.uptimeMillis() - start) / 20 * 20);
                    last[0] = now;
                    if (film.isRunning()) view.postOnAnimation(this);
                }
            });
        } catch (java.io.IOException e) {
            say(e.toString());
        }
    }
}
