// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import android.graphics.*;

/** Draws on the screen and on a bitmap, and keeps a file. */
public class Shapes implements Runnable {
    private String out = "";

    public String toString() { return out; }

    public void run() {
        Bitmap bitmap = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888);
        Canvas on = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        on.drawColor(Color.WHITE);
        paint.setColor(Color.RED);
        on.drawCircle(20, 20, 10, paint);
        paint.setColor(Color.BLUE);
        on.save();
        on.translate(30, 0);
        on.scale(2, 1);
        on.drawRect(0, 0, 5, 5, paint);
        on.restore();
        out += Integer.toHexString(bitmap.getPixel(20, 20)) + " " + Integer.toHexString(bitmap.getPixel(35, 2)) + " " + Integer.toHexString(bitmap.getPixel(1, 1));

        Matrix matrix = new Matrix();
        matrix.setRotate(90, 10, 10);
        float[] point = {10, 0};
        matrix.mapPoints(point);
        Path path = new Path();
        path.moveTo(0, 0);
        path.lineTo(30, 40);
        out += " " + point[0] + "," + point[1] + " " + new PathMeasure(path, false).getLength();

        try {
            java.io.File file = new java.io.File(petrel.Files.PRIVATE, "a/note.txt");
            file.getParentFile().mkdirs();
            java.io.FileWriter writer = new java.io.FileWriter(file);
            writer.write("kept");
            writer.close();
            out += " " + file.length();
        } catch (java.io.IOException e) {
            out += " " + e;
        }

        petrel.Peer screen = petrel.Draw.onScreen(200, 200);
        Canvas seen = Canvas.petrelOn(screen, 200, 200);
        seen.drawRoundRect(10, 10, 110, 60, 8, 8, paint);
        seen.drawText("Hello", 20, 40, paint);
        seen.drawBitmap(bitmap, 0, 100, null);
        petrel.Draw.show(screen);
    }
}
