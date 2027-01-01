// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Small signs made of lines, which widgets have where a theme gives none. */
public final class Glyph extends Drawable {
    public static final int DOWN = 0, UP = 1, LEFT = 2, RIGHT = 3, PLUS = 4, MINUS = 5, CLOSE = 6, SEARCH = 7, PLAY = 8, PAUSE = 9,
        NEXT = 10, PREVIOUS = 11, FORWARD = 12, BACKWARD = 13, GO = 14, CLOCK = 15, PERSON = 16, SHARE = 17, MORE = 18, ARROW = 19;
    /** A sign that points down when something is open, and to the side when it is not. */
    public static final int OPENS = 20;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int kind, size, color;
    private ColorStateList tint;
    private int alpha = 255;
    private boolean open;

    public Glyph(int kind, float points, int color) {
        this.kind = kind;
        this.color = color;
        size = Looks.dp(points);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
    @Override public int getAlpha() { return alpha; }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public void setTintList(ColorStateList tint) { this.tint = tint; invalidateSelf(); }
    @Override public boolean isStateful() { return kind == OPENS || tint != null && tint.isStateful(); }
    @Override protected void onBoundsChange(Rect bounds) { build(); }

    @Override protected boolean onStateChange(int[] state) {
        boolean now = false;
        for (int one : state) now |= one == android.R.attr.state_expanded;
        boolean other = now != open;
        open = now;
        if (other) build();
        return other || tint != null && tint.isStateful();
    }

    private void line(float... p) {
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
    }

    /** All signs are drawn on a field of 24. */
    private void build() {
        path.rewind();
        switch (kind == OPENS ? open ? DOWN : RIGHT : kind) {
            case DOWN: line(6, 9, 12, 15, 18, 9); break;
            case UP: line(6, 15, 12, 9, 18, 15); break;
            case LEFT: line(15, 6, 9, 12, 15, 18); break;
            case RIGHT: line(9, 6, 15, 12, 9, 18); break;
            case PLUS: line(12, 5, 12, 19); line(5, 12, 19, 12); break;
            case MINUS: line(5, 12, 19, 12); break;
            case CLOSE: line(6, 6, 18, 18); line(18, 6, 6, 18); break;
            case SEARCH: path.addCircle(10.5f, 10.5f, 6, Path.Direction.CW); line(15, 15, 20, 20); break;
            case ARROW: line(19, 12, 5, 12); line(11, 6, 5, 12, 11, 18); break;
            case MORE: for (int y = 5; y < 20; y += 7) path.addCircle(12, y, 0.9f, Path.Direction.CW); break;
            case GO: line(5, 12, 19, 12); line(13, 6, 19, 12, 13, 18); break;
            case PLAY: line(8, 5, 19, 12, 8, 19); path.close(); break;
            case PAUSE: line(9, 6, 9, 18); line(15, 6, 15, 18); break;
            case NEXT: line(6, 6, 14, 12, 6, 18); path.close(); line(18, 6, 18, 18); break;
            case PREVIOUS: line(18, 6, 10, 12, 18, 18); path.close(); line(6, 6, 6, 18); break;
            case FORWARD: line(5, 7, 11, 12, 5, 17); line(13, 7, 19, 12, 13, 17); break;
            case BACKWARD: line(11, 7, 5, 12, 11, 17); line(19, 7, 13, 12, 19, 17); break;
            case CLOCK: path.addCircle(12, 12, 8, Path.Direction.CW); line(12, 8, 12, 12, 15, 14); break;
            case PERSON:
                path.addCircle(12, 8.5f, 3.5f, Path.Direction.CW);
                path.moveTo(5, 19);
                path.cubicTo(5, 12.5f, 19, 12.5f, 19, 19);
                break;
            case SHARE: line(17, 6, 7, 12, 17, 18); path.addCircle(17, 6, 2, Path.Direction.CW); path.addCircle(7, 12, 2, Path.Direction.CW);
                path.addCircle(17, 18, 2, Path.Direction.CW); break;
            default:
        }
    }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        float side = Math.min(b.width(), b.height());
        if (side <= 0) return;
        int now = tint == null ? color : tint.getColorForState(getState(), tint.getDefaultColor());
        paint.setColor(Looks.faint(now, alpha / 255f));
        paint.setStyle(kind == MORE || kind == PLAY || kind == NEXT || kind == PREVIOUS ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        int saved = canvas.save();
        canvas.translate(b.exactCenterX() - side / 2, b.exactCenterY() - side / 2);
        canvas.scale(side / 24, side / 24);
        canvas.drawPath(path, paint);
        canvas.restoreToCount(saved);
    }
}
