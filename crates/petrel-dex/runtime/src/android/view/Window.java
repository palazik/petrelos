// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import java.util.List;

public abstract class Window {
    public static final int FEATURE_OPTIONS_PANEL = 0, FEATURE_NO_TITLE = 1, FEATURE_PROGRESS = 2, FEATURE_LEFT_ICON = 3,
        FEATURE_RIGHT_ICON = 4, FEATURE_INDETERMINATE_PROGRESS = 5, FEATURE_CONTEXT_MENU = 6, FEATURE_CUSTOM_TITLE = 7,
        FEATURE_ACTION_BAR = 8, FEATURE_ACTION_BAR_OVERLAY = 9, FEATURE_ACTION_MODE_OVERLAY = 10,
        FEATURE_SWIPE_TO_DISMISS = 11, FEATURE_CONTENT_TRANSITIONS = 12, FEATURE_ACTIVITY_TRANSITIONS = 13, FEATURE_MAX = 13,
        PROGRESS_VISIBILITY_ON = -1, PROGRESS_VISIBILITY_OFF = -2, PROGRESS_INDETERMINATE_ON = -3,
        PROGRESS_INDETERMINATE_OFF = -4, PROGRESS_START = 0, PROGRESS_END = 10000, PROGRESS_SECONDARY_START = 20000,
        PROGRESS_SECONDARY_END = 30000, ID_ANDROID_CONTENT = 16908290, DECOR_CAPTION_SHADE_AUTO = 0,
        DECOR_CAPTION_SHADE_LIGHT = 1, DECOR_CAPTION_SHADE_DARK = 2;
    public static final String STATUS_BAR_BACKGROUND_TRANSITION_NAME = "android:status:background",
        NAVIGATION_BAR_BACKGROUND_TRANSITION_NAME = "android:navigation:background";
    protected static final int DEFAULT_FEATURES = 1 << FEATURE_OPTIONS_PANEL | 1 << FEATURE_CONTEXT_MENU;

    public interface OnFrameMetricsAvailableListener { void onFrameMetricsAvailable(Window window, FrameMetrics metrics, int dropped); }
    public interface OnRestrictedCaptionAreaChangedListener { void onRestrictedCaptionAreaChanged(android.graphics.Rect area); }

    public interface Callback {
        boolean dispatchKeyEvent(KeyEvent event);
        boolean dispatchKeyShortcutEvent(KeyEvent event);
        boolean dispatchTouchEvent(MotionEvent event);
        boolean dispatchTrackballEvent(MotionEvent event);
        boolean dispatchGenericMotionEvent(MotionEvent event);
        boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event);
        View onCreatePanelView(int feature);
        boolean onCreatePanelMenu(int feature, Menu menu);
        boolean onPreparePanel(int feature, View view, Menu menu);
        boolean onMenuOpened(int feature, Menu menu);
        boolean onMenuItemSelected(int feature, MenuItem item);
        void onWindowAttributesChanged(WindowManager.LayoutParams params);
        void onContentChanged();
        void onWindowFocusChanged(boolean has);
        void onAttachedToWindow();
        void onDetachedFromWindow();
        void onPanelClosed(int feature, Menu menu);
        boolean onSearchRequested();
        boolean onSearchRequested(SearchEvent event);
        ActionMode onWindowStartingActionMode(ActionMode.Callback callback);
        ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type);
        void onActionModeStarted(ActionMode mode);
        void onActionModeFinished(ActionMode mode);
        default void onProvideKeyboardShortcuts(List<KeyboardShortcutGroup> data, Menu menu, int device) {}
        default void onPointerCaptureChanged(boolean has) {}
    }

    private final Context context;
    private final WindowManager.LayoutParams params = new WindowManager.LayoutParams();
    private TypedArray style;
    private Callback callback;
    private WindowManager manager;
    private Window container;
    private int features = DEFAULT_FEATURES;
    private boolean active, closed, touchOutside, touchOutsideSet;
    int forced;

    public Window(Context context) { this.context = context; }

    public final Context getContext() { return context; }

    public final TypedArray getWindowStyle() {
        if (style == null) style = context.obtainStyledAttributes(petrel.PhoneWindow.LOOK);
        return style;
    }

    public void setContainer(Window container) { this.container = container; }
    public final Window getContainer() { return container; }
    public final boolean hasChildren() { return false; }
    public final void destroy() { closed = true; }
    public final boolean isDestroyed() { return closed; }
    public void setWindowManager(WindowManager manager, android.os.IBinder token, String name) { setWindowManager(manager, token, name, false); }
    public void setWindowManager(WindowManager manager, android.os.IBinder token, String name, boolean accelerated) { this.manager = manager; }
    public WindowManager getWindowManager() { return manager != null ? manager : petrel.Screen.manager(context); }
    public void setCallback(Callback callback) { this.callback = callback; }
    public final Callback getCallback() { return callback; }
    public final void addOnFrameMetricsAvailableListener(OnFrameMetricsAvailableListener one, android.os.Handler handler) {}
    public final void removeOnFrameMetricsAvailableListener(OnFrameMetricsAvailableListener one) {}
    public final void setRestrictedCaptionAreaListener(OnRestrictedCaptionAreaChangedListener one) {}
    public abstract void takeSurface(SurfaceHolder.Callback2 callback);
    public abstract void takeInputQueue(InputQueue.Callback callback);

    public void setLayout(int width, int height) {
        params.width = width;
        params.height = height;
        dispatchWindowAttributesChanged(params);
    }

    public void setGravity(int gravity) {
        params.gravity = gravity;
        dispatchWindowAttributesChanged(params);
    }

    public void setType(int type) { params.type = type; dispatchWindowAttributesChanged(params); }
    public void setFormat(int format) { if (format != 0) params.format = format; dispatchWindowAttributesChanged(params); }
    public void setWindowAnimations(int id) { params.windowAnimations = id; dispatchWindowAttributesChanged(params); }
    public void setSoftInputMode(int mode) { params.softInputMode = mode; dispatchWindowAttributesChanged(params); }
    public void addFlags(int flags) { setFlags(flags, flags); }
    public void clearFlags(int flags) { setFlags(0, flags); }

    public void setFlags(int flags, int mask) {
        params.flags = params.flags & ~mask | flags & mask;
        forced |= mask;
        dispatchWindowAttributesChanged(params);
    }

    public void addSystemFlags(int flags) {}
    public void setColorMode(int mode) {}
    public int getColorMode() { return 0; }
    public boolean isWideColorGamut() { return false; }
    public void setSustainedPerformanceMode(boolean on) {}
    public void setPreferMinimalPostProcessing(boolean on) {}
    public void setHideOverlayWindows(boolean on) {}
    public void setDimAmount(float amount) { params.dimAmount = amount; dispatchWindowAttributesChanged(params); }

    public void setAttributes(WindowManager.LayoutParams from) {
        params.copyFrom(from);
        dispatchWindowAttributesChanged(params);
    }

    public final WindowManager.LayoutParams getAttributes() { return params; }
    protected void dispatchWindowAttributesChanged(WindowManager.LayoutParams params) { if (callback != null) callback.onWindowAttributesChanged(params); }
    protected final int getForcedWindowFlags() { return forced; }
    protected final boolean hasSoftInputMode() { return params.softInputMode != 0; }
    public void setCloseOnTouchOutside(boolean on) { touchOutside = on; touchOutsideSet = true; }
    public void setCloseOnTouchOutsideIfNotSet(boolean on) { if (!touchOutsideSet) setCloseOnTouchOutside(on); }

    /** Whether a touch is next to the window, and closes it. */
    public boolean shouldCloseOnTouch(Context context, MotionEvent event) {
        if (!touchOutside || peekDecorView() == null) return false;
        View decor = peekDecorView();
        boolean outside = event.getX() < 0 || event.getY() < 0 || event.getX() > decor.getWidth() || event.getY() > decor.getHeight();
        return event.getAction() == MotionEvent.ACTION_DOWN && outside || event.getAction() == MotionEvent.ACTION_OUTSIDE;
    }

    public boolean requestFeature(int feature) {
        features |= 1 << feature;
        return true;
    }

    protected void removeFeature(int feature) { features &= ~(1 << feature); }
    public boolean hasFeature(int feature) { return (features & 1 << feature) != 0; }
    protected final int getFeatures() { return features; }
    protected final int getLocalFeatures() { return features; }
    public static int getDefaultFeatures(Context context) { return DEFAULT_FEATURES; }
    public final void makeActive() { active = true; onActive(); }
    public final boolean isActive() { return active; }
    protected abstract void onActive();
    public <T extends View> T findViewById(int id) { return getDecorView().findViewById(id); }

    public final <T extends View> T requireViewById(int id) {
        T view = findViewById(id);
        if (view == null) throw new IllegalArgumentException("ID does not reference a View inside this Window");
        return view;
    }

    public abstract void setContentView(int layout);
    public abstract void setContentView(View view);
    public abstract void setContentView(View view, ViewGroup.LayoutParams params);
    public abstract void addContentView(View view, ViewGroup.LayoutParams params);
    public void clearContentView() {}
    public abstract View getCurrentFocus();
    public abstract LayoutInflater getLayoutInflater();
    public abstract void setTitle(CharSequence title);
    public abstract void setTitleColor(int color);
    public abstract void openPanel(int feature, KeyEvent event);
    public abstract void closePanel(int feature);
    public abstract void togglePanel(int feature, KeyEvent event);
    public abstract void invalidatePanelMenu(int feature);
    public abstract boolean performPanelShortcut(int feature, int code, KeyEvent event, int flags);
    public abstract boolean performPanelIdentifierAction(int feature, int id, int flags);
    public abstract void closeAllPanels();
    public abstract boolean performContextMenuIdentifierAction(int id, int flags);
    public abstract void onConfigurationChanged(Configuration now);
    public void setElevation(float elevation) {}
    public void setClipToOutline(boolean on) {}
    public void setBackgroundDrawableResource(int id) { setBackgroundDrawable(context.getDrawable(id)); }
    public abstract void setBackgroundDrawable(Drawable drawable);
    public void setBackgroundBlurRadius(int radius) {}
    public abstract void setFeatureDrawableResource(int feature, int id);
    public abstract void setFeatureDrawableUri(int feature, Uri uri);
    public abstract void setFeatureDrawable(int feature, Drawable drawable);
    public abstract void setFeatureDrawableAlpha(int feature, int alpha);
    public abstract void setFeatureInt(int feature, int value);
    public abstract void takeKeyEvents(boolean on);
    public abstract boolean superDispatchKeyEvent(KeyEvent event);
    public abstract boolean superDispatchKeyShortcutEvent(KeyEvent event);
    public abstract boolean superDispatchTouchEvent(MotionEvent event);
    public abstract boolean superDispatchTrackballEvent(MotionEvent event);
    public abstract boolean superDispatchGenericMotionEvent(MotionEvent event);
    public abstract View getDecorView();
    public abstract View peekDecorView();
    public abstract Bundle saveHierarchyState();
    public abstract void restoreHierarchyState(Bundle state);
    public abstract void setChildDrawable(int feature, Drawable drawable);
    public abstract void setChildInt(int feature, int value);
    public abstract boolean isShortcutKey(int code, KeyEvent event);
    public abstract void setVolumeControlStream(int stream);
    public abstract int getVolumeControlStream();
    public void setMediaController(android.media.session.MediaController controller) {}
    public android.media.session.MediaController getMediaController() { return null; }
    public void setUiOptions(int options) {}
    public void setUiOptions(int options, int mask) {}
    public void setIcon(int id) {}
    public void setDefaultIcon(int id) {}
    public void setLogo(int id) {}
    public void setDefaultLogo(int id) {}
    public void setLocalFocus(boolean has, boolean touch) {}
    public void injectInputEvent(InputEvent event) {}
    public android.transition.TransitionManager getTransitionManager() { return null; }
    public void setTransitionManager(android.transition.TransitionManager manager) {}
    public android.transition.Scene getContentScene() { return null; }
    public void setEnterTransition(android.transition.Transition one) {}
    public void setReturnTransition(android.transition.Transition one) {}
    public void setExitTransition(android.transition.Transition one) {}
    public void setReenterTransition(android.transition.Transition one) {}
    public void setSharedElementEnterTransition(android.transition.Transition one) {}
    public void setSharedElementReturnTransition(android.transition.Transition one) {}
    public void setSharedElementExitTransition(android.transition.Transition one) {}
    public void setSharedElementReenterTransition(android.transition.Transition one) {}
    public android.transition.Transition getEnterTransition() { return null; }
    public android.transition.Transition getReturnTransition() { return null; }
    public android.transition.Transition getExitTransition() { return null; }
    public android.transition.Transition getReenterTransition() { return null; }
    public android.transition.Transition getSharedElementEnterTransition() { return null; }
    public android.transition.Transition getSharedElementReturnTransition() { return null; }
    public android.transition.Transition getSharedElementExitTransition() { return null; }
    public android.transition.Transition getSharedElementReenterTransition() { return null; }
    public void setAllowEnterTransitionOverlap(boolean on) {}
    public boolean getAllowEnterTransitionOverlap() { return true; }
    public void setAllowReturnTransitionOverlap(boolean on) {}
    public boolean getAllowReturnTransitionOverlap() { return true; }
    public long getTransitionBackgroundFadeDuration() { return 0; }
    public void setTransitionBackgroundFadeDuration(long time) {}
    public boolean getSharedElementsUseOverlay() { return true; }
    public void setSharedElementsUseOverlay(boolean on) {}
    public abstract int getStatusBarColor();
    public abstract void setStatusBarColor(int color);
    public abstract int getNavigationBarColor();
    public abstract void setNavigationBarColor(int color);
    public void setNavigationBarDividerColor(int color) {}
    public int getNavigationBarDividerColor() { return 0; }
    public void setStatusBarContrastEnforced(boolean on) {}
    public boolean isStatusBarContrastEnforced() { return false; }
    public void setNavigationBarContrastEnforced(boolean on) {}
    public boolean isNavigationBarContrastEnforced() { return false; }
    public void setDecorFitsSystemWindows(boolean on) {}
    public void setSystemGestureExclusionRects(List<android.graphics.Rect> areas) {}
    public List<android.graphics.Rect> getSystemGestureExclusionRects() { return java.util.Collections.emptyList(); }
    public void requestScrollCapture() {}
    public WindowInsetsController getInsetsController() { return null; }
    public abstract void setDecorCaptionShade(int shade);
    public abstract void setResizingCaptionDrawable(Drawable drawable);
    public android.window.OnBackInvokedDispatcher getOnBackInvokedDispatcher() { return null; }
}
