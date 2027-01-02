// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import android.graphics.*;

/** Draws the same things straight and from tapes. */
public class Layers implements Runnable {
    private final StringBuilder out = new StringBuilder();

    public String toString() { return out.toString(); }

    private static Paint paint(int color) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        return paint;
    }

    private static void things(Canvas canvas) {
        canvas.save();
        canvas.translate(4, 4);
        canvas.drawRect(0, 0, 30, 20, paint(0xff2060c0));
        canvas.clipRect(0, 0, 50, 24);
        canvas.drawCircle(30, 20, 12, paint(0xffe04020));
        canvas.restore();
        canvas.rotate(10, 30, 30);
        canvas.drawRect(20, 36, 50, 50, paint(0xff30a040));
    }

    /** A ring: what is in the middle is taken out of the layer, and only of that. */
    private static void ring(Canvas canvas) {
        canvas.drawColor(0xffffe0a0);
        int count = canvas.saveLayer(null, null);
        canvas.drawCircle(30, 30, 24, paint(0xff8020a0));
        Paint clear = paint(0xff000000);
        clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        canvas.drawCircle(30, 30, 12, clear);
        canvas.restoreToCount(count);
    }

    private static Bitmap on(java.util.function.Consumer<Canvas> what) {
        Bitmap bitmap = Bitmap.createBitmap(60, 60, Bitmap.Config.ARGB_8888);
        what.accept(new Canvas(bitmap));
        return bitmap;
    }

    private static RenderNode node() {
        RenderNode node = new RenderNode("things");
        node.setPosition(0, 0, 60, 60);
        things(node.beginRecording());
        node.endRecording();
        return node;
    }

    private static String hex(Bitmap bitmap, int... at) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < at.length; i += 2) out.append(Integer.toHexString(bitmap.getPixel(at[i], at[i + 1]))).append(' ');
        return out.toString().trim();
    }

    public void run() {
        Bitmap straight = on(Layers::things);
        Picture picture = new Picture();
        things(picture.beginRecording(60, 60));
        picture.endRecording();
        out.append("picture ").append(straight.sameAs(on(c -> c.drawPicture(picture)))).append('\n');
        RenderNode node = node();
        out.append("node ").append(straight.sameAs(on(c -> c.drawRenderNode(node)))).append('\n');
        RenderNode outer = new RenderNode("outer");
        outer.setPosition(0, 0, 60, 60);
        outer.beginRecording().drawRenderNode(node);
        outer.endRecording();
        out.append("nested ").append(straight.sameAs(on(c -> c.drawRenderNode(outer)))).append('\n');
        node.setTranslationX(10);
        out.append("moved later ").append(hex(on(c -> c.drawRenderNode(outer)), 10, 8, 20, 8)).append('\n');
        node.setTranslationX(0);
        node.setAlpha(0.5f);
        out.append("faint ").append(hex(on(c -> c.drawRenderNode(outer)), 10, 8)).append('\n');
        node.setAlpha(1);
        node.setScaleX(2);
        node.setPivotX(0);
        node.setPivotY(0);
        out.append("wide ").append(hex(on(c -> c.drawRenderNode(outer)), 50, 8, 58, 40)).append('\n');
        out.append("ring ").append(hex(on(Layers::ring), 30, 30, 30, 12, 2, 2)).append('\n');
        RenderNode soft = node();
        soft.setRenderEffect(RenderEffect.createBlurEffect(6, 6, Shader.TileMode.DECAL));
        int edge = on(c -> c.drawRenderNode(soft)).getPixel(4, 14) >>> 24;
        out.append("blurred ").append(edge > 90 && edge < 170).append('\n');
        RenderNode self = new RenderNode("self");
        self.setPosition(0, 0, 60, 60);
        self.beginRecording().drawRenderNode(self);
        self.endRecording();
        out.append("itself ").append(hex(on(c -> c.drawRenderNode(self)), 1, 1)).append('\n');
        Canvas record = node.beginRecording();
        record.save();
        record.translate(5, 6);
        record.clipRect(0, 0, 10, 10);
        out.append("asks ").append(record.getClipBounds()).append(' ').append(record.getSaveCount()).append(' ').append(record.isHardwareAccelerated());
        node.endRecording();
    }
}
