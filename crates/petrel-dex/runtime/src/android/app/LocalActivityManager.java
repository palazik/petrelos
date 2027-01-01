// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Window;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import petrel.Activities;

/** Activities inside of an activity. */
@Deprecated
public class LocalActivityManager {
    static final String WHO = "petrel:inside:";
    private static final int CREATED = 1, STARTED = 2, RESUMED = 3;

    private static final class One {
        String id;
        Intent intent;
        Activity activity;
        Bundle saved;
        int state;
    }

    private final Activity parent;
    private final boolean single;
    private final LinkedHashMap<String, One> all = new LinkedHashMap<>();
    private One now;
    /** What the parent is, and so what the children may be. */
    private int state = CREATED;
    private boolean finishing;

    public LocalActivityManager(Activity parent, boolean single) {
        this.parent = parent;
        this.single = single;
    }

    private void move(One one, int goal) {
        if (one.activity == null) {
            one.activity = Activities.inside(parent, one.id, one.intent, one.saved);
            one.state = CREATED;
            if (goal >= STARTED) {
                one.activity.petrelStart(false);
                one.activity.petrelStarted(one.saved);
                one.state = STARTED;
            }
            one.saved = null;
        }
        if (one.state < STARTED && goal >= STARTED) {
            one.activity.petrelStart(true);
            one.state = STARTED;
        }
        if (one.state < RESUMED && goal == RESUMED) {
            one.activity.petrelResume();
            one.state = RESUMED;
        }
        if (one.state == RESUMED && goal < RESUMED) {
            one.activity.petrelPause();
            one.state = STARTED;
        }
        if (one.state == STARTED && goal < STARTED) {
            one.activity.petrelStop();
            one.state = CREATED;
        }
    }

    public Window startActivity(String id, Intent intent) {
        One one = id == null ? null : all.get(id);
        if (one != null && one.intent != null && one.activity != null) {
            boolean same = one.intent.filterEquals(intent);
            if (!same || (intent.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0) {
                end(one);
                one = null;
            } else {
                one.intent = intent;
                one.activity.petrelIntent(intent);
            }
        }
        if (one == null) {
            one = new One();
            one.id = id == null ? "" + System.identityHashCode(one) : id;
            One old = all.get(one.id);
            if (old != null) one.saved = old.saved;
            all.put(one.id, one);
        }
        one.intent = intent;
        if (single && now != null && now != one && now.activity != null) move(now, Math.min(state, STARTED));
        now = one;
        move(one, state);
        return one.activity.getWindow();
    }

    private void end(One one) {
        if (one.activity == null) return;
        move(one, CREATED);
        one.activity.petrelDestroy();
        one.activity = null;
    }

    public Window destroyActivity(String id, boolean finish) {
        One one = all.get(id);
        if (one == null) return null;
        Window out = one.activity == null ? null : one.activity.getWindow();
        if (finish && one.activity != null) one.activity.petrelFinishing();
        end(one);
        if (finish) {
            all.remove(id);
            if (now == one) now = null;
        }
        return out;
    }

    public Activity getCurrentActivity() { return now == null ? null : now.activity; }
    public String getCurrentId() { return now == null ? null : now.id; }

    public Activity getActivity(String id) {
        One one = all.get(id);
        return one == null ? null : one.activity;
    }

    public void dispatchCreate(Bundle state) {
        if (state == null) return;
        for (String id : state.keySet()) {
            One one = all.get(id);
            if (one == null) {
                one = new One();
                one.id = id;
                all.put(id, one);
            }
            one.saved = state.getBundle(id);
        }
    }

    public Bundle saveInstanceState() {
        Bundle out = null;
        for (One one : all.values()) {
            if (out == null) out = new Bundle();
            Bundle saved = one.saved == null ? new Bundle() : one.saved;
            if (one.activity != null) one.activity.petrelSave(saved = new Bundle());
            out.putBundle(one.id, saved);
        }
        return out;
    }

    private void all(int goal) { for (One one : new ArrayList<>(all.values())) if (one.activity != null) move(one, goal); }

    public void dispatchResume() {
        state = RESUMED;
        if (!single) all(RESUMED);
        else if (now != null) move(now, RESUMED);
    }

    public void dispatchPause(boolean finishing) {
        this.finishing |= finishing;
        state = STARTED;
        for (One one : all.values()) if (one.state == RESUMED) move(one, STARTED);
    }

    public void dispatchStop() {
        state = CREATED;
        all(CREATED);
    }

    public java.util.HashMap<String, Object> dispatchRetainNonConfigurationInstance() { return null; }
    public void removeAllActivities() { dispatchDestroy(true); }

    public void dispatchDestroy(boolean finishing) {
        for (One one : new ArrayList<>(all.values())) {
            if ((finishing || this.finishing) && one.activity != null) one.activity.petrelFinishing();
            end(one);
        }
        all.clear();
        now = null;
    }
}
