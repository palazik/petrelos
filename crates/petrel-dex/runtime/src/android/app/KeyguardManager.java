// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Intent;

/** An app only runs while the phone is unlocked. */
public class KeyguardManager {
    public abstract static class KeyguardDismissCallback {
        public void onDismissError() {}
        public void onDismissSucceeded() {}
        public void onDismissCancelled() {}
    }

    public class KeyguardLock {
        private KeyguardLock() {}
        public void disableKeyguard() {}
        public void reenableKeyguard() {}
    }

    public interface OnKeyguardExitResult {
        void onKeyguardExitResult(boolean success);
    }

    private KeyguardManager() {}

    public Intent createConfirmDeviceCredentialIntent(CharSequence title, CharSequence description) { return null; }
    public KeyguardLock newKeyguardLock(String tag) { return new KeyguardLock(); }
    public boolean isKeyguardLocked() { return false; }
    public boolean isKeyguardSecure() { return false; }
    public boolean inKeyguardRestrictedInputMode() { return false; }
    public boolean isDeviceLocked() { return false; }
    public boolean isDeviceSecure() { return false; }
    public void requestDismissKeyguard(Activity activity, KeyguardDismissCallback callback) { if (callback != null) activity.runOnUiThread(callback::onDismissSucceeded); }
    public void exitKeyguardSecurely(OnKeyguardExitResult callback) { callback.onKeyguardExitResult(true); }
}
