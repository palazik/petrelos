// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.ComponentCallbacks2;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.media.session.MediaController;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.os.UserHandle;
import android.transition.Scene;
import android.transition.TransitionManager;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.ActionMode;
import android.view.ContextMenu;
import android.view.ContextThemeWrapper;
import android.view.DragAndDropPermissions;
import android.view.DragEvent;
import android.view.KeyEvent;
import android.view.KeyboardShortcutGroup;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toolbar;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import petrel.Activities;

public class Activity extends ContextThemeWrapper implements LayoutInflater.Factory2, Window.Callback, KeyEvent.Callback, View.OnCreateContextMenuListener, ComponentCallbacks2 {
    public static final int RESULT_CANCELED = 0, RESULT_OK = -1, RESULT_FIRST_USER = 1, DEFAULT_KEYS_DISABLE = 0, DEFAULT_KEYS_DIALER = 1, DEFAULT_KEYS_SHORTCUT = 2,
        DEFAULT_KEYS_SEARCH_LOCAL = 3, DEFAULT_KEYS_SEARCH_GLOBAL = 4, OVERRIDE_TRANSITION_OPEN = 0, OVERRIDE_TRANSITION_CLOSE = 1,
        FULLSCREEN_MODE_REQUEST_EXIT = 0, FULLSCREEN_MODE_REQUEST_ENTER = 1;
    protected static final int[] FOCUSED_STATE_SET = {android.R.attr.state_focused};
    private static final String WINDOW = "android:viewHierarchyState", FRAGMENTS = "android:fragments", DIALOGS = "android:savedDialogs";

    public interface ScreenCaptureCallback {
        void onScreenCaptured();
    }

    /** What is kept while an activity is made anew. */
    static final class Kept {
        Object own;
        Object fragments;
        Loaders loaders;
    }

    private final class Managed {
        Dialog dialog;
        Bundle arguments;
    }

    private Application application;
    private Activity parent;
    String insideId;
    private Intent intent;
    private ActivityInfo info;
    private ComponentName component;
    private Window window;
    private View decor;
    private boolean shown, called, finishing, destroyed, changing, resumed, stopped = true, titleReady, fromTouchOutside;
    private CharSequence title;
    private int titleColor, code = RESULT_CANCELED, orientation;
    private Intent data;
    private ActionBar bar;
    private MenuInflater menus;
    private final Fragments fragments = new Fragments(this);
    private Loaders loaders;
    private Kept kept;
    private SparseArray<Managed> managed;
    private final ArrayList<Dialog> dialogs = new ArrayList<>();
    private final ArrayList<Application.ActivityLifecycleCallbacks> callbacks = new ArrayList<>();
    private Handler handler;
    private boolean asking;

    // ---- What petrel.Activities does with it

    public void petrelAttach(Context base, Application application, Intent intent, ActivityInfo info, ComponentName component, Object kept) {
        attachBaseContext(base);
        this.application = application;
        this.intent = intent;
        this.info = info;
        this.component = component;
        this.kept = (Kept) kept;
        orientation = info.screenOrientation;
        handler = new Handler(Looper.getMainLooper());
        window = new petrel.PhoneWindow(this);
        window.setCallback(this);
        window.getLayoutInflater().setPrivateFactory(this);
        if (info.softInputMode != 0) window.setSoftInputMode(info.softInputMode);
        window.setWindowManager(petrel.Screen.manager(this), null, component.flattenToString());
        window.getAttributes().setTitle(component.flattenToString());
        title = info.loadLabel(getPackageManager());
        loaders = this.kept == null || this.kept.loaders == null ? new Loaders() : this.kept.loaders;
        fragments.attach(this.kept == null ? null : this.kept.fragments);
    }

    /** Before it is attached: it lives in a part of another one. */
    public void petrelInside(Activity parent, String id) {
        this.parent = parent;
        insideId = id;
    }

    private interface Step {
        void run();
    }

    /** Runs a hook that has to call what it overrides. */
    private void must(String name, Step step) {
        called = false;
        step.run();
        if (!called) throw new SuperNotCalledException("Activity " + component.toShortString() + " did not call through to super." + name + "()");
    }

    private void tell(Consumer<Application.ActivityLifecycleCallbacks> call) {
        application.tell(call);
        if (!callbacks.isEmpty()) for (Application.ActivityLifecycleCallbacks one : new ArrayList<>(callbacks)) call.accept(one);
    }

    public void petrelCreate(Bundle saved) {
        tell(one -> one.onActivityPreCreated(this, saved));
        if (saved != null) saved.setClassLoader(getClassLoader());
        must("onCreate", () -> onCreate(saved, null));
        fragments.activityCreated();
        tell(one -> one.onActivityPostCreated(this, saved));
    }

    public void petrelStart(boolean again) {
        stopped = false;
        tell(one -> one.onActivityPreStarted(this));
        fragments.noteStateNotSaved();
        fragments.executePendingTransactions();
        if (again) must("onRestart", this::onRestart);
        must("onStart", this::onStart);
        loaders.start();
        fragments.start();
        if (shown) decor.setVisibility(View.VISIBLE);
        tell(one -> one.onActivityPostStarted(this));
    }

    /** Right after the first onStart. */
    public void petrelStarted(Bundle saved) {
        if (saved != null) {
            onRestoreInstanceState(saved, null);
            restoreDialogs(saved);
        }
        must("onPostCreate", () -> onPostCreate(saved, null));
    }

    public void petrelResume() {
        tell(one -> one.onActivityPreResumed(this));
        fragments.executePendingTransactions();
        resumed = true;
        must("onResume", this::onResume);
        fragments.resume();
        fragments.executePendingTransactions();
        must("onPostResume", this::onPostResume);
        tell(one -> one.onActivityPostResumed(this));
    }

    /** Puts its window on the screen. */
    public void petrelShow() {
        if (window.peekDecorView() == null && decor == null) window.getDecorView();
        decor = window.getDecorView();
        if (!shown) {
            shown = true;
            WindowManager.LayoutParams look = window.getAttributes();
            look.type = WindowManager.LayoutParams.TYPE_BASE_APPLICATION;
            getWindowManager().addView(decor, look);
        }
        decor.setVisibility(View.VISIBLE);
        if (bar != null) bar.setShowHideAnimationEnabled(true);
    }

    public void petrelToFront() {
        if (!shown) return;
        getWindowManager().removeView(decor);
        getWindowManager().addView(decor, window.getAttributes());
    }

    public void petrelLeaves() {
        onUserInteraction();
        onUserLeaveHint();
    }

    public void petrelPause() {
        tell(one -> one.onActivityPrePaused(this));
        fragments.pause();
        must("onPause", this::onPause);
        resumed = false;
        tell(one -> one.onActivityPostPaused(this));
    }

    public void petrelSave(Bundle out) {
        tell(one -> one.onActivityPreSaveInstanceState(this, out));
        onSaveInstanceState(out, null);
        saveDialogs(out);
        tell(one -> one.onActivityPostSaveInstanceState(this, out));
    }

    public void petrelStop() {
        tell(one -> one.onActivityPreStopped(this));
        loaders.stop(changing);
        window.closeAllPanels();
        fragments.stop();
        must("onStop", this::onStop);
        stopped = true;
        if (shown) decor.setVisibility(View.INVISIBLE);
        tell(one -> one.onActivityPostStopped(this));
    }

    public void petrelChanging() { changing = true; }

    public Object petrelKeep() {
        Kept out = new Kept();
        out.own = onRetainNonConfigurationInstance();
        out.fragments = fragments.keep();
        out.loaders = loaders;
        return out;
    }

    public void petrelDestroy() {
        destroyed = true;
        tell(one -> one.onActivityPreDestroyed(this));
        fragments.destroy();
        must("onDestroy", this::onDestroy);
        if (!changing) loaders.destroy();
        for (Dialog one : new ArrayList<>(dialogs)) one.petrelLost();
        window.destroy();
        if (shown) getWindowManager().removeView(decor);
        shown = false;
        tell(one -> one.onActivityPostDestroyed(this));
    }

    public void petrelIntent(Intent intent) {
        fragments.noteStateNotSaved();
        onNewIntent(intent);
    }

    public void petrelResult(String who, int request, int code, Intent data) {
        fragments.noteStateNotSaved();
        if (who == null) {
            onActivityResult(request, code, data);
            return;
        }
        if (who.startsWith(LocalActivityManager.WHO) && this instanceof ActivityGroup) {
            Activity child = ((ActivityGroup) this).getLocalActivityManager().getActivity(who.substring(LocalActivityManager.WHO.length()));
            if (child != null) child.petrelResult(null, request, code, data);
            return;
        }
        Fragment one = fragments.findFragmentByWho(who);
        if (one != null) one.onActivityResult(request, code, data);
    }

    public void petrelFinishing() { finishing = true; }
    public int petrelCode() { return code; }
    public Intent petrelData() { return data; }
    void petrelDialog(Dialog dialog, boolean on) { if (on) dialogs.add(dialog); else dialogs.remove(dialog); }

    /** The activity that a context belongs to, or null. */
    static Activity petrelOf(Context context) {
        for (Context one = context; one != null; one = one instanceof android.content.ContextWrapper ? ((android.content.ContextWrapper) one).getBaseContext() : null) {
            if (one instanceof Activity) return (Activity) one;
        }
        return null;
    }

    Loaders petrelLoaders() { return loaders; }
    Handler petrelHandler() { return handler; }

    // ---- How it lives

    protected void attachBaseContext(Context base) { super.attachBaseContext(base); }

    protected void onCreate(Bundle saved) {
        called = true;
        if (saved != null) fragments.restore(saved.getParcelable(FRAGMENTS));
        tell(one -> one.onActivityCreated(this, saved));
        fragments.create();
    }

    public void onCreate(Bundle saved, PersistableBundle lasting) { onCreate(saved); }

    protected void onPostCreate(Bundle saved) {
        called = true;
        titleReady = true;
        onTitleChanged(title, titleColor);
    }

    public void onPostCreate(Bundle saved, PersistableBundle lasting) { onPostCreate(saved); }

    protected void onStart() {
        called = true;
        tell(one -> one.onActivityStarted(this));
    }

    protected void onRestart() { called = true; }

    protected void onResume() {
        called = true;
        tell(one -> one.onActivityResumed(this));
    }

    protected void onPostResume() { called = true; }
    public void onTopResumedActivityChanged(boolean top) {}
    public void onStateNotSaved() {}

    protected void onPause() {
        called = true;
        tell(one -> one.onActivityPaused(this));
    }

    protected void onStop() {
        called = true;
        if (bar != null) bar.setShowHideAnimationEnabled(false);
        tell(one -> one.onActivityStopped(this));
    }

    protected void onDestroy() {
        called = true;
        if (managed != null) {
            for (int i = 0; i < managed.size(); i++) if (managed.valueAt(i).dialog != null && managed.valueAt(i).dialog.isShowing()) managed.valueAt(i).dialog.dismiss();
            managed = null;
        }
        tell(one -> one.onActivityDestroyed(this));
    }

    protected void onNewIntent(Intent intent) {}
    protected void onUserLeaveHint() {}
    public void onUserInteraction() {}
    protected void onActivityResult(int request, int code, Intent data) {}
    public void onActivityReenter(int code, Intent data) {}

    protected void onSaveInstanceState(Bundle out) {
        out.putBundle(WINDOW, window.saveHierarchyState());
        android.os.Parcelable state = fragments.save();
        if (state != null) out.putParcelable(FRAGMENTS, state);
        tell(one -> one.onActivitySaveInstanceState(this, out));
    }

    public void onSaveInstanceState(Bundle out, PersistableBundle lasting) { onSaveInstanceState(out); }

    protected void onRestoreInstanceState(Bundle saved) {
        Bundle state = saved.getBundle(WINDOW);
        if (state != null) window.restoreHierarchyState(state);
    }

    public void onRestoreInstanceState(Bundle saved, PersistableBundle lasting) { if (saved != null) onRestoreInstanceState(saved); }
    public Object onRetainNonConfigurationInstance() { return null; }
    public Object getLastNonConfigurationInstance() { return kept == null ? null : kept.own; }

    public void onConfigurationChanged(Configuration now) {
        called = true;
        fragments.configurationChanged(now);
        if (window != null) window.onConfigurationChanged(now);
        if (bar != null) bar.onConfigurationChanged(now);
    }

    public void onLowMemory() { fragments.lowMemory(); }
    public void onTrimMemory(int level) { fragments.trimMemory(level); }
    public void onMultiWindowModeChanged(boolean on, Configuration now) { onMultiWindowModeChanged(on); }
    public void onMultiWindowModeChanged(boolean on) {}
    public boolean isInMultiWindowMode() { return false; }
    public void onPictureInPictureModeChanged(boolean on, Configuration now) { onPictureInPictureModeChanged(on); }
    public void onPictureInPictureModeChanged(boolean on) {}
    public boolean onPictureInPictureRequested() { return false; }
    public boolean isInPictureInPictureMode() { return false; }
    public void enterPictureInPictureMode() {}
    public int getMaxNumPictureInPictureActions() { return 0; }
    public int getChangingConfigurations() { return 0; }
    public boolean isChangingConfigurations() { return changing; }
    public boolean isFinishing() { return finishing; }
    public boolean isDestroyed() { return destroyed; }
    public void recreate() {
        if (Looper.myLooper() != Looper.getMainLooper()) throw new IllegalStateException("Must be called from main thread");
        Activities.recreate(this);
    }

    public void registerActivityLifecycleCallbacks(Application.ActivityLifecycleCallbacks callback) { callbacks.add(callback); }
    public void unregisterActivityLifecycleCallbacks(Application.ActivityLifecycleCallbacks callback) { callbacks.remove(callback); }
    public void registerComponentCallbacks(android.content.ComponentCallbacks callback) { application.registerComponentCallbacks(callback); }
    public void unregisterComponentCallbacks(android.content.ComponentCallbacks callback) { application.unregisterComponentCallbacks(callback); }

    // ---- What it is

    public Intent getIntent() { return intent; }
    public void setIntent(Intent intent) { this.intent = intent; }
    public final Application getApplication() { return application; }
    public final boolean isChild() { return parent != null; }
    public final Activity getParent() { return parent; }
    public ComponentName getComponentName() { return component; }
    public String getLocalClassName() {
        String pack = getPackageName(), name = component.getClassName();
        return name.startsWith(pack + ".") ? name.substring(pack.length() + 1) : name;
    }

    public SharedPreferences getPreferences(int mode) { return getSharedPreferences(getLocalClassName(), mode); }
    public int getTaskId() { return 1; }
    public boolean isTaskRoot() { return Activities.isRoot(this); }
    public boolean moveTaskToBack(boolean nonRoot) { return (nonRoot || isTaskRoot()) && Activities.toBack(); }
    public ComponentName getCallingActivity() { return Activities.caller(this); }
    public String getCallingPackage() { return getCallingActivity() == null ? null : getCallingActivity().getPackageName(); }
    public String getLaunchedFromPackage() { return null; }
    public int getLaunchedFromUid() { return -1; }

    public Uri getReferrer() {
        Uri own = intent.getParcelableExtra(Intent.EXTRA_REFERRER);
        if (own != null) return own;
        String name = intent.getStringExtra("android.intent.extra.REFERRER_NAME");
        return name == null ? null : Uri.parse(name);
    }

    public Uri onProvideReferrer() { return null; }
    public void onProvideAssistData(Bundle data) {}
    public boolean showAssist(Bundle arguments) { return false; }
    public CharSequence onCreateDescription() { return null; }
    public boolean onCreateThumbnail(Bitmap out, Canvas canvas) { return false; }
    public final void runOnUiThread(Runnable action) { if (Looper.myLooper() == Looper.getMainLooper()) action.run(); else handler.post(action); }
    public void reportFullyDrawn() {}
    public void setTaskDescription(ActivityManager.TaskDescription description) {}
    public void setRequestedOrientation(int orientation) {
        this.orientation = orientation;
        Activities.turned(this, orientation);
    }

    /** One that is made again still wants what the one before it wanted. */
    public void petrelWay(int orientation) { this.orientation = orientation; }

    public void petrelTurned(Configuration now) {
        called = false;
        onConfigurationChanged(now);
        if (!called) throw new SuperNotCalledException("Activity " + component.toShortString() + " did not call through to super.onConfigurationChanged()");
        if (window != null && window.peekDecorView() != null) window.peekDecorView().dispatchConfigurationChanged(now);
    }

    /** Whether it has something to show that was made for the way the screen was. */
    public boolean petrelFilled() { return window != null && window.peekDecorView() != null; }
    public int getRequestedOrientation() { return orientation; }
    public void setImmersive(boolean on) {}
    public boolean isImmersive() { return false; }
    public void startLockTask() {}
    public void stopLockTask() {}
    public void showLockTaskEscapeMessage() {}
    public void setShowWhenLocked(boolean on) {}
    public void setInheritShowWhenLocked(boolean on) {}
    public void setTurnScreenOn(boolean on) {}
    public void setRecentsScreenshotEnabled(boolean on) {}
    public void setVrModeEnabled(boolean on, ComponentName name) throws PackageManager.NameNotFoundException { throw new PackageManager.NameNotFoundException(name.toString()); }
    public boolean setTranslucent(boolean on) { return false; }
    public boolean isVoiceInteraction() { return false; }
    public boolean isVoiceInteractionRoot() { return false; }
    public VoiceInteractor getVoiceInteractor() { return null; }
    public boolean isLocalVoiceInteractionSupported() { return false; }
    public void startLocalVoiceInteraction(Bundle options) {}
    public void stopLocalVoiceInteraction() {}
    public void onLocalVoiceInteractionStarted() {}
    public void onLocalVoiceInteractionStopped() {}
    public boolean requestVisibleBehind(boolean on) { return false; }
    public void onVisibleBehindCanceled() {}
    public void onBackgroundVisibleBehindChanged(boolean on) {}
    public boolean isActivityTransitionRunning() { return false; }
    public boolean isBackgroundVisibleBehind() { return false; }
    public boolean isLaunchedFromBubble() { return false; }
    public void registerScreenCaptureCallback(java.util.concurrent.Executor executor, ScreenCaptureCallback callback) {}
    public void unregisterScreenCaptureCallback(ScreenCaptureCallback callback) {}
    public final void setVolumeControlStream(int stream) { window.setVolumeControlStream(stream); }
    public final int getVolumeControlStream() { return window.getVolumeControlStream(); }
    public final void setMediaController(MediaController controller) { window.setMediaController(controller); }
    public final MediaController getMediaController() { return window.getMediaController(); }

    public void dump(String prefix, FileDescriptor file, PrintWriter out, String[] args) {
        out.println(prefix + "Local Activity " + Integer.toHexString(System.identityHashCode(this)) + " State: mResumed=" + resumed + " mStopped=" + stopped + " mFinished=" + finishing);
        fragments.dump(prefix + "  ", file, out, args);
        loaders.dump(prefix + "  ", file, out, args);
    }

    public Object getSystemService(String name) {
        if (getBaseContext() == null) throw new IllegalStateException("System services not available to Activities before onCreate()");
        return WINDOW_SERVICE.equals(name) ? getWindowManager() : super.getSystemService(name);
    }

    // ---- Its window

    public Window getWindow() { return window; }
    public WindowManager getWindowManager() { return window == null ? null : window.getWindowManager(); }
    public View getCurrentFocus() { return window == null ? null : window.getCurrentFocus(); }
    public <T extends View> T findViewById(int id) { return window.findViewById(id); }

    public final <T extends View> T requireViewById(int id) {
        T out = findViewById(id);
        if (out == null) throw new IllegalArgumentException("ID does not reference a View inside this Activity");
        return out;
    }

    public void setContentView(int layout) {
        window.setContentView(layout);
        makeBar();
    }

    public void setContentView(View view) {
        window.setContentView(view);
        makeBar();
    }

    public void setContentView(View view, ViewGroup.LayoutParams params) {
        window.setContentView(view, params);
        makeBar();
    }

    public void addContentView(View view, ViewGroup.LayoutParams params) {
        window.addContentView(view, params);
        makeBar();
    }

    private void makeBar() {
        window.getDecorView();
        if (bar != null) return;
        Toolbar own = ((petrel.PhoneWindow) window).petrelBar();
        if (own == null) return;
        bar = new petrel.ToolbarActionBar(own, this);
        if (info.parentActivityName != null) bar.setDisplayHomeAsUpEnabled(true);
    }

    public ActionBar getActionBar() {
        makeBar();
        return bar;
    }

    public void setActionBar(Toolbar toolbar) {
        if (bar != null && !(bar instanceof petrel.ToolbarActionBar && ((petrel.ToolbarActionBar) bar).petrelGiven()) && ((petrel.PhoneWindow) window).petrelBar() != null) {
            throw new IllegalStateException("This Activity already has an action bar supplied by the window decor. Do not request Window.FEATURE_ACTION_BAR and set "
                + "android:windowActionBar to false in your theme to use a Toolbar instead.");
        }
        menus = null;
        if (bar != null) bar.onDestroy();
        bar = toolbar == null ? null : new petrel.ToolbarActionBar(toolbar, this).petrelGive(title);
        invalidateOptionsMenu();
    }

    public TransitionManager getContentTransitionManager() { return window.getTransitionManager(); }
    public void setContentTransitionManager(TransitionManager manager) { window.setTransitionManager(manager); }
    public Scene getContentScene() { return window.getContentScene(); }
    public void setFinishOnTouchOutside(boolean on) { window.setCloseOnTouchOutside(on); }
    public final boolean requestWindowFeature(int feature) { return window.requestFeature(feature); }
    public final void setFeatureDrawableResource(int feature, int id) { window.setFeatureDrawableResource(feature, id); }
    public final void setFeatureDrawableUri(int feature, Uri uri) { window.setFeatureDrawableUri(feature, uri); }
    public final void setFeatureDrawable(int feature, Drawable drawable) { window.setFeatureDrawable(feature, drawable); }
    public final void setFeatureDrawableAlpha(int feature, int alpha) { window.setFeatureDrawableAlpha(feature, alpha); }
    public LayoutInflater getLayoutInflater() { return window.getLayoutInflater(); }

    public MenuInflater getMenuInflater() {
        if (menus == null) {
            makeBar();
            menus = new MenuInflater(bar != null ? bar.getThemedContext() : this);
        }
        return menus;
    }

    protected void onApplyThemeResource(Resources.Theme theme, int id, boolean first) { super.onApplyThemeResource(theme, id, first); }

    public void setTitle(CharSequence title) {
        this.title = title;
        onTitleChanged(title, titleColor);
    }

    public void setTitle(int id) { setTitle(getText(id)); }

    public void setTitleColor(int color) {
        titleColor = color;
        onTitleChanged(title, color);
    }

    public final CharSequence getTitle() { return title; }
    public final int getTitleColor() { return titleColor; }

    protected void onTitleChanged(CharSequence title, int color) {
        if (!titleReady) return;
        window.setTitle(title);
        if (parent == null) petrel.Host.title(title == null ? "" : title.toString());
        if (color != 0) window.setTitleColor(color);
        if (bar != null) bar.setWindowTitle(title);
    }

    protected void onChildTitleChanged(Activity child, CharSequence title) {}
    public final void setProgressBarVisibility(boolean on) { window.setFeatureInt(Window.FEATURE_PROGRESS, on ? Window.PROGRESS_VISIBILITY_ON : Window.PROGRESS_VISIBILITY_OFF); }
    public final void setProgressBarIndeterminateVisibility(boolean on) { window.setFeatureInt(Window.FEATURE_INDETERMINATE_PROGRESS, on ? Window.PROGRESS_VISIBILITY_ON : Window.PROGRESS_VISIBILITY_OFF); }
    public final void setProgressBarIndeterminate(boolean on) { window.setFeatureInt(Window.FEATURE_PROGRESS, on ? Window.PROGRESS_INDETERMINATE_ON : Window.PROGRESS_INDETERMINATE_OFF); }
    public final void setProgress(int progress) { window.setFeatureInt(Window.FEATURE_PROGRESS, progress); }
    public final void setSecondaryProgress(int progress) { window.setFeatureInt(Window.FEATURE_PROGRESS, progress + Window.PROGRESS_SECONDARY_START); }
    public void onWindowAttributesChanged(WindowManager.LayoutParams params) { if (shown && decor != null && decor.getParent() != null) getWindowManager().updateViewLayout(decor, params); }
    public void onContentChanged() {}
    public void onWindowFocusChanged(boolean has) {}
    public void onAttachedToWindow() {}
    public void onDetachedFromWindow() {}
    public boolean hasWindowFocus() { return window.peekDecorView() != null && window.peekDecorView().hasWindowFocus(); }
    public void onWindowDismissed(boolean finishTask, boolean quiet) { finish(); }

    // ---- Keys and fingers

    public boolean dispatchKeyEvent(KeyEvent event) {
        onUserInteraction();
        if (event.getKeyCode() == KeyEvent.KEYCODE_MENU && bar != null && bar.onMenuKeyEvent(event)) return true;
        if (window.superDispatchKeyEvent(event)) return true;
        View top = window.getDecorView();
        return event.dispatch(this, top.getKeyDispatcherState(), this);
    }

    public boolean dispatchKeyShortcutEvent(KeyEvent event) {
        onUserInteraction();
        return window.superDispatchKeyShortcutEvent(event) || onKeyShortcut(event.getKeyCode(), event);
    }

    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) onUserInteraction();
        return window.superDispatchTouchEvent(event) || onTouchEvent(event);
    }

    public boolean dispatchTrackballEvent(MotionEvent event) {
        onUserInteraction();
        return window.superDispatchTrackballEvent(event) || onTrackballEvent(event);
    }

    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        onUserInteraction();
        return window.superDispatchGenericMotionEvent(event) || onGenericMotionEvent(event);
    }

    public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) {
        event.setClassName(getClass().getName());
        event.setPackageName(getPackageName());
        if (title != null && !title.toString().isEmpty()) event.getText().add(title);
        return true;
    }

    public boolean onKeyDown(int code, KeyEvent event) {
        if (code != KeyEvent.KEYCODE_BACK) return false;
        event.startTracking();
        return true;
    }

    public boolean onKeyLongPress(int code, KeyEvent event) { return false; }

    public boolean onKeyUp(int code, KeyEvent event) {
        if (code != KeyEvent.KEYCODE_BACK || !event.isTracking() || event.isCanceled()) return false;
        onBackPressed();
        return true;
    }

    public boolean onKeyMultiple(int code, int count, KeyEvent event) { return false; }
    public boolean onKeyShortcut(int code, KeyEvent event) { return bar != null && bar.onKeyShortcut(code, event); }
    public final void setDefaultKeyMode(int mode) {}

    public boolean onTouchEvent(MotionEvent event) {
        if (!window.shouldCloseOnTouch(this, event)) return false;
        finish();
        return true;
    }

    public boolean onTrackballEvent(MotionEvent event) { return false; }
    public boolean onGenericMotionEvent(MotionEvent event) { return false; }

    public void onBackPressed() {
        if (bar != null && bar.collapseActionView()) return;
        if (!fragments.isStateSaved() && fragments.popBackStackImmediate()) return;
        finishAfterTransition();
    }

    public boolean onSearchRequested() { return false; }
    public boolean onSearchRequested(SearchEvent event) { return onSearchRequested(); }
    public final SearchEvent getSearchEvent() { return null; }
    public void startSearch(String query, boolean select, Bundle data, boolean global) {}
    public void triggerSearch(String query, Bundle data) {}
    public void takeKeyEvents(boolean on) { window.takeKeyEvents(on); }
    public void onPointerCaptureChanged(boolean has) {}
    public DragAndDropPermissions requestDragAndDropPermissions(DragEvent event) { return null; }
    public void onProvideKeyboardShortcuts(List<KeyboardShortcutGroup> data, Menu menu, int device) {}
    public final void requestShowKeyboardShortcuts() {}
    public final void dismissKeyboardShortcutsHelper() {}
    public android.window.OnBackInvokedDispatcher getOnBackInvokedDispatcher() { return window.getOnBackInvokedDispatcher(); }

    // ---- Menus

    public View onCreatePanelView(int feature) { return null; }

    public boolean onCreatePanelMenu(int feature, Menu menu) {
        if (feature != Window.FEATURE_OPTIONS_PANEL) return false;
        boolean show = onCreateOptionsMenu(menu);
        return show | fragments.createMenu(menu, getMenuInflater());
    }

    public boolean onPreparePanel(int feature, View view, Menu menu) {
        if (feature != Window.FEATURE_OPTIONS_PANEL) return true;
        boolean show = onPrepareOptionsMenu(menu);
        return show | fragments.prepareMenu(menu);
    }

    public boolean onMenuOpened(int feature, Menu menu) {
        if (feature == Window.FEATURE_ACTION_BAR) {
            makeBar();
            if (bar != null) bar.dispatchMenuVisibilityChanged(true);
        }
        return true;
    }

    public boolean onMenuItemSelected(int feature, MenuItem item) {
        if (feature == Window.FEATURE_CONTEXT_MENU) return onContextItemSelected(item) || fragments.contextItem(item);
        if (feature != Window.FEATURE_OPTIONS_PANEL) return false;
        if (onOptionsItemSelected(item) || fragments.menuItem(item)) return true;
        return item.getItemId() == android.R.id.home && bar != null && (bar.getDisplayOptions() & ActionBar.DISPLAY_HOME_AS_UP) != 0 && onNavigateUp();
    }

    public void onPanelClosed(int feature, Menu menu) {
        if (feature == Window.FEATURE_OPTIONS_PANEL) {
            fragments.menuClosed(menu);
            onOptionsMenuClosed(menu);
        } else if (feature == Window.FEATURE_CONTEXT_MENU) {
            onContextMenuClosed(menu);
        } else if (feature == Window.FEATURE_ACTION_BAR && bar != null) {
            bar.dispatchMenuVisibilityChanged(false);
        }
    }

    public void invalidateOptionsMenu() { if (window.hasFeature(Window.FEATURE_OPTIONS_PANEL) && (bar == null || !bar.invalidateOptionsMenu())) window.invalidatePanelMenu(Window.FEATURE_OPTIONS_PANEL); }
    public boolean onCreateOptionsMenu(Menu menu) { return true; }
    public boolean onPrepareOptionsMenu(Menu menu) { return true; }
    public boolean onOptionsItemSelected(MenuItem item) { return false; }
    public void onOptionsMenuClosed(Menu menu) {}
    public void openOptionsMenu() { if (bar == null || !bar.openOptionsMenu()) window.openPanel(Window.FEATURE_OPTIONS_PANEL, null); }
    public void closeOptionsMenu() { if (bar == null || !bar.closeOptionsMenu()) window.closePanel(Window.FEATURE_OPTIONS_PANEL); }
    public void onCreateContextMenu(ContextMenu menu, View view, ContextMenu.ContextMenuInfo info) {}
    public void registerForContextMenu(View view) { view.setOnCreateContextMenuListener(this); }
    public void unregisterForContextMenu(View view) { view.setOnCreateContextMenuListener(null); }
    public void openContextMenu(View view) { view.showContextMenu(); }
    public void closeContextMenu() { window.closePanel(Window.FEATURE_CONTEXT_MENU); }
    public boolean onContextItemSelected(MenuItem item) { return false; }
    public void onContextMenuClosed(Menu menu) {}

    public ActionMode startActionMode(ActionMode.Callback callback) { return window.getDecorView().startActionMode(callback); }
    public ActionMode startActionMode(ActionMode.Callback callback, int type) { return window.getDecorView().startActionMode(callback, type); }

    public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) {
        makeBar();
        return bar == null ? null : bar.startActionMode(callback);
    }

    public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) { return type == ActionMode.TYPE_PRIMARY ? onWindowStartingActionMode(callback) : null; }
    public void onActionModeStarted(ActionMode mode) {}
    public void onActionModeFinished(ActionMode mode) {}

    // ---- The way up

    public boolean onNavigateUp() {
        Intent up = getParentActivityIntent();
        if (up == null) return false;
        if (info.taskAffinity == null) {
            finish();
        } else if (shouldUpRecreateTask(up)) {
            TaskStackBuilder stack = TaskStackBuilder.create(this);
            onCreateNavigateUpTaskStack(stack);
            onPrepareNavigateUpTaskStack(stack);
            stack.startActivities();
            finishAffinity();
        } else {
            navigateUpTo(up);
        }
        return true;
    }

    public void onCreateNavigateUpTaskStack(TaskStackBuilder stack) { stack.addParentStack(this); }
    public void onPrepareNavigateUpTaskStack(TaskStackBuilder stack) {}

    public Intent getParentActivityIntent() {
        if (info.parentActivityName == null) return null;
        ComponentName parent = new ComponentName(getPackageName(), info.parentActivityName);
        ActivityInfo its = petrel.Manifest.find(petrel.Manifest.get().activities, info.parentActivityName);
        if (its == null) return null;
        return its.parentActivityName == null ? Intent.makeMainActivity(parent) : new Intent().setComponent(parent);
    }

    public boolean shouldUpRecreateTask(Intent up) { return false; }
    public boolean navigateUpTo(Intent up) { return Activities.up(this, up, code, data); }

    // ---- Others

    public void startActivity(Intent intent) { startActivity(intent, null); }
    public void startActivity(Intent intent, Bundle options) { if (options != null) startActivityForResult(intent, -1, options); else startActivityForResult(intent, -1); }
    public void startActivities(Intent[] intents) { startActivities(intents, null); }
    public void startActivities(Intent[] intents, Bundle options) { for (Intent one : intents) Activities.startActivity(this, one, -1, options); }
    public void startActivityForResult(Intent intent, int request) { startActivityForResult(intent, request, null); }
    public void startActivityForResult(Intent intent, int request, Bundle options) {
        if (parent == null) Activities.startActivity(this, intent, request, options);
        else Activities.startActivity(parent, LocalActivityManager.WHO + insideId, intent, request, options);
    }

    public boolean startActivityIfNeeded(Intent intent, int request) { return startActivityIfNeeded(intent, request, null); }

    public boolean startActivityIfNeeded(Intent intent, int request, Bundle options) {
        ComponentName wanted = intent.resolveActivity(getPackageManager());
        if (wanted != null && wanted.equals(component) && (info.launchMode != ActivityInfo.LAUNCH_MULTIPLE || (intent.getFlags() & Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0)) return false;
        startActivityForResult(intent, request, options);
        return true;
    }

    public boolean startNextMatchingActivity(Intent intent) { return false; }
    public boolean startNextMatchingActivity(Intent intent, Bundle options) { return false; }
    public void startActivityFromChild(Activity child, Intent intent, int request) { startActivityForResult(intent, request); }
    public void startActivityFromChild(Activity child, Intent intent, int request, Bundle options) { startActivityForResult(intent, request, options); }
    public void startActivityFromFragment(Fragment fragment, Intent intent, int request) { startActivityFromFragment(fragment, intent, request, null); }
    public void startActivityFromFragment(Fragment fragment, Intent intent, int request, Bundle options) { Activities.startActivity(this, fragment.petrelWho(), intent, request, options); }

    public void startIntentSenderForResult(IntentSender sender, int request, Intent fill, int mask, int values, int extra) throws IntentSender.SendIntentException {
        startIntentSenderForResult(sender, request, fill, mask, values, extra, null);
    }

    public void startIntentSenderForResult(IntentSender sender, int request, Intent fill, int mask, int values, int extra, Bundle options) throws IntentSender.SendIntentException {
        sender.petrelTarget().petrelStart(this, request, fill, options);
    }

    public void startIntentSenderFromChild(Activity child, IntentSender sender, int request, Intent fill, int mask, int values, int extra) throws IntentSender.SendIntentException {
        startIntentSenderForResult(sender, request, fill, mask, values, extra, null);
    }

    public final void setResult(int code) { setResult(code, null); }

    public final void setResult(int code, Intent data) {
        this.code = code;
        this.data = data;
    }

    public PendingIntent createPendingResult(int request, Intent data, int flags) { return PendingIntent.petrelResult(this, request, data, flags); }

    public void finish() {
        if (finishing) return;
        Activities.finish(this);
        finishing = true;
    }

    public void finishAffinity() {
        if (Activities.caller(this) != null && code != RESULT_CANCELED) throw new IllegalStateException("Can not be called to deliver a result");
        Activities.finishBelow(this);
    }

    public void finishAfterTransition() { finish(); }
    public void finishAndRemoveTask() { Activities.finishAll(); }
    public boolean releaseInstance() { return false; }
    public void finishActivity(int request) { Activities.finishStarted(this, request); }
    public void finishFromChild(Activity child) { finish(); }
    public void finishActivityFromChild(Activity child, int request) { finishActivity(request); }
    public void overridePendingTransition(int enter, int exit) {}
    public void overridePendingTransition(int enter, int exit, int color) {}
    public void overrideActivityTransition(int type, int enter, int exit) {}
    public void overrideActivityTransition(int type, int enter, int exit, int color) {}
    public void clearOverrideActivityTransition(int type) {}
    public void setEnterSharedElementCallback(SharedElementCallback callback) {}
    public void setExitSharedElementCallback(SharedElementCallback callback) {}
    public void postponeEnterTransition() {}
    public void startPostponedEnterTransition() {}
    public void convertFromTranslucent() {}

    // ---- Permissions

    public int checkSelfPermission(String permission) { return super.checkSelfPermission(permission); }

    public final void requestPermissions(String[] permissions, int request) {
        if (request < 0) throw new IllegalArgumentException("requestCode should be >= 0");
        petrelAsk(permissions, results -> onRequestPermissionsResult(request, permissions, results));
    }

    /** There is nothing to ask the user: each permission is either there or not. */
    void petrelAsk(String[] permissions, Consumer<int[]> answer) {
        if (permissions == null || permissions.length == 0) throw new IllegalArgumentException("permission cannot be null or empty");
        boolean busy = asking;
        asking = true;
        handler.post(() -> {
            if (destroyed) return;
            int[] results = new int[busy ? 0 : permissions.length];
            for (int i = 0; i < results.length; i++) results[i] = petrel.Permissions.check(permissions[i]);
            if (!busy) asking = false;
            answer.accept(results);
        });
    }

    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {}
    public boolean shouldShowRequestPermissionRationale(String permission) { return false; }

    // ---- Dialogs that the activity looks after

    protected Dialog onCreateDialog(int id) { return null; }
    protected Dialog onCreateDialog(int id, Bundle arguments) { return onCreateDialog(id); }
    protected void onPrepareDialog(int id, Dialog dialog) { dialog.setOwnerActivity(this); }
    protected void onPrepareDialog(int id, Dialog dialog, Bundle arguments) { onPrepareDialog(id, dialog); }
    public final void showDialog(int id) { showDialog(id, null); }

    public final boolean showDialog(int id, Bundle arguments) {
        if (managed == null) managed = new SparseArray<>();
        Managed one = managed.get(id);
        if (one == null) {
            one = new Managed();
            one.dialog = onCreateDialog(id, arguments);
            if (one.dialog == null) return false;
            one.dialog.dispatchOnCreate(null);
            managed.put(id, one);
        }
        one.arguments = arguments;
        onPrepareDialog(id, one.dialog, arguments);
        one.dialog.show();
        return true;
    }

    public final void dismissDialog(int id) {
        if (managed == null || managed.get(id) == null) throw new IllegalArgumentException("no dialog with id " + id + " was ever shown via Activity#showDialog");
        managed.get(id).dialog.dismiss();
    }

    public final void removeDialog(int id) {
        if (managed == null || managed.get(id) == null) return;
        managed.get(id).dialog.dismiss();
        managed.remove(id);
    }

    private void saveDialogs(Bundle out) {
        if (managed == null || managed.size() == 0) return;
        Bundle all = new Bundle();
        int[] ids = new int[managed.size()];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = managed.keyAt(i);
            all.putBundle("state" + ids[i], managed.valueAt(i).dialog.onSaveInstanceState());
            if (managed.valueAt(i).arguments != null) all.putBundle("arguments" + ids[i], managed.valueAt(i).arguments);
        }
        all.putIntArray("ids", ids);
        out.putBundle(DIALOGS, all);
    }

    private void restoreDialogs(Bundle saved) {
        Bundle all = saved.getBundle(DIALOGS);
        if (all == null) return;
        managed = new SparseArray<>();
        for (int id : all.getIntArray("ids")) {
            Managed one = new Managed();
            one.arguments = all.getBundle("arguments" + id);
            one.dialog = onCreateDialog(id, one.arguments);
            if (one.dialog == null) continue;
            Bundle state = all.getBundle("state" + id);
            one.dialog.dispatchOnCreate(state);
            managed.put(id, one);
            onPrepareDialog(id, one.dialog, one.arguments);
            one.dialog.onRestoreInstanceState(state);
        }
    }

    // ---- Fragments, loaders, cursors

    public FragmentManager getFragmentManager() { return fragments; }
    public LoaderManager getLoaderManager() { return loaders.of(null); }
    public void onAttachFragment(Fragment fragment) {}
    public View onCreateView(String name, Context context, AttributeSet attrs) { return null; }
    public View onCreateView(View parent, String name, Context context, AttributeSet attrs) { return "fragment".equals(name) ? fragments.inflate(parent, context, attrs) : onCreateView(name, context, attrs); }

    private final ArrayList<Cursor> cursors = new ArrayList<>();

    public final Cursor managedQuery(Uri uri, String[] columns, String where, String order) { return managedQuery(uri, columns, where, null, order); }

    public final Cursor managedQuery(Uri uri, String[] columns, String where, String[] args, String order) {
        Cursor out = getContentResolver().query(uri, columns, where, args, order);
        if (out != null) startManagingCursor(out);
        return out;
    }

    public void startManagingCursor(Cursor cursor) { cursors.add(cursor); }
    public void stopManagingCursor(Cursor cursor) { cursors.remove(cursor); }
    /** Says to the system which conversation or document this is about. Nobody here sorts by that. */
    public void setLocusContext(android.content.LocusId id, Bundle about) {}
}
