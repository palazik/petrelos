// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.TypedValue;
import android.view.ActionMode;
import android.view.ContextMenu;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toolbar;
import java.lang.ref.WeakReference;

public class Dialog implements DialogInterface, Window.Callback, KeyEvent.Callback, View.OnCreateContextMenuListener {
    private static final int DISMISS = 1, CANCEL = 2, SHOW = 3;
    private static final String SHOWING = "android:dialogShowing", HIERARCHY = "android:dialogHierarchy";

    private final Context context;
    private final Window window;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Handler listeners = new Listeners(this);
    private final Activity home;
    private Activity owner;
    private View decor;
    private ActionBar bar;
    private boolean created, showing, canceled, cancelable = true;
    private Message cancel, dismiss, show;
    private OnKeyListener keys;

    private static final class Listeners extends Handler {
        private final WeakReference<DialogInterface> dialog;

        Listeners(Dialog dialog) {
            super(Looper.getMainLooper());
            this.dialog = new WeakReference<>(dialog);
        }

        public void handleMessage(Message message) {
            switch (message.what) {
                case DISMISS: ((OnDismissListener) message.obj).onDismiss(dialog.get()); break;
                case CANCEL: ((OnCancelListener) message.obj).onCancel(dialog.get()); break;
                case SHOW: ((OnShowListener) message.obj).onShow(dialog.get()); break;
            }
        }
    }

    public Dialog(Context context) {
        this(context, 0);
    }

    public Dialog(Context context, int theme) {
        if (theme == 0) {
            TypedValue value = new TypedValue();
            context.getTheme().resolveAttribute(android.R.attr.dialogTheme, value, true);
            theme = value.resourceId;
        }
        this.context = new ContextThemeWrapper(context, theme);
        home = Activity.petrelOf(context);
        window = new petrel.PhoneWindow(this.context);
        window.setCallback(this);
        window.setWindowManager(petrel.Screen.manager(context), null, null);
        window.setGravity(Gravity.CENTER);
    }

    protected Dialog(Context context, boolean cancelable, OnCancelListener listener) {
        this(context);
        this.cancelable = cancelable;
        setOnCancelListener(listener);
    }

    public final Context getContext() { return context; }

    public ActionBar getActionBar() {
        if (bar == null && window.getDecorView() != null) {
            Toolbar own = ((petrel.PhoneWindow) window).petrelBar();
            if (own != null) bar = new petrel.ToolbarActionBar(own, this);
        }
        return bar;
    }

    public final void setOwnerActivity(Activity activity) { owner = activity; }
    public final Activity getOwnerActivity() { return owner; }
    public boolean isShowing() { return decor != null && decor.getVisibility() == View.VISIBLE; }

    public void create() { if (!created) dispatchOnCreate(null); }

    public void show() {
        if (showing) {
            if (decor != null) decor.setVisibility(View.VISIBLE);
            return;
        }
        if (home != null && home.isDestroyed()) throw new WindowManager.BadTokenException("Unable to add window -- is your activity running?");
        canceled = false;
        if (!created) dispatchOnCreate(null);
        onStart();
        decor = window.getDecorView();
        WindowManager.LayoutParams look = window.getAttributes();
        if (look.type < WindowManager.LayoutParams.TYPE_APPLICATION) look.type = WindowManager.LayoutParams.TYPE_APPLICATION;
        decor.setVisibility(View.VISIBLE);
        window.getWindowManager().addView(decor, look);
        showing = true;
        if (home != null) home.petrelDialog(this, true);
        if (show != null) Message.obtain(show).sendToTarget();
    }

    public void hide() { if (decor != null) decor.setVisibility(View.GONE); }

    public void dismiss() {
        if (Looper.myLooper() == handler.getLooper()) dismissNow();
        else handler.post(this::dismissNow);
    }

    private void dismissNow() {
        if (decor == null || !showing) return;
        View gone = decor;
        decor = null;
        window.getWindowManager().removeViewImmediate(gone);
        window.closeAllPanels();
        onStop();
        showing = false;
        if (home != null) home.petrelDialog(this, false);
        if (dismiss != null) Message.obtain(dismiss).sendToTarget();
    }

    /** The activity below is gone, and nobody has closed this before. */
    void petrelLost() {
        if (!showing || decor == null) return;
        window.getWindowManager().removeViewImmediate(decor);
        decor = null;
        showing = false;
    }

    void dispatchOnCreate(Bundle saved) {
        if (created) return;
        onCreate(saved);
        created = true;
    }

    protected void onCreate(Bundle saved) {}
    protected void onStart() { if (bar != null) bar.setShowHideAnimationEnabled(true); }
    protected void onStop() { if (bar != null) bar.setShowHideAnimationEnabled(false); }

    public Bundle onSaveInstanceState() {
        Bundle out = new Bundle();
        out.putBoolean(SHOWING, showing);
        if (created) out.putBundle(HIERARCHY, window.saveHierarchyState());
        return out;
    }

    public void onRestoreInstanceState(Bundle saved) {
        Bundle state = saved.getBundle(HIERARCHY);
        if (state == null) return;
        dispatchOnCreate(saved);
        window.restoreHierarchyState(state);
        if (saved.getBoolean(SHOWING)) show();
    }

    public Window getWindow() { return window; }
    public View getCurrentFocus() { return window.getCurrentFocus(); }
    public <T extends View> T findViewById(int id) { return window.findViewById(id); }

    public final <T extends View> T requireViewById(int id) {
        T out = findViewById(id);
        if (out == null) throw new IllegalArgumentException("ID does not reference a View inside this Dialog");
        return out;
    }

    public void setContentView(int layout) { window.setContentView(layout); }
    public void setContentView(View view) { window.setContentView(view); }
    public void setContentView(View view, ViewGroup.LayoutParams params) { window.setContentView(view, params); }
    public void addContentView(View view, ViewGroup.LayoutParams params) { window.addContentView(view, params); }

    public void setTitle(CharSequence title) {
        window.setTitle(title);
        window.getAttributes().setTitle(title);
        if (bar != null) bar.setWindowTitle(title);
    }

    public void setTitle(int id) { setTitle(context.getText(id)); }

    // ---- Keys and fingers

    public boolean onKeyDown(int code, KeyEvent event) {
        if (code != KeyEvent.KEYCODE_BACK && code != KeyEvent.KEYCODE_ESCAPE) return false;
        event.startTracking();
        return true;
    }

    public boolean onKeyLongPress(int code, KeyEvent event) { return false; }

    public boolean onKeyUp(int code, KeyEvent event) {
        if (code != KeyEvent.KEYCODE_BACK && code != KeyEvent.KEYCODE_ESCAPE || !event.isTracking() || event.isCanceled()) return false;
        onBackPressed();
        return true;
    }

    public boolean onKeyMultiple(int code, int count, KeyEvent event) { return false; }
    public void onBackPressed() { if (cancelable) cancel(); }
    public boolean onKeyShortcut(int code, KeyEvent event) { return false; }

    public boolean onTouchEvent(MotionEvent event) {
        if (!cancelable || !showing || !window.shouldCloseOnTouch(context, event)) return false;
        cancel();
        return true;
    }

    public boolean onTrackballEvent(MotionEvent event) { return false; }
    public boolean onGenericMotionEvent(MotionEvent event) { return false; }
    public void onWindowAttributesChanged(WindowManager.LayoutParams params) { if (decor != null && showing) window.getWindowManager().updateViewLayout(decor, params); }
    public void onContentChanged() {}
    public void onWindowFocusChanged(boolean has) {}
    public void onAttachedToWindow() {}
    public void onDetachedFromWindow() {}

    public boolean dispatchKeyEvent(KeyEvent event) {
        if (keys != null && keys.onKey(this, event.getKeyCode(), event)) return true;
        if (window.superDispatchKeyEvent(event)) return true;
        return event.dispatch(this, decor == null ? null : decor.getKeyDispatcherState(), this);
    }

    public boolean dispatchKeyShortcutEvent(KeyEvent event) { return window.superDispatchKeyShortcutEvent(event) || onKeyShortcut(event.getKeyCode(), event); }
    public boolean dispatchTouchEvent(MotionEvent event) { return window.superDispatchTouchEvent(event) || onTouchEvent(event); }
    public boolean dispatchTrackballEvent(MotionEvent event) { return window.superDispatchTrackballEvent(event) || onTrackballEvent(event); }
    public boolean dispatchGenericMotionEvent(MotionEvent event) { return window.superDispatchGenericMotionEvent(event) || onGenericMotionEvent(event); }

    public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) {
        event.setClassName(getClass().getName());
        event.setPackageName(context.getPackageName());
        return false;
    }

    // ---- Menus

    public View onCreatePanelView(int feature) { return null; }
    public boolean onCreatePanelMenu(int feature, Menu menu) { return feature == Window.FEATURE_OPTIONS_PANEL && onCreateOptionsMenu(menu); }
    public boolean onPreparePanel(int feature, View view, Menu menu) { return feature != Window.FEATURE_OPTIONS_PANEL || onPrepareOptionsMenu(menu) && menu.hasVisibleItems(); }

    public boolean onMenuOpened(int feature, Menu menu) {
        if (feature == Window.FEATURE_ACTION_BAR && bar != null) bar.dispatchMenuVisibilityChanged(true);
        return true;
    }

    public boolean onMenuItemSelected(int feature, MenuItem item) { return feature == Window.FEATURE_CONTEXT_MENU ? onContextItemSelected(item) : onOptionsItemSelected(item); }
    public void onPanelClosed(int feature, Menu menu) { if (feature == Window.FEATURE_ACTION_BAR && bar != null) bar.dispatchMenuVisibilityChanged(false); }
    public boolean onCreateOptionsMenu(Menu menu) { return true; }
    public boolean onPrepareOptionsMenu(Menu menu) { return true; }
    public boolean onOptionsItemSelected(MenuItem item) { return false; }
    public void onOptionsMenuClosed(Menu menu) {}
    public void openOptionsMenu() { if (window.hasFeature(Window.FEATURE_OPTIONS_PANEL)) window.openPanel(Window.FEATURE_OPTIONS_PANEL, null); }
    public void closeOptionsMenu() { if (window.hasFeature(Window.FEATURE_OPTIONS_PANEL)) window.closePanel(Window.FEATURE_OPTIONS_PANEL); }
    public void invalidateOptionsMenu() { if (window.hasFeature(Window.FEATURE_OPTIONS_PANEL)) window.invalidatePanelMenu(Window.FEATURE_OPTIONS_PANEL); }
    public void onCreateContextMenu(ContextMenu menu, View view, ContextMenu.ContextMenuInfo info) {}
    public void registerForContextMenu(View view) { view.setOnCreateContextMenuListener(this); }
    public void unregisterForContextMenu(View view) { view.setOnCreateContextMenuListener(null); }
    public void openContextMenu(View view) { view.showContextMenu(); }
    public boolean onContextItemSelected(MenuItem item) { return false; }
    public void onContextMenuClosed(Menu menu) {}
    public boolean onSearchRequested() { return false; }
    public boolean onSearchRequested(SearchEvent event) { return onSearchRequested(); }
    public final SearchEvent getSearchEvent() { return null; }
    public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) { return bar == null ? null : bar.startActionMode(callback); }
    public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) { return type == ActionMode.TYPE_PRIMARY ? onWindowStartingActionMode(callback) : null; }
    public void onActionModeStarted(ActionMode mode) {}
    public void onActionModeFinished(ActionMode mode) {}
    public void takeKeyEvents(boolean on) { window.takeKeyEvents(on); }
    public final boolean requestWindowFeature(int feature) { return window.requestFeature(feature); }
    public final void setFeatureDrawableResource(int feature, int id) { window.setFeatureDrawableResource(feature, id); }
    public final void setFeatureDrawableUri(int feature, Uri uri) { window.setFeatureDrawableUri(feature, uri); }
    public final void setFeatureDrawable(int feature, Drawable drawable) { window.setFeatureDrawable(feature, drawable); }
    public final void setFeatureDrawableAlpha(int feature, int alpha) { window.setFeatureDrawableAlpha(feature, alpha); }
    public LayoutInflater getLayoutInflater() { return window.getLayoutInflater(); }
    public android.window.OnBackInvokedDispatcher getOnBackInvokedDispatcher() { return window.getOnBackInvokedDispatcher(); }

    // ---- How it ends

    public void setCancelable(boolean on) { cancelable = on; }

    public void setCanceledOnTouchOutside(boolean on) {
        if (on) cancelable = true;
        window.setCloseOnTouchOutside(on);
    }

    public void cancel() {
        if (!canceled && cancel != null) {
            canceled = true;
            Message.obtain(cancel).sendToTarget();
        }
        dismiss();
    }

    public void setOnCancelListener(OnCancelListener listener) { cancel = listener == null ? null : listeners.obtainMessage(CANCEL, listener); }
    public void setCancelMessage(Message message) { cancel = message; }
    public void setOnDismissListener(OnDismissListener listener) { dismiss = listener == null ? null : listeners.obtainMessage(DISMISS, listener); }
    public void setDismissMessage(Message message) { dismiss = message; }
    public void setOnShowListener(OnShowListener listener) { show = listener == null ? null : listeners.obtainMessage(SHOW, listener); }
    public void setOnKeyListener(OnKeyListener listener) { keys = listener; }
    public final void setVolumeControlStream(int stream) { window.setVolumeControlStream(stream); }
    public final int getVolumeControlStream() { return window.getVolumeControlStream(); }
}
