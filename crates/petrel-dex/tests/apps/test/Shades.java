// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import android.animation.Animator;
import android.app.Activity;
import android.graphics.*;
import android.os.Bundle;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.widget.FrameLayout;

/** Shadows, things out of focus, and a view that appears in a growing circle. */
public final class Shades extends Activity {
    private static String at(Bitmap picture, int... places) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < places.length; i += 2) out.append(' ').append(Integer.toHexString(picture.getPixel(places[i], places[i + 1])));
        return out.toString();
    }

    private static String drawn() {
        StringBuilder out = new StringBuilder();
        for (BlurMaskFilter.Blur kind : BlurMaskFilter.Blur.values()) {
            Bitmap picture = Bitmap.createBitmap(60, 60, Bitmap.Config.ARGB_8888);
            Paint paint = new Paint();
            paint.setColor(0xff0000ff);
            paint.setMaskFilter(new BlurMaskFilter(6, kind));
            new Canvas(picture).drawRect(20, 20, 40, 40, paint);
            int out1 = picture.getPixel(17, 30) >>> 24, edge = picture.getPixel(21, 30) >>> 24, middle = picture.getPixel(30, 30) >>> 24;
            out.append(kind).append(out1 > 20 && out1 < 128 ? " soft" : " " + out1).append(edge > 128 && edge < 250 ? " soft" : " " + edge).append(middle > 240 ? " full" : " " + middle).append('\n');
        }
        Bitmap picture = Bitmap.createBitmap(60, 60, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint();
        paint.setColor(0xff00ff00);
        paint.setShadowLayer(4, 10, 10, 0x80ff0000);
        new Canvas(picture).drawRect(10, 10, 30, 30, paint);
        int far = picture.getPixel(35, 35);
        return out.append("shadow").append(at(picture, 20, 20, 5, 5)).append(far >>> 24 > 100 && far >>> 24 <= 128 && (far & 0xffffff) == 0xff0000 ? " red" : " " + Integer.toHexString(far)).toString();
    }

    private View add(FrameLayout in, int x, int y, int color) {
        View view = new View(this);
        view.setBackgroundColor(color);
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(100, 100);
        place.leftMargin = x;
        place.topMargin = y;
        in.addView(view, place);
        return view;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout all = new FrameLayout(this);
        setContentView(all);
        add(all, 100, 200, 0xff112233).setElevation(16);
        add(all, 400, 200, 0).setElevation(16);
        add(all, 100, 500, 0xffff0000).setRenderEffect(RenderEffect.createBlurEffect(10, 10, Shader.TileMode.DECAL));
        View last = add(all, 400, 500, 0xff00aa00);
        last.setVisibility(View.INVISIBLE);
        last.setOnClickListener(view -> {
            android.widget.TextView said = new android.widget.TextView(this);
            said.setTextSize(8);
            said.setText(drawn());
            setContentView(said);
        });
        all.setOnClickListener(view -> {
            Animator show = ViewAnimationUtils.createCircularReveal(last, 50, 50, 0, 80);
            show.setDuration(200);
            last.setVisibility(View.VISIBLE);
            show.start();
        });
    }
}
