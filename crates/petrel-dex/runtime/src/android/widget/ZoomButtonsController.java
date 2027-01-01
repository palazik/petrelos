// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import petrel.Looks;

@Deprecated
public class ZoomButtonsController implements View.OnTouchListener {
    public interface OnZoomListener {
        void onVisibilityChanged(boolean visible);
        void onZoom(boolean zoomIn);
    }

    private final View owner;
    private final FrameLayout box;
    private final ZoomControls controls;
    private final PopupWindow popup;
    private boolean leaves = true, visible;
    private OnZoomListener listener;
    private final Runnable leave = () -> setVisible(false);

    public ZoomButtonsController(View ownerView) {
        owner = ownerView;
        Context context = owner.getContext();
        box = new FrameLayout(context);
        controls = new ZoomControls(context);
        controls.setOnZoomInClickListener(view -> zoom(true));
        controls.setOnZoomOutClickListener(view -> zoom(false));
        box.addView(controls, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        popup = new PopupWindow(box, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        popup.setBackgroundDrawable(null);
        popup.setTouchModal(false);
    }

    private void zoom(boolean in) {
        later();
        if (listener != null) listener.onZoom(in);
    }

    private void later() {
        owner.removeCallbacks(leave);
        if (leaves) owner.postDelayed(leave, ViewConfiguration.getZoomControlsTimeout());
    }

    public void setZoomInEnabled(boolean enabled) { controls.setIsZoomInEnabled(enabled); }
    public void setZoomOutEnabled(boolean enabled) { controls.setIsZoomOutEnabled(enabled); }
    public void setZoomSpeed(long speed) { controls.setZoomSpeed(speed); }
    public void setOnZoomListener(OnZoomListener listener) { this.listener = listener; }

    public void setFocusable(boolean focusable) {
        popup.setFocusable(focusable);
        popup.update();
    }

    public boolean isAutoDismissed() { return leaves; }

    public void setAutoDismissed(boolean autoDismiss) {
        leaves = autoDismiss;
        if (visible) later();
    }

    public boolean isVisible() { return visible; }

    public void setVisible(boolean visible) {
        if (visible) {
            if (!owner.isAttachedToWindow()) return;
            later();
        }
        if (this.visible == visible) return;
        this.visible = visible;
        if (visible) {
            int[] at = new int[2];
            owner.getLocationOnScreen(at);
            box.measure(0, 0);
            popup.showAtLocation(owner.getWindowToken(), Gravity.TOP | Gravity.LEFT, at[0] + (owner.getWidth() - box.getMeasuredWidth()) / 2,
                at[1] + owner.getHeight() - box.getMeasuredHeight() - Looks.dp(16));
        } else {
            owner.removeCallbacks(leave);
            popup.dismiss();
        }
        if (listener != null) listener.onVisibilityChanged(visible);
    }

    public ViewGroup getContainer() { return box; }
    public View getZoomControls() { return controls; }
    /** The buttons have a window of their own, so the touches of the owner stay with it. */
    @Override public boolean onTouch(View v, MotionEvent event) { return false; }
}
