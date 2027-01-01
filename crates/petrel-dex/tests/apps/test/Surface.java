// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.graphics.*;
import android.view.*;
import android.os.*;
public class Surface extends android.app.Activity implements SurfaceHolder.Callback, Runnable {
    SurfaceHolder holder;
    Bitmap image;
    int count;
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        SurfaceView view = new SurfaceView(this);
        setContentView(view);
        holder = view.getHolder();
        holder.addCallback(this);
    }
    public void surfaceCreated(SurfaceHolder surface) {
        image = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
    }
    public void surfaceChanged(SurfaceHolder surface, int format, int width, int height) {
        run();
    }
    public void surfaceDestroyed(SurfaceHolder surface) {}
    public void run() {
        new Canvas(image).drawColor(count == 2 ? 0xff0000ff : 0xffff0000);
        Canvas frame = holder.lockCanvas();
        frame.drawBitmap(image, 0, 0, null);
        holder.unlockCanvasAndPost(frame);
        if (++count < 3) new Handler().postDelayed(this, 16);
    }
}
