// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.animation.Animator;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.transition.Transition;
import android.util.AndroidRuntimeException;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import java.io.FileDescriptor;
import java.io.PrintWriter;

public class Fragment implements ComponentCallbacks2, View.OnCreateContextMenuListener {
    static final int NEW = 0, CREATED = 1, VIEWED = 2, STARTED = 3, RESUMED = 4;
    private static final String VIEWS = "android:view_state", CHILDREN = "android:fragments", HINT = "android:user_visible_hint";

    public static class SavedState implements Parcelable {
        public static final Parcelable.ClassLoaderCreator<SavedState> CREATOR = new Parcelable.ClassLoaderCreator<SavedState>() {
            public SavedState createFromParcel(Parcel in) { return (SavedState) in.readValue(null); }
            public SavedState createFromParcel(Parcel in, ClassLoader loader) { return createFromParcel(in); }
            public SavedState[] newArray(int size) { return new SavedState[size]; }
        };

        final Bundle state;

        SavedState(Bundle state) {
            this.state = state;
        }

        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    }

    public static class InstantiationException extends AndroidRuntimeException {
        public InstantiationException(String message, Exception cause) {
            super(message, cause);
        }
    }

    int state = NEW, id, container, index = -1, inStack, targetRequest, enter, transit;
    String tag, who;
    boolean added, removing, detached, hidden, hiddenChanged, inLayout, fromLayout, retain, retaining, menus, menuVisible = true, hint = true, called, restored, loaded;
    Bundle arguments, saved;
    Fragment target, parent;
    Fragments manager;
    Activity host;
    View view;
    ViewGroup place;
    private Fragments children;
    private LayoutInflater inflater;
    Animator leaving;

    public Fragment() {}

    public static Fragment instantiate(Context context, String name) { return instantiate(context, name, null); }

    public static Fragment instantiate(Context context, String name, Bundle arguments) {
        try {
            Class<?> type = Class.forName(name, true, context.getClassLoader());
            if (!Fragment.class.isAssignableFrom(type)) throw new InstantiationException("Trying to instantiate a class " + name + " that is not a Fragment", new ClassCastException());
            Fragment out = (Fragment) type.getConstructor().newInstance();
            if (arguments != null) {
                arguments.setClassLoader(type.getClassLoader());
                out.setArguments(arguments);
            }
            return out;
        } catch (ReflectiveOperationException e) {
            throw new InstantiationException("Unable to instantiate fragment " + name + ": make sure class name exists, is public, and has an empty constructor that is public", e);
        }
    }

    String petrelWho() { return who; }

    /** The fragment with that name in here or below. */
    Fragment find(String who) { return who.equals(this.who) ? this : children == null ? null : children.findFragmentByWho(who); }

    Fragments children() { return children; }

    // ---- What its manager does with it

    private void must(String name, Runnable step) {
        called = false;
        step.run();
        if (!called) throw new SuperNotCalledException("Fragment " + this + " did not call through to super." + name + "()");
    }

    void attach(Activity activity) {
        host = activity;
        if (children != null) children.host = activity;
        must("onAttach", () -> onAttach((Context) activity));
    }

    void create() {
        if (children != null) children.noteStateNotSaved();
        state = CREATED;
        must("onCreate", () -> onCreate(saved));
        Object below = saved == null ? null : saved.getParcelable(CHILDREN);
        if (below != null && !restored) ((Fragments) getChildFragmentManager()).restore((Parcelable) below);
        restored = true;
        if (children != null) children.create();
    }

    void makeView(ViewGroup place) {
        if (children != null) children.noteStateNotSaved();
        view = onCreateView(inflater(), place, saved);
        if (view != null) view.setSaveFromParentEnabled(false);
    }

    void activityCreated() {
        if (children != null) children.noteStateNotSaved();
        state = VIEWED;
        must("onActivityCreated", () -> onActivityCreated(saved));
        if (children != null) children.activityCreated();
    }

    void restoreView() {
        SparseArray<Parcelable> views = saved == null ? null : saved.getSparseParcelableArray(VIEWS);
        if (views != null && view != null) view.restoreHierarchyState(views);
        must("onViewStateRestored", () -> onViewStateRestored(saved));
    }

    void start() {
        if (children != null) {
            children.noteStateNotSaved();
            children.executePendingTransactions();
        }
        state = STARTED;
        must("onStart", this::onStart);
        loaded = true;
        host.petrelLoaders().of(who).start();
        if (children != null) children.start();
    }

    void resume() {
        if (children != null) {
            children.noteStateNotSaved();
            children.executePendingTransactions();
        }
        state = RESUMED;
        must("onResume", this::onResume);
        if (children != null) {
            children.resume();
            children.executePendingTransactions();
        }
    }

    void pause() {
        if (children != null) children.pause();
        state = STARTED;
        must("onPause", this::onPause);
    }

    void stop() {
        if (children != null) children.stop();
        state = VIEWED;
        must("onStop", this::onStop);
        if (loaded) host.petrelLoaders().of(who).stop(host.isChangingConfigurations());
        loaded = false;
    }

    void dropView() {
        if (children != null) children.destroyView();
        state = CREATED;
        must("onDestroyView", this::onDestroyView);
    }

    void destroy() {
        if (children != null) children.destroy();
        state = NEW;
        must("onDestroy", this::onDestroy);
        if (!host.isChangingConfigurations()) host.petrelLoaders().forget(who);
        children = null;
        restored = false;
    }

    void detachFrom() {
        must("onDetach", this::onDetach);
        inflater = null;
        // One that stays keeps its children, but not the activity they were in.
        if (children != null && retaining) children.leaveHost();
        host = null;
    }

    Bundle save() {
        Bundle out = new Bundle();
        onSaveInstanceState(out);
        if (children != null) {
            Parcelable below = children.save();
            if (below != null) out.putParcelable(CHILDREN, below);
        }
        saveViews(out);
        if (!hint) out.putBoolean(HINT, false);
        return out.isEmpty() ? null : out;
    }

    void saveViews(Bundle out) {
        if (view == null) return;
        SparseArray<Parcelable> views = new SparseArray<>();
        view.saveHierarchyState(views);
        if (views.size() > 0) out.putSparseParcelableArray(VIEWS, views);
    }

    private LayoutInflater inflater() {
        if (inflater == null) inflater = onGetLayoutInflater(saved);
        return inflater;
    }

    // ---- What it is

    public final int getId() { return id; }
    public final String getTag() { return tag; }

    public void setArguments(Bundle arguments) {
        if (index >= 0 && isStateSaved()) throw new IllegalStateException("Fragment already active");
        this.arguments = arguments;
    }

    public final Bundle getArguments() { return arguments; }
    public final boolean isStateSaved() { return manager != null && manager.isStateSaved(); }

    public void setInitialSavedState(SavedState state) {
        if (index >= 0) throw new IllegalStateException("Fragment already active");
        saved = state == null ? null : state.state;
    }

    public void setTargetFragment(Fragment fragment, int request) {
        for (Fragment one = fragment; one != null; one = one.target) if (one == this) throw new IllegalArgumentException("Setting " + fragment + " as the target of " + this + " would create a target cycle");
        target = fragment;
        targetRequest = request;
    }

    public final Fragment getTargetFragment() { return target; }
    public final int getTargetRequestCode() { return targetRequest; }
    public Context getContext() { return host; }
    public final Activity getActivity() { return host; }
    public final Object getHost() { return host; }

    public final Resources getResources() {
        if (host == null) throw new IllegalStateException("Fragment " + this + " not attached to Activity");
        return host.getResources();
    }

    public final CharSequence getText(int id) { return getResources().getText(id); }
    public final String getString(int id) { return getResources().getString(id); }
    public final String getString(int id, Object... args) { return getResources().getString(id, args); }
    public final FragmentManager getFragmentManager() { return manager; }
    public final Fragment getParentFragment() { return parent; }

    public final FragmentManager getChildFragmentManager() {
        if (children == null) {
            children = new Fragments(host, this);
            if (state >= RESUMED) children.resume();
            else if (state >= STARTED) children.start();
            else if (state >= VIEWED) children.activityCreated();
            else if (state >= CREATED) children.create();
        }
        if (host != null) children.host = host;
        return children;
    }

    public final boolean isAdded() { return host != null && added; }
    public final boolean isDetached() { return detached; }
    public final boolean isRemoving() { return removing; }
    public final boolean isInLayout() { return inLayout; }
    public final boolean isResumed() { return state >= RESUMED; }
    public final boolean isVisible() { return isAdded() && !hidden && view != null && view.getWindowToken() != null && view.getVisibility() == View.VISIBLE; }
    public final boolean isHidden() { return hidden; }
    public View getView() { return view; }

    public void setRetainInstance(boolean on) {
        if (on && parent != null) throw new IllegalStateException("Can't retain fragments that are nested in other fragments");
        retain = on;
    }

    public final boolean getRetainInstance() { return retain; }

    public void setHasOptionsMenu(boolean on) {
        if (menus == on) return;
        menus = on;
        if (isAdded() && !hidden) host.invalidateOptionsMenu();
    }

    public void setMenuVisibility(boolean on) {
        if (menuVisible == on) return;
        menuVisible = on;
        if (menus && isAdded() && !hidden) host.invalidateOptionsMenu();
    }

    public void setUserVisibleHint(boolean on) { hint = on; }
    public boolean getUserVisibleHint() { return hint; }

    public LoaderManager getLoaderManager() {
        if (host == null) throw new IllegalStateException("Fragment " + this + " not attached to Activity");
        return host.petrelLoaders().of(who);
    }

    private Activity needed() {
        if (host == null) throw new IllegalStateException("Fragment " + this + " not attached to Activity");
        return host;
    }

    public void startActivity(Intent intent) { startActivity(intent, null); }
    public void startActivity(Intent intent, Bundle options) { needed().startActivityFromFragment(this, intent, -1, options); }
    public void startActivityForResult(Intent intent, int request) { startActivityForResult(intent, request, null); }
    public void startActivityForResult(Intent intent, int request, Bundle options) { needed().startActivityFromFragment(this, intent, request, options); }

    public void startIntentSenderForResult(IntentSender sender, int request, Intent fill, int mask, int values, int extra, Bundle options) throws IntentSender.SendIntentException {
        needed().startIntentSenderForResult(sender, request, fill, mask, values, extra, options);
    }

    public void onActivityResult(int request, int code, Intent data) {}
    public final void requestPermissions(String[] permissions, int request) { needed().petrelAsk(permissions, results -> onRequestPermissionsResult(request, permissions, results)); }
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {}
    public boolean shouldShowRequestPermissionRationale(String permission) { return false; }

    public LayoutInflater onGetLayoutInflater(Bundle saved) {
        LayoutInflater out = needed().getLayoutInflater().cloneInContext(host);
        out.setPrivateFactory(new LayoutInflater.Factory2() {
            public View onCreateView(View parent, String name, Context context, AttributeSet attrs) {
                if ("fragment".equals(name)) return ((Fragments) getChildFragmentManager()).inflate(parent, context, attrs);
                return host == null ? null : host.onCreateView(parent, name, context, attrs);
            }

            public View onCreateView(String name, Context context, AttributeSet attrs) { return onCreateView(null, name, context, attrs); }
        });
        return out;
    }

    public final LayoutInflater getLayoutInflater() { return inflater(); }

    // ---- How it lives

    public void onInflate(AttributeSet attrs, Bundle saved) { called = true; }
    public void onInflate(Context context, AttributeSet attrs, Bundle saved) { onInflate((Activity) null, attrs, saved); }

    public void onInflate(Activity activity, AttributeSet attrs, Bundle saved) {
        called = true;
        onInflate(attrs, saved);
    }

    public void onAttachFragment(Fragment child) {}

    public void onAttach(Context context) {
        called = true;
        if (host != null) {
            called = false;
            onAttach(host);
        }
    }

    public void onAttach(Activity activity) { called = true; }
    public Animator onCreateAnimator(int transit, boolean enter, int next) { return null; }
    public void onCreate(Bundle saved) { called = true; }
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle saved) { return null; }
    public void onViewCreated(View view, Bundle saved) {}
    public void onActivityCreated(Bundle saved) { called = true; }
    public void onViewStateRestored(Bundle saved) { called = true; }
    public void onStart() { called = true; }
    public void onResume() { called = true; }
    public void onSaveInstanceState(Bundle out) {}
    public void onMultiWindowModeChanged(boolean on, Configuration now) { onMultiWindowModeChanged(on); }
    public void onMultiWindowModeChanged(boolean on) {}
    public void onPictureInPictureModeChanged(boolean on, Configuration now) { onPictureInPictureModeChanged(on); }
    public void onPictureInPictureModeChanged(boolean on) {}
    public void onConfigurationChanged(Configuration now) { called = true; }
    public void onPause() { called = true; }
    public void onStop() { called = true; }
    public void onLowMemory() { called = true; }
    public void onTrimMemory(int level) { called = true; }
    public void onDestroyView() { called = true; }
    public void onDestroy() { called = true; }
    public void onDetach() { called = true; }
    public void onHiddenChanged(boolean hidden) {}
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {}
    public void onPrepareOptionsMenu(Menu menu) {}
    public void onDestroyOptionsMenu() {}
    public boolean onOptionsItemSelected(MenuItem item) { return false; }
    public void onOptionsMenuClosed(Menu menu) {}
    public void onCreateContextMenu(ContextMenu menu, View view, ContextMenu.ContextMenuInfo info) { needed().onCreateContextMenu(menu, view, info); }
    public void registerForContextMenu(View view) { view.setOnCreateContextMenuListener(this); }
    public void unregisterForContextMenu(View view) { view.setOnCreateContextMenuListener(null); }
    public boolean onContextItemSelected(MenuItem item) { return false; }

    // Things move from one activity to the next without these.
    public void setEnterSharedElementCallback(SharedElementCallback callback) {}
    public void setExitSharedElementCallback(SharedElementCallback callback) {}
    private Transition enterTransition, returnTransition, exitTransition, reenterTransition, sharedEnter, sharedReturn;
    public void setEnterTransition(Transition one) { enterTransition = one; }
    public Transition getEnterTransition() { return enterTransition; }
    public void setReturnTransition(Transition one) { returnTransition = one; }
    public Transition getReturnTransition() { return returnTransition == null ? enterTransition : returnTransition; }
    public void setExitTransition(Transition one) { exitTransition = one; }
    public Transition getExitTransition() { return exitTransition; }
    public void setReenterTransition(Transition one) { reenterTransition = one; }
    public Transition getReenterTransition() { return reenterTransition == null ? exitTransition : reenterTransition; }
    public void setSharedElementEnterTransition(Transition one) { sharedEnter = one; }
    public Transition getSharedElementEnterTransition() { return sharedEnter; }
    public void setSharedElementReturnTransition(Transition one) { sharedReturn = one; }
    public Transition getSharedElementReturnTransition() { return sharedReturn == null ? sharedEnter : sharedReturn; }
    public void setAllowEnterTransitionOverlap(boolean on) {}
    public boolean getAllowEnterTransitionOverlap() { return true; }
    public void setAllowReturnTransitionOverlap(boolean on) {}
    public boolean getAllowReturnTransitionOverlap() { return true; }
    public void postponeEnterTransition() {}
    public void startPostponedEnterTransition() {}

    public void dump(String prefix, FileDescriptor file, PrintWriter out, String[] args) {
        out.println(prefix + this + " mState=" + state + " mAdded=" + added + " mHidden=" + hidden + " mDetached=" + detached);
        if (children != null) children.dump(prefix + "  ", file, out, args);
    }

    public final boolean equals(Object other) { return super.equals(other); }
    public final int hashCode() { return super.hashCode(); }

    public String toString() {
        return getClass().getSimpleName() + "{" + Integer.toHexString(System.identityHashCode(this)) + (index >= 0 ? " #" + index : "") + (id != 0 ? " id=0x" + Integer.toHexString(id) : "")
            + (tag != null ? " " + tag : "") + "}";
    }
}
