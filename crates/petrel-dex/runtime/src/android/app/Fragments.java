// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.animation.Animator;
import android.animation.AnimatorInflater;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.os.Bundle;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The fragments of an activity, or those inside another fragment. */
final class Fragments extends FragmentManager {
    private static final int ADD = 1, REPLACE = 2, REMOVE = 3, HIDE = 4, SHOW = 5, DETACH = 6, ATTACH = 7, MAIN = 8;
    private static final int[] TAG = {android.R.attr.name, android.R.attr.id, android.R.attr.tag};

    private static final class Op {
        int kind, enter, exit, popEnter, popExit;
        Fragment fragment, oldMain;
        /** What `replace` has taken away. */
        ArrayList<Fragment> removed;

        Op copy() {
            Op out = new Op();
            out.kind = kind;
            out.enter = enter;
            out.exit = exit;
            out.popEnter = popEnter;
            out.popExit = popExit;
            out.fragment = fragment;
            out.oldMain = oldMain;
            out.removed = removed;
            return out;
        }
    }

    private static final class Saved implements Parcelable {
        public static final Parcelable.Creator<Saved> CREATOR = new Parcelable.Creator<Saved>() {
            public Saved createFromParcel(Parcel in) { return (Saved) in.readValue(null); }
            public Saved[] newArray(int size) { return new Saved[size]; }
        };

        final ArrayList<Fragment> was = new ArrayList<>(), added = new ArrayList<>();
        final ArrayList<Bundle> states = new ArrayList<>();
        final ArrayList<Change> stack = new ArrayList<>();
        Fragment main;
        int next;

        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    }

    Activity host;
    private final Fragment parent;
    private int state = Fragment.NEW, next, nextChange;
    /** All that have something alive, and those among them that are added. */
    private final ArrayList<Fragment> active = new ArrayList<>(), added = new ArrayList<>();
    private final ArrayList<Change> stack = new ArrayList<>();
    private final ArrayList<Runnable> pending = new ArrayList<>();
    private final ArrayList<OnBackStackChangedListener> listeners = new ArrayList<>();
    private final ArrayList<FragmentLifecycleCallbacks> callbacks = new ArrayList<>(), deep = new ArrayList<>();
    private ArrayList<Fragment> kept;
    private Fragment main;
    private boolean saved, destroyed, running, menuWanted;
    private final Runnable run = this::executePendingTransactions;

    Fragments(Activity host) {
        this(host, null);
    }

    Fragments(Activity host, Fragment parent) {
        this.host = host;
        this.parent = parent;
    }

    // ---- Steps of the activity

    void attach(Object kept) { this.kept = (ArrayList<Fragment>) kept; }

    private void to(int state) {
        saved = false;
        this.state = state;
        moveAll();
    }

    void create() { to(Fragment.CREATED); }
    void activityCreated() { to(Fragment.VIEWED); }
    void start() { to(Fragment.STARTED); }
    void resume() { to(Fragment.RESUMED); }
    private void down(int state) { this.state = state; moveAll(); }
    void pause() { down(Fragment.STARTED); }

    void stop() {
        // What an activity saves, it saves before this.
        state = Fragment.VIEWED;
        moveAll();
    }

    void destroyView() { down(Fragment.CREATED); }

    void destroy() {
        destroyed = true;
        executePendingTransactions();
        state = Fragment.NEW;
        moveAll();
        host = parent == null ? host : null;
    }


    /** The fragment that these are in stays, and so do they. */
    void leaveHost() {
        for (Fragment one : active) {
            one.retaining = true;
            if (one.host != null) one.detachFrom();
        }
        host = null;
    }

    void noteStateNotSaved() {
        saved = false;
        for (Fragment one : added) if (one.children() != null) one.children().noteStateNotSaved();
    }

    public boolean isStateSaved() { return saved; }
    public boolean isDestroyed() { return destroyed; }

    /** Those that stay while the activity is made anew. */
    Object keep() {
        ArrayList<Fragment> out = new ArrayList<>();
        for (Fragment one : active) {
            if (!one.retain) continue;
            one.retaining = true;
            out.add(one);
        }
        return out.isEmpty() ? null : out;
    }

    private void tell(Consumer<FragmentLifecycleCallbacks> call) {
        if (!callbacks.isEmpty()) for (FragmentLifecycleCallbacks one : new ArrayList<>(callbacks)) call.accept(one);
        for (Fragments up = parent == null ? null : parent.manager; up != null; up = up.parent == null ? null : up.parent.manager) {
            for (FragmentLifecycleCallbacks one : new ArrayList<>(up.deep)) call.accept(one);
        }
    }

    // ---- From what a fragment is to what it shall be

    private int goal(Fragment one) {
        if (destroyed) return Fragment.NEW;
        if (one.detached && !one.removing) return Math.min(state, Fragment.CREATED);
        if (!one.added || one.removing) return one.inStack > 0 ? Math.min(state, Fragment.CREATED) : Fragment.NEW;
        return state;
    }

    private void moveAll() {
        if (host == null) return;
        for (Fragment one : new ArrayList<>(added)) move(one, goal(one));
        for (Fragment one : new ArrayList<>(active)) if (!added.contains(one)) move(one, goal(one));
        if (menuWanted && state >= Fragment.STARTED) {
            menuWanted = false;
            host.invalidateOptionsMenu();
        }
    }

    private void move(Fragment one, int goal) {
        if (one.fromLayout && !one.inLayout && goal > Fragment.CREATED) goal = Fragment.CREATED;
        if (goal > Fragment.NEW && one.host == null) attachOne(one);
        if (one.state < goal) up(one, goal);
        else if (one.state > goal) down(one, goal);
        if (goal == Fragment.NEW && one.host != null && one.state == Fragment.NEW) leave(one);
        else if (goal == Fragment.NEW && one.retaining && one.host != null) leave(one);
    }

    private void attachOne(Fragment one) {
        one.manager = this;
        one.parent = parent;
        tell(call -> call.onFragmentPreAttached(this, one, host));
        if (one.saved != null) one.hint = one.saved.getBoolean("android:user_visible_hint", one.hint);
        one.attach(host);
        if (parent == null) host.onAttachFragment(one);
        else parent.onAttachFragment(one);
        tell(call -> call.onFragmentAttached(this, one, host));
        one.retaining = false;
    }

    private void up(Fragment one, int goal) {
        if (one.state < Fragment.CREATED) {
            tell(call -> call.onFragmentPreCreated(this, one, one.saved));
            one.create();
            tell(call -> call.onFragmentCreated(this, one, one.saved));
        }
        if (one.state < Fragment.VIEWED && goal >= Fragment.VIEWED) {
            if (!one.fromLayout || one.view == null) makeView(one);
            one.activityCreated();
            tell(call -> call.onFragmentActivityCreated(this, one, one.saved));
            if (one.view != null) one.restoreView();
            one.saved = null;
        }
        if (one.state < Fragment.STARTED && goal >= Fragment.STARTED) {
            one.start();
            tell(call -> call.onFragmentStarted(this, one));
        }
        if (one.state < Fragment.RESUMED && goal >= Fragment.RESUMED) {
            one.resume();
            tell(call -> call.onFragmentResumed(this, one));
            one.saved = null;
        }
    }

    private void makeView(Fragment one) {
        ViewGroup place = null;
        if (one.container != 0 && !one.fromLayout) {
            place = (ViewGroup) (parent != null ? parent.view == null ? null : parent.view.findViewById(one.container) : host.findViewById(one.container));
            if (place == null) {
                throw new IllegalArgumentException("No view found for id 0x" + Integer.toHexString(one.container) + " (" + petrel.Host.resourceName(one.container) + ") for fragment " + one);
            }
        }
        one.place = place;
        one.makeView(place);
        if (one.view == null) return;
        if (place != null && one.view.getParent() == null) place.addView(one.view);
        if (one.hidden) one.view.setVisibility(View.GONE);
        one.onViewCreated(one.view, one.saved);
        tell(call -> call.onFragmentViewCreated(this, one, one.view, one.saved));
        if (place != null && !one.hidden) animate(one, true, null);
    }

    /** Runs the movement that was asked for, if there is one. */
    private boolean animate(Fragment one, boolean enter, Runnable after) {
        int which = one.enter;
        Animator motion = one.onCreateAnimator(one.transit, enter, which);
        if (motion == null && which != 0) motion = AnimatorInflater.loadAnimator(host, which);
        one.enter = 0;
        if (motion == null || one.view == null) return false;
        motion.setTarget(one.view);
        if (after != null) {
            one.leaving = motion;
            motion.addListener(new AnimatorListenerAdapter() {
                public void onAnimationEnd(Animator animation) { after.run(); }
            });
        }
        motion.start();
        return true;
    }

    private void down(Fragment one, int goal) {
        if (one.state >= Fragment.RESUMED && goal < Fragment.RESUMED) {
            one.pause();
            tell(call -> call.onFragmentPaused(this, one));
        }
        if (one.state >= Fragment.STARTED && goal < Fragment.STARTED) {
            one.stop();
            tell(call -> call.onFragmentStopped(this, one));
        }
        if (one.state >= Fragment.VIEWED && goal < Fragment.VIEWED) {
            if (one.view != null && !destroyed && !host.isFinishing()) {
                if (one.saved == null) one.saved = new Bundle();
                one.saveViews(one.saved);
            }
            one.dropView();
            tell(call -> call.onFragmentViewDestroyed(this, one));
            View gone = one.view;
            ViewGroup place = one.place;
            if (gone != null && place != null) {
                Runnable remove = () -> place.removeView(gone);
                if (destroyed || one.hidden || host.isDestroyed() || !animate(one, false, remove)) remove.run();
            }
            one.view = null;
            one.place = null;
            one.inLayout = false;
        }
        if (one.state >= Fragment.CREATED && goal < Fragment.CREATED && !one.retaining) {
            one.destroy();
            tell(call -> call.onFragmentDestroyed(this, one));
        }
    }

    private void leave(Fragment one) {
        one.detachFrom();
        tell(call -> call.onFragmentDetached(this, one));
        if (one.retaining || destroyed) return;
        active.remove(one);
        one.index = -1;
        one.manager = null;
        one.parent = null;
        one.who = null;
        one.saved = null;
        one.removing = false;
    }

    // ---- Adding and removing

    private void activate(Fragment one) {
        if (one.index >= 0) return;
        one.index = next++;
        one.who = (parent == null ? "android:fragment:" : parent.who + ":") + one.index;
        one.manager = this;
        one.parent = parent;
        active.add(one);
    }

    private void menuChanges(Fragment one) { if (one.menus && one.menuVisible) menuWanted = true; }

    private void add(Fragment one) {
        activate(one);
        if (one.detached || one.added) return;
        added.add(one);
        one.added = true;
        one.removing = false;
        menuChanges(one);
    }

    private void remove(Fragment one) {
        added.remove(one);
        menuChanges(one);
        one.added = false;
        one.removing = true;
    }

    private void hide(Fragment one, boolean hidden) {
        if (one.hidden == hidden) return;
        one.hidden = hidden;
        if (one.view != null) {
            View view = one.view;
            if (!hidden) {
                view.setVisibility(View.VISIBLE);
                animate(one, true, null);
            } else if (!animate(one, false, () -> { if (one.hidden) view.setVisibility(View.GONE); })) {
                view.setVisibility(View.GONE);
            }
        }
        menuChanges(one);
        one.onHiddenChanged(hidden);
    }

    private void detach(Fragment one) {
        if (one.detached) return;
        one.detached = true;
        if (!one.added) return;
        added.remove(one);
        one.added = false;
        menuChanges(one);
        one.removing = false;
    }

    private void attach(Fragment one) {
        if (!one.detached) return;
        one.detached = false;
        if (!one.added) {
            added.add(one);
            one.added = true;
            menuChanges(one);
        }
    }

    private final class Change extends FragmentTransaction implements BackStackEntry {
        final ArrayList<Op> ops = new ArrayList<>();
        final ArrayList<Runnable> after = new ArrayList<>();
        int enter, exit, popEnter, popExit, transit, id = -1, titleId, shortTitleId;
        CharSequence title, shortTitle;
        String name;
        boolean stacked, allowed = true, committed;

        private FragmentTransaction op(int kind, Fragment one) {
            Op op = new Op();
            op.kind = kind;
            op.fragment = one;
            op.enter = enter;
            op.exit = exit;
            op.popEnter = popEnter;
            op.popExit = popExit;
            ops.add(op);
            return this;
        }

        private FragmentTransaction place(int kind, int container, Fragment one, String tag) {
            if (one.manager != null && one.manager != Fragments.this) throw new IllegalStateException("Fragment " + one + " is already in another FragmentManager");
            if (tag != null) {
                if (one.tag != null && !tag.equals(one.tag)) throw new IllegalStateException("Can't change tag of fragment " + one + ": was " + one.tag + " now " + tag);
                one.tag = tag;
            }
            if (container != 0) {
                if (container == View.NO_ID) throw new IllegalArgumentException("Can't add fragment " + one + " with tag " + tag + " to container view with no id");
                if (one.id != 0 && one.id != container) throw new IllegalStateException("Can't change container ID of fragment " + one + ": was " + one.id + " now " + container);
                one.id = one.container = container;
            }
            return op(kind, one);
        }

        public FragmentTransaction add(Fragment one, String tag) { return place(ADD, 0, one, tag); }
        public FragmentTransaction add(int container, Fragment one) { return place(ADD, container, one, null); }
        public FragmentTransaction add(int container, Fragment one, String tag) { return place(ADD, container, one, tag); }
        public FragmentTransaction replace(int container, Fragment one) { return replace(container, one, null); }

        public FragmentTransaction replace(int container, Fragment one, String tag) {
            if (container == 0) throw new IllegalArgumentException("Must use non-zero containerViewId");
            return place(REPLACE, container, one, tag);
        }

        public FragmentTransaction remove(Fragment one) { return op(REMOVE, one); }
        public FragmentTransaction hide(Fragment one) { return op(HIDE, one); }
        public FragmentTransaction show(Fragment one) { return op(SHOW, one); }
        public FragmentTransaction detach(Fragment one) { return op(DETACH, one); }
        public FragmentTransaction attach(Fragment one) { return op(ATTACH, one); }
        public FragmentTransaction setPrimaryNavigationFragment(Fragment one) { return op(MAIN, one); }
        public boolean isEmpty() { return ops.isEmpty(); }
        public FragmentTransaction setCustomAnimations(int enter, int exit) { return setCustomAnimations(enter, exit, 0, 0); }

        public FragmentTransaction setCustomAnimations(int enter, int exit, int popEnter, int popExit) {
            this.enter = enter;
            this.exit = exit;
            this.popEnter = popEnter;
            this.popExit = popExit;
            return this;
        }

        public FragmentTransaction addSharedElement(View view, String name) { return this; }
        public FragmentTransaction setTransition(int transition) { transit = transition; return this; }
        public FragmentTransaction setTransitionStyle(int style) { return this; }

        public FragmentTransaction addToBackStack(String name) {
            if (!allowed) throw new IllegalStateException("This FragmentTransaction is not allowed to be added to the back stack.");
            stacked = true;
            this.name = name;
            return this;
        }

        public boolean isAddToBackStackAllowed() { return allowed; }

        public FragmentTransaction disallowAddToBackStack() {
            if (stacked) throw new IllegalStateException("This transaction is already being added to the back stack");
            allowed = false;
            return this;
        }

        public FragmentTransaction setBreadCrumbTitle(int id) { titleId = id; title = null; return this; }
        public FragmentTransaction setBreadCrumbTitle(CharSequence text) { titleId = 0; title = text; return this; }
        public FragmentTransaction setBreadCrumbShortTitle(int id) { shortTitleId = id; shortTitle = null; return this; }
        public FragmentTransaction setBreadCrumbShortTitle(CharSequence text) { shortTitleId = 0; shortTitle = text; return this; }
        public FragmentTransaction setReorderingAllowed(boolean on) { return this; }
        public FragmentTransaction runOnCommit(Runnable action) { disallowAddToBackStack(); after.add(action); return this; }
        public int commit() { return commit(false); }
        public int commitAllowingStateLoss() { return commit(true); }

        private int commit(boolean lossy) {
            if (committed) throw new IllegalStateException("commit already called");
            check(lossy);
            committed = true;
            if (stacked) id = nextChange++;
            enqueue(this::doNow);
            return id;
        }

        private void now(boolean lossy) {
            disallowAddToBackStack();
            if (committed) throw new IllegalStateException("commit already called");
            check(lossy);
            committed = true;
            doNow();
            moveAll();
            runAfter();
        }

        public void commitNow() { now(false); }
        public void commitNowAllowingStateLoss() { now(true); }

        private void runAfter() {
            for (Runnable one : after) one.run();
            after.clear();
        }

        private void doNow() {
            for (Op op : ops) {
                Fragment one = op.fragment;
                if (one != null) {
                    one.transit = transit;
                    one.enter = op.kind == REMOVE || op.kind == HIDE || op.kind == DETACH ? op.exit : op.enter;
                }
                switch (op.kind) {
                    case ADD:
                        if (one.added) throw new IllegalStateException("Fragment already added: " + one);
                        Fragments.this.add(one);
                        break;
                    case REPLACE:
                        op.removed = new ArrayList<>();
                        for (Fragment old : new ArrayList<>(added)) {
                            if (old.container != one.container || old == one) continue;
                            old.enter = op.exit;
                            op.removed.add(old);
                            if (stacked) old.inStack++;
                            Fragments.this.remove(old);
                        }
                        Fragments.this.add(one);
                        break;
                    case REMOVE: Fragments.this.remove(one); break;
                    case HIDE: Fragments.this.hide(one, true); break;
                    case SHOW: Fragments.this.hide(one, false); break;
                    case DETACH: Fragments.this.detach(one); break;
                    case ATTACH: Fragments.this.attach(one); break;
                    case MAIN:
                        op.oldMain = main;
                        main = one;
                        break;
                }
                if (stacked && one != null) one.inStack++;
            }
            if (main != null && !main.added) main = null;
            if (stacked) {
                stack.add(this);
                stackChanged();
            }
            if (!after.isEmpty()) pending.add(this::runAfter);
        }

        void undo() {
            for (int i = ops.size() - 1; i >= 0; i--) {
                Op op = ops.get(i);
                Fragment one = op.fragment;
                if (one != null) {
                    one.inStack--;
                    one.transit = transit;
                    one.enter = op.kind == REMOVE || op.kind == HIDE || op.kind == DETACH ? op.popEnter : op.popExit;
                }
                switch (op.kind) {
                    case ADD: Fragments.this.remove(one); break;
                    case REPLACE:
                        Fragments.this.remove(one);
                        for (Fragment old : op.removed) {
                            old.inStack--;
                            old.enter = op.popEnter;
                            Fragments.this.add(old);
                        }
                        break;
                    case REMOVE: Fragments.this.add(one); break;
                    case HIDE: Fragments.this.hide(one, false); break;
                    case SHOW: Fragments.this.hide(one, true); break;
                    case DETACH: Fragments.this.attach(one); break;
                    case ATTACH: Fragments.this.detach(one); break;
                    case MAIN: main = op.oldMain; break;
                }
            }
        }

        public int getId() { return id; }
        public String getName() { return name; }
        public int getBreadCrumbTitleRes() { return titleId; }
        public int getBreadCrumbShortTitleRes() { return shortTitleId; }
        public CharSequence getBreadCrumbTitle() { return titleId != 0 && host != null ? host.getText(titleId) : title; }
        public CharSequence getBreadCrumbShortTitle() { return shortTitleId != 0 && host != null ? host.getText(shortTitleId) : shortTitle; }
        public String toString() { return "BackStackEntry{" + id + (name == null ? "" : " " + name) + "}"; }
    }

    private void stackChanged() { for (OnBackStackChangedListener one : new ArrayList<>(listeners)) one.onBackStackChanged(); }

    private void check(boolean lossy) {
        if (lossy) return;
        if (saved) throw new IllegalStateException("Can not perform this action after onSaveInstanceState");
    }

    private void enqueue(Runnable what) {
        if (destroyed || host == null) throw new IllegalStateException("Activity has been destroyed");
        synchronized (pending) {
            pending.add(what);
        }
        host.petrelHandler().removeCallbacks(run);
        host.petrelHandler().post(run);
    }

    public FragmentTransaction beginTransaction() { return new Change(); }

    public boolean executePendingTransactions() {
        if (running) throw new IllegalStateException("FragmentManager is already executing transactions");
        if (Looper.myLooper() != Looper.getMainLooper()) throw new IllegalStateException("Must be called from main thread of fragment host");
        boolean any = false;
        while (true) {
            ArrayList<Runnable> now;
            synchronized (pending) {
                if (pending.isEmpty()) return any;
                now = new ArrayList<>(pending);
                pending.clear();
            }
            any = true;
            running = true;
            try {
                for (Runnable one : now) one.run();
            } finally {
                running = false;
            }
            moveAll();
        }
    }

    // ---- The way back

    private boolean pop(String name, int id, int flags) {
        int from = stack.size() - 1;
        if (from < 0) return false;
        if (name != null || id >= 0) {
            while (from >= 0 && !(name != null && name.equals(stack.get(from).name) || id >= 0 && id == stack.get(from).id)) from--;
            if (from < 0) return false;
            if ((flags & POP_BACK_STACK_INCLUSIVE) != 0) {
                while (from > 0 && (name != null && name.equals(stack.get(from - 1).name) || id >= 0 && id == stack.get(from - 1).id)) from--;
            } else {
                from++;
            }
            if (from > stack.size() - 1) return false;
        } else if ((flags & POP_BACK_STACK_INCLUSIVE) != 0) {
            from = 0;
        }
        while (stack.size() > from) stack.remove(stack.size() - 1).undo();
        stackChanged();
        return true;
    }

    private boolean popNow(String name, int id, int flags) {
        check(false);
        executePendingTransactions();
        if (main != null && id < 0 && name == null && main.children() != null && main.children().popBackStackImmediate()) return true;
        boolean out = pop(name, id, flags);
        moveAll();
        return out;
    }

    private void popLater(String name, int id, int flags) {
        check(false);
        enqueue(() -> pop(name, id, flags));
    }

    public void popBackStack() { popLater(null, -1, 0); }
    public boolean popBackStackImmediate() { return popNow(null, -1, 0); }
    public void popBackStack(String name, int flags) { popLater(name, -1, flags); }
    public boolean popBackStackImmediate(String name, int flags) { return popNow(name, -1, flags); }

    public void popBackStack(int id, int flags) {
        if (id < 0) throw new IllegalArgumentException("Bad id: " + id);
        popLater(null, id, flags);
    }

    public boolean popBackStackImmediate(int id, int flags) {
        if (id < 0) throw new IllegalArgumentException("Bad id: " + id);
        return popNow(null, id, flags);
    }

    public int getBackStackEntryCount() { return stack.size(); }
    public BackStackEntry getBackStackEntryAt(int index) { return stack.get(index); }
    public void addOnBackStackChangedListener(OnBackStackChangedListener listener) { listeners.add(listener); }
    public void removeOnBackStackChangedListener(OnBackStackChangedListener listener) { listeners.remove(listener); }

    // ---- Finding

    public Fragment findFragmentById(int id) {
        for (int i = added.size() - 1; i >= 0; i--) if (added.get(i).id == id) return added.get(i);
        for (int i = active.size() - 1; i >= 0; i--) if (active.get(i).id == id) return active.get(i);
        return null;
    }

    public Fragment findFragmentByTag(String tag) {
        if (tag == null) return null;
        for (int i = added.size() - 1; i >= 0; i--) if (tag.equals(added.get(i).tag)) return added.get(i);
        for (int i = active.size() - 1; i >= 0; i--) if (tag.equals(active.get(i).tag)) return active.get(i);
        return null;
    }

    Fragment findFragmentByWho(String who) {
        for (Fragment one : active) {
            Fragment found = one.find(who);
            if (found != null) return found;
        }
        return null;
    }

    public List<Fragment> getFragments() { return new ArrayList<>(added); }
    public Fragment getPrimaryNavigationFragment() { return main; }

    public void putFragment(Bundle out, String key, Fragment one) {
        if (one.index < 0) throw new IllegalStateException("Fragment " + one + " is not currently in the FragmentManager");
        out.putInt(key, one.index);
    }

    public Fragment getFragment(Bundle from, String key) {
        int index = from.getInt(key, -1);
        for (Fragment one : active) if (one.index == index) return one;
        if (index == -1) return null;
        throw new IllegalStateException("Fragment no longer exists for key " + key + ": index " + index);
    }

    public void registerFragmentLifecycleCallbacks(FragmentLifecycleCallbacks callback, boolean below) {
        callbacks.add(callback);
        if (below) deep.add(callback);
    }

    public void unregisterFragmentLifecycleCallbacks(FragmentLifecycleCallbacks callback) {
        callbacks.remove(callback);
        deep.remove(callback);
    }

    public void invalidateOptionsMenu() { if (host != null) host.invalidateOptionsMenu(); }

    // ---- Keeping and bringing back

    private Bundle stateOf(Fragment one) {
        if (one.state < Fragment.CREATED) return one.saved;
        Bundle out = one.save();
        if (one.view == null && one.saved != null) {
            if (out == null) out = new Bundle(one.saved);
            else for (String key : one.saved.keySet()) if (!out.containsKey(key)) out.putAll(single(one.saved, key));
        }
        Bundle told = out == null ? new Bundle() : out;
        tell(call -> call.onFragmentSaveInstanceState(this, one, told));
        return out == null && !told.isEmpty() ? told : out;
    }

    private static Bundle single(Bundle from, String key) {
        Bundle out = new Bundle(from);
        for (String one : new ArrayList<>(out.keySet())) if (!one.equals(key)) out.remove(one);
        return out;
    }

    public Fragment.SavedState saveFragmentInstanceState(Fragment one) {
        if (one.manager != this || one.index < 0) throw new IllegalStateException("Fragment " + one + " is not currently in the FragmentManager");
        Bundle out = one.state > Fragment.NEW ? stateOf(one) : null;
        return out == null ? null : new Fragment.SavedState(out);
    }

    Parcelable save() {
        executePendingTransactions();
        saved = true;
        if (active.isEmpty()) return null;
        Saved out = new Saved();
        for (Fragment one : active) {
            out.was.add(one);
            out.states.add(stateOf(one));
        }
        out.added.addAll(added);
        out.stack.addAll(stack);
        out.main = main;
        out.next = next;
        return out;
    }

    /** Makes the fragments of a former manager again. Those that were kept are used as they are. */
    void restore(Parcelable state) {
        if (state == null) return;
        Saved from = (Saved) state;
        ArrayList<Fragment> fresh = new ArrayList<>();
        active.clear();
        added.clear();
        for (int i = 0; i < from.was.size(); i++) {
            Fragment old = from.was.get(i), one;
            if (kept != null && kept.contains(old)) {
                one = old;
                one.added = false;
            } else {
                one = Fragment.instantiate(host, old.getClass().getName(), null);
                one.arguments = old.arguments;
                one.index = old.index;
                one.who = old.who;
                one.id = old.id;
                one.container = old.container;
                one.tag = old.tag;
                one.retain = old.retain;
                one.fromLayout = old.fromLayout;
                one.hidden = old.hidden;
                one.inStack = old.inStack;
                one.targetRequest = old.targetRequest;
            }
            one.detached = old.detached;
            one.removing = false;
            one.inLayout = false;
            one.saved = from.states.get(i);
            one.manager = this;
            one.parent = parent;
            fresh.add(one);
        }
        for (int i = 0; i < fresh.size(); i++) {
            Fragment old = from.was.get(i);
            if (old.target != null && from.was.contains(old.target)) fresh.get(i).target = fresh.get(from.was.indexOf(old.target));
        }
        active.addAll(fresh);
        for (Fragment old : from.added) {
            Fragment one = fresh.get(from.was.indexOf(old));
            one.added = true;
            added.add(one);
        }
        stack.clear();
        for (Change old : from.stack) {
            Change one = new Change();
            one.id = old.id;
            one.name = old.name;
            one.stacked = one.committed = true;
            one.transit = old.transit;
            one.title = old.title;
            one.titleId = old.titleId;
            one.shortTitle = old.shortTitle;
            one.shortTitleId = old.shortTitleId;
            for (Op op : old.ops) {
                Op copy = op.copy();
                copy.fragment = same(from, fresh, op.fragment);
                copy.oldMain = same(from, fresh, op.oldMain);
                if (op.removed != null) {
                    copy.removed = new ArrayList<>();
                    for (Fragment gone : op.removed) copy.removed.add(same(from, fresh, gone));
                }
                one.ops.add(copy);
            }
            stack.add(one);
            nextChange = Math.max(nextChange, one.id + 1);
        }
        main = same(from, fresh, from.main);
        next = from.next;
        kept = null;
    }

    private static Fragment same(Saved from, ArrayList<Fragment> fresh, Fragment old) { return old == null || !from.was.contains(old) ? null : fresh.get(from.was.indexOf(old)); }

    // ---- From a layout

    /** Makes what `<fragment>` stands for. Null if that is not one of ours. */
    View inflate(View above, Context context, AttributeSet attrs) {
        String name = attrs.getAttributeValue(null, "class");
        TypedArray look = context.obtainStyledAttributes(attrs, TAG);
        if (name == null) name = look.getString(0);
        int id = look.getResourceId(1, View.NO_ID), container = above == null ? 0 : above.getId();
        String tag = look.getString(2);
        look.recycle();
        if (name == null) return null;
        try {
            if (!Fragment.class.isAssignableFrom(Class.forName(name, false, context.getClassLoader()))) return null;
        } catch (ClassNotFoundException e) {
            return null;
        }
        if (container == View.NO_ID && id == View.NO_ID && tag == null) {
            throw new IllegalArgumentException(attrs.getPositionDescription() + ": Must specify unique android:id, android:tag, or have a parent with an id for " + name);
        }
        Fragment one = id != View.NO_ID ? findFragmentById(id) : null;
        if (one == null && tag != null) one = findFragmentByTag(tag);
        if (one == null && id == View.NO_ID && container != View.NO_ID && container != 0) one = findFragmentById(container);
        if (one != null && one.inLayout) throw new IllegalArgumentException(attrs.getPositionDescription() + ": Duplicate id 0x" + Integer.toHexString(id) + ", tag " + tag + " with another fragment for " + name);
        boolean fresh = one == null;
        if (fresh) {
            one = Fragment.instantiate(context, name, null);
            one.id = id != View.NO_ID ? id : container;
            one.container = container;
            one.tag = tag;
        }
        one.fromLayout = one.inLayout = true;
        one.manager = this;
        one.parent = parent;
        one.host = fresh ? null : one.host;
        one.onInflate(host, attrs, one.saved);
        if (fresh) add(one);
        move(one, Fragment.CREATED);
        if (one.view == null) {
            one.makeView(null);
            if (one.view != null) {
                if (one.hidden) one.view.setVisibility(View.GONE);
                one.onViewCreated(one.view, one.saved);
                Fragment made = one;
                tell(call -> call.onFragmentViewCreated(this, made, made.view, made.saved));
            }
        }
        if (one.view == null) throw new IllegalStateException("Fragment " + name + " did not create a view.");
        if (id != View.NO_ID) one.view.setId(id);
        if (one.view.getTag() == null) one.view.setTag(tag);
        move(one, goal(one));
        return one.view;
    }

    // ---- Menus and other news

    private static boolean shows(Fragment one) { return !one.hidden && one.menus && one.menuVisible; }

    boolean createMenu(Menu menu, MenuInflater inflater) {
        boolean out = false;
        for (Fragment one : new ArrayList<>(added)) {
            if (one.hidden || one.state < Fragment.CREATED) continue;
            if (shows(one)) {
                out = true;
                one.onCreateOptionsMenu(menu, inflater);
            }
            if (one.children() != null) out |= one.children().createMenu(menu, inflater);
        }
        return out;
    }

    boolean prepareMenu(Menu menu) {
        boolean out = false;
        for (Fragment one : new ArrayList<>(added)) {
            if (one.hidden) continue;
            if (shows(one)) {
                out = true;
                one.onPrepareOptionsMenu(menu);
            }
            if (one.children() != null) out |= one.children().prepareMenu(menu);
        }
        return out;
    }

    boolean menuItem(MenuItem item) {
        for (Fragment one : new ArrayList<>(added)) {
            if (one.hidden) continue;
            if (shows(one) && one.onOptionsItemSelected(item) || one.children() != null && one.children().menuItem(item)) return true;
        }
        return false;
    }

    boolean contextItem(MenuItem item) {
        for (Fragment one : new ArrayList<>(added)) {
            if (!one.hidden && (one.onContextItemSelected(item) || one.children() != null && one.children().contextItem(item))) return true;
        }
        return false;
    }

    void menuClosed(Menu menu) {
        for (Fragment one : new ArrayList<>(added)) {
            if (one.hidden) continue;
            if (shows(one)) one.onOptionsMenuClosed(menu);
            if (one.children() != null) one.children().menuClosed(menu);
        }
    }

    private void all(Consumer<Fragment> call, Consumer<Fragments> below) {
        for (Fragment one : new ArrayList<>(added)) {
            call.accept(one);
            if (one.children() != null) below.accept(one.children());
        }
    }

    void configurationChanged(Configuration now) { all(one -> one.onConfigurationChanged(now), one -> one.configurationChanged(now)); }
    void lowMemory() { all(Fragment::onLowMemory, Fragments::lowMemory); }
    void trimMemory(int level) { all(one -> one.onTrimMemory(level), one -> one.trimMemory(level)); }

    public void dump(String prefix, FileDescriptor file, PrintWriter out, String[] args) {
        if (!active.isEmpty()) out.println(prefix + "Active Fragments in " + Integer.toHexString(System.identityHashCode(this)) + ":");
        for (Fragment one : active) one.dump(prefix + "  ", file, out, args);
        for (Change one : stack) out.println(prefix + "  " + one);
    }
}
