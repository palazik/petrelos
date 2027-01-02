// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.autofill;

import android.content.ComponentName;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;

/** Nothing here fills in forms, and apps are told so. */
public final class AutofillManager {
    public static final String EXTRA_ASSIST_STRUCTURE = "android.view.autofill.extra.ASSIST_STRUCTURE", EXTRA_AUTHENTICATION_RESULT = "android.view.autofill.extra.AUTHENTICATION_RESULT",
        EXTRA_CLIENT_STATE = "android.view.autofill.extra.CLIENT_STATE";

    AutofillManager() {}

    public abstract static class AutofillCallback {
        public static final int EVENT_INPUT_SHOWN = 1, EVENT_INPUT_HIDDEN = 2, EVENT_INPUT_UNAVAILABLE = 3;
        public void onAutofillEvent(View view, int event) {}
        public void onAutofillEvent(View view, int id, int event) {}
    }

    public boolean isEnabled() { return false; }
    public boolean isAutofillSupported() { return false; }
    public boolean hasEnabledAutofillServices() { return false; }
    public ComponentName getAutofillServiceComponentName() { return null; }
    public boolean isFieldClassificationEnabled() { return false; }
    public AutofillId getNextAutofillId() { return new AutofillId(View.generateViewId()); }
    public void requestAutofill(View view) {}
    public void requestAutofill(View view, int id, Rect bounds) {}
    public void notifyViewEntered(View view) {}
    public void notifyViewEntered(View view, int id, Rect bounds) {}
    public void notifyViewExited(View view) {}
    public void notifyViewExited(View view, int id) {}
    public void notifyViewVisibilityChanged(View view, boolean visible) {}
    public void notifyViewVisibilityChanged(View view, int id, boolean visible) {}
    public void notifyValueChanged(View view) {}
    public void notifyValueChanged(View view, int id, AutofillValue value) {}
    public void notifyViewClicked(View view) {}
    public void notifyViewClicked(View view, int id) {}
    public boolean showAutofillDialog(View view) { return false; }
    public boolean showAutofillDialog(View view, int id) { return false; }
    public void commit() {}
    public void cancel() {}
    public void disableAutofillServices() {}
    public void registerCallback(AutofillCallback callback) {}
    public void unregisterCallback(AutofillCallback callback) {}
}
