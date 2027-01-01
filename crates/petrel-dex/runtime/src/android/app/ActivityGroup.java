// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.os.Bundle;

@Deprecated
public class ActivityGroup extends Activity {
    private static final String STATE = "android:states";
    protected LocalActivityManager mLocalActivityManager;

    public ActivityGroup() { this(true); }
    public ActivityGroup(boolean single) { mLocalActivityManager = new LocalActivityManager(this, single); }

    protected void onCreate(Bundle state) {
        super.onCreate(state);
        mLocalActivityManager.dispatchCreate(state == null ? null : state.getBundle(STATE));
    }

    protected void onResume() {
        super.onResume();
        mLocalActivityManager.dispatchResume();
    }

    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        Bundle own = mLocalActivityManager.saveInstanceState();
        if (own != null) out.putBundle(STATE, own);
    }

    protected void onPause() {
        super.onPause();
        mLocalActivityManager.dispatchPause(isFinishing());
    }

    protected void onStop() {
        super.onStop();
        mLocalActivityManager.dispatchStop();
    }

    protected void onDestroy() {
        super.onDestroy();
        mLocalActivityManager.dispatchDestroy(isFinishing());
    }

    public Activity getCurrentActivity() { return mLocalActivityManager.getCurrentActivity(); }
    public final LocalActivityManager getLocalActivityManager() { return mLocalActivityManager; }
}
