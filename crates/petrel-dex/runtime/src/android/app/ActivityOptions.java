// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.Pair;
import android.view.View;

/** How an activity comes. All of them come the same way here. */
public class ActivityOptions {
    public static final String EXTRA_USAGE_TIME_REPORT = "android.activity.usage_time", EXTRA_USAGE_TIME_REPORT_PACKAGES = "android.usage_time_packages";
    public static final int MODE_BACKGROUND_ACTIVITY_START_SYSTEM_DEFINED = 0, MODE_BACKGROUND_ACTIVITY_START_ALLOWED = 1, MODE_BACKGROUND_ACTIVITY_START_DENIED = 2;
    private static final String BOUNDS = "android:activity.launchBounds", DISPLAY = "android.activity.launchDisplayId";

    private Rect bounds;
    private int display = -1;

    private ActivityOptions() {}

    public static ActivityOptions fromBundle(Bundle from) {
        if (from == null) return null;
        ActivityOptions out = new ActivityOptions();
        out.bounds = from.getParcelable(BOUNDS);
        out.display = from.getInt(DISPLAY, -1);
        return out;
    }

    public static ActivityOptions makeBasic() { return new ActivityOptions(); }
    public static ActivityOptions makeCustomAnimation(Context context, int enter, int exit) { return new ActivityOptions(); }
    public static ActivityOptions makeCustomAnimation(Context context, int enter, int exit, int color) { return new ActivityOptions(); }
    public static ActivityOptions makeScaleUpAnimation(View source, int x, int y, int width, int height) { return new ActivityOptions(); }
    public static ActivityOptions makeClipRevealAnimation(View source, int x, int y, int width, int height) { return new ActivityOptions(); }
    public static ActivityOptions makeThumbnailScaleUpAnimation(View source, Bitmap picture, int x, int y) { return new ActivityOptions(); }
    public static ActivityOptions makeSceneTransitionAnimation(Activity activity, View shared, String name) { return new ActivityOptions(); }
    @SafeVarargs public static ActivityOptions makeSceneTransitionAnimation(Activity activity, Pair<View, String>... shared) { return new ActivityOptions(); }
    public static ActivityOptions makeTaskLaunchBehind() { return new ActivityOptions(); }

    public Rect getLaunchBounds() { return bounds; }

    public ActivityOptions setLaunchBounds(Rect bounds) {
        this.bounds = bounds == null ? null : new Rect(bounds);
        return this;
    }

    public int getLaunchDisplayId() { return display; }

    public ActivityOptions setLaunchDisplayId(int id) {
        display = id;
        return this;
    }

    public ActivityOptions setLockTaskEnabled(boolean on) { return this; }
    public boolean getLockTaskMode() { return false; }
    public ActivityOptions setAppVerificationBundle(Bundle bundle) { return this; }
    public ActivityOptions setShareIdentityEnabled(boolean on) { return this; }
    public ActivityOptions setSplashScreenStyle(int style) { return this; }
    public ActivityOptions setPendingIntentBackgroundActivityStartMode(int mode) { return this; }
    public int getPendingIntentBackgroundActivityStartMode() { return 0; }
    public void update(ActivityOptions other) { if (other.bounds != null) bounds = other.bounds; }
    public void requestUsageTimeReport(PendingIntent receiver) {}

    public Bundle toBundle() {
        Bundle out = new Bundle();
        if (bounds != null) out.putParcelable(BOUNDS, bounds);
        if (display >= 0) out.putInt(DISPLAY, display);
        return out;
    }
}
