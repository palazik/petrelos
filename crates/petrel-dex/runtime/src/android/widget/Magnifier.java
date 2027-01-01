// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Point;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import petrel.Host;
import petrel.Looks;

/** A glass over a part of a view. It draws that view again, only larger. */
public final class Magnifier {
    public static final int SOURCE_BOUND_MAX_IN_SURFACE = 0, SOURCE_BOUND_MAX_VISIBLE = 1;

    public static final class Builder {
        private final View view;
        private int width = Looks.dp(100), height = Looks.dp(48), awayX, awayY = -Looks.dp(42);
        private float zoom = 1.25f, elevation = Looks.dp(4), corner = Looks.dp(24);
        private Drawable overlay;
        private boolean clips = true;

        public Builder(View view) {
            if (view == null) throw new NullPointerException();
            this.view = view;
        }

        public Builder setSize(int width, int height) {
            if (width <= 0 || height <= 0) throw new IllegalArgumentException("Size should be positive");
            this.width = width;
            this.height = height;
            return this;
        }

        public Builder setInitialZoom(float zoom) {
            if (zoom <= 0) throw new IllegalArgumentException("Zoom should be positive");
            this.zoom = zoom;
            return this;
        }

        public Builder setElevation(float elevation) { this.elevation = elevation; return this; }
        public Builder setCornerRadius(float cornerRadius) { corner = cornerRadius; return this; }
        public Builder setOverlay(Drawable overlay) { this.overlay = overlay; return this; }

        public Builder setDefaultSourceToMagnifierOffset(int horizontalOffset, int verticalOffset) {
            awayX = horizontalOffset;
            awayY = verticalOffset;
            return this;
        }

        public Builder setClippingEnabled(boolean clip) { clips = clip; return this; }
        public Builder setSourceBounds(int left, int top, int right, int bottom) { return this; }
        public Magnifier build() { return new Magnifier(this); }
    }

    private final Builder how;
    private final Glass glass;
    private final PopupWindow popup;
    private final int[] at = new int[2];
    private float zoom;
    /** The middle of what is looked at, in the view. */
    private float x, y;
    private int left, top;

    public Magnifier(View view) { this(new Builder(view)); }

    private Magnifier(Builder how) {
        this.how = how;
        zoom = how.zoom;
        glass = new Glass(how.view.getContext());
        popup = new PopupWindow(glass, how.width, how.height);
        popup.setBackgroundDrawable(null);
        popup.setTouchable(false);
        popup.setClippingEnabled(how.clips);
    }

    public void show(float sourceCenterX, float sourceCenterY) { show(sourceCenterX, sourceCenterY, sourceCenterX + how.awayX, sourceCenterY + how.awayY); }

    public void show(float sourceCenterX, float sourceCenterY, float magnifierCenterX, float magnifierCenterY) {
        View view = how.view;
        if (!view.isAttachedToWindow()) return;
        x = Math.max(getSourceWidth() / 2f, Math.min(view.getWidth() - getSourceWidth() / 2f, sourceCenterX));
        y = sourceCenterY;
        view.getLocationOnScreen(at);
        left = at[0] + Math.round(magnifierCenterX - how.width / 2f);
        top = at[1] + Math.round(magnifierCenterY - how.height / 2f);
        if (how.clips) {
            left = Math.max(0, Math.min(Host.width() - how.width, left));
            top = Math.max(0, Math.min(Host.height() - how.height, top));
        }
        if (popup.isShowing()) popup.update(left, top, -1, -1);
        else popup.showAtLocation(view.getWindowToken(), Gravity.TOP | Gravity.LEFT, left, top);
        glass.invalidate();
    }

    public void dismiss() { popup.dismiss(); }
    public void update() { if (popup.isShowing()) glass.invalidate(); }
    public int getWidth() { return how.width; }
    public int getHeight() { return how.height; }
    public int getSourceWidth() { return Math.round(how.width / zoom); }
    public int getSourceHeight() { return Math.round(how.height / zoom); }

    public void setZoom(float zoom) {
        if (zoom <= 0) throw new IllegalArgumentException("Zoom should be positive");
        this.zoom = zoom;
        update();
    }

    public float getZoom() { return zoom; }
    public float getElevation() { return how.elevation; }
    public float getCornerRadius() { return how.corner; }
    public int getDefaultHorizontalSourceToMagnifierOffset() { return how.awayX; }
    public int getDefaultVerticalSourceToMagnifierOffset() { return how.awayY; }
    public Drawable getOverlay() { return how.overlay; }
    public boolean isClippingEnabled() { return how.clips; }
    public Point getPosition() { return popup.isShowing() ? new Point(left, top) : null; }

    public Point getSourcePosition() {
        if (!popup.isShowing()) return null;
        how.view.getLocationOnScreen(at);
        return new Point(at[0] + Math.round(x - getSourceWidth() / 2f), at[1] + Math.round(y - getSourceHeight() / 2f));
    }

    private final class Glass extends View {
        private final int back;

        Glass(Context context) {
            super(context);
            back = Looks.color(context, android.R.attr.colorBackground, Host.dark() ? 0xff151618 : 0xfffafafa);
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(back);
            shape.setCornerRadius(how.corner);
            shape.setStroke(Math.max(1, Looks.dp(1)), Looks.faint(0xff808080, 0.5f));
            setBackground(shape);
            setClipToOutline(true);
        }

        @Override protected void onDraw(Canvas canvas) {
            int saved = canvas.save();
            canvas.translate(getWidth() / 2f, getHeight() / 2f);
            canvas.scale(zoom, zoom);
            canvas.translate(-x, -y);
            how.view.draw(canvas);
            canvas.restoreToCount(saved);
            if (how.overlay == null) return;
            how.overlay.setBounds(0, 0, getWidth(), getHeight());
            how.overlay.draw(canvas);
        }
    }
}
