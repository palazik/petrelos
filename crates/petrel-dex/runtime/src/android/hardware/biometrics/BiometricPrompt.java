// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware.biometrics;

import android.content.Context;
import android.content.DialogInterface;
import android.os.CancellationSignal;
import android.text.TextUtils;
import java.security.Signature;
import java.util.concurrent.Executor;
import javax.crypto.Cipher;
import javax.crypto.Mac;

/** Asks for a finger or a face. Without a sensor the answer is always that there is none. */
public class BiometricPrompt {
    public static final int BIOMETRIC_ACQUIRED_GOOD = 0, BIOMETRIC_ACQUIRED_PARTIAL = 1, BIOMETRIC_ACQUIRED_INSUFFICIENT = 2,
        BIOMETRIC_ACQUIRED_IMAGER_DIRTY = 3, BIOMETRIC_ACQUIRED_TOO_SLOW = 4, BIOMETRIC_ACQUIRED_TOO_FAST = 5,
        BIOMETRIC_ERROR_HW_UNAVAILABLE = 1, BIOMETRIC_ERROR_UNABLE_TO_PROCESS = 2, BIOMETRIC_ERROR_TIMEOUT = 3,
        BIOMETRIC_ERROR_NO_SPACE = 4, BIOMETRIC_ERROR_CANCELED = 5, BIOMETRIC_ERROR_LOCKOUT = 7, BIOMETRIC_ERROR_VENDOR = 8,
        BIOMETRIC_ERROR_LOCKOUT_PERMANENT = 9, BIOMETRIC_ERROR_USER_CANCELED = 10, BIOMETRIC_ERROR_NO_BIOMETRICS = 11,
        BIOMETRIC_ERROR_HW_NOT_PRESENT = 12, BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL = 14, BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED = 15,
        AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL = 1, AUTHENTICATION_RESULT_TYPE_BIOMETRIC = 2;

    public static final class CryptoObject {
        private final Object what;
        public CryptoObject(Signature what) { this.what = what; }
        public CryptoObject(Cipher what) { this.what = what; }
        public CryptoObject(Mac what) { this.what = what; }
        public Signature getSignature() { return what instanceof Signature ? (Signature) what : null; }
        public Cipher getCipher() { return what instanceof Cipher ? (Cipher) what : null; }
        public Mac getMac() { return what instanceof Mac ? (Mac) what : null; }
    }

    /** Never made here, since nobody can show who they are. */
    public static class AuthenticationResult {
        private final CryptoObject crypto;
        private final int type;
        AuthenticationResult(CryptoObject crypto, int type) { this.crypto = crypto; this.type = type; }
        public CryptoObject getCryptoObject() { return crypto; }
        public int getAuthenticationType() { return type; }
    }

    public abstract static class AuthenticationCallback {
        public void onAuthenticationError(int code, CharSequence text) {}
        public void onAuthenticationHelp(int code, CharSequence text) {}
        public void onAuthenticationSucceeded(AuthenticationResult result) {}
        public void onAuthenticationFailed() {}
    }

    public static class Builder {
        private CharSequence title, subtitle, description, negative;
        private boolean confirm = true, credential;
        private int ways;

        public Builder(Context context) {}
        public Builder setTitle(CharSequence title) { this.title = title; return this; }
        public Builder setSubtitle(CharSequence subtitle) { this.subtitle = subtitle; return this; }
        public Builder setDescription(CharSequence description) { this.description = description; return this; }
        public Builder setConfirmationRequired(boolean on) { confirm = on; return this; }
        public Builder setDeviceCredentialAllowed(boolean on) { credential = on; return this; }
        public Builder setAllowedAuthenticators(int ways) { this.ways = ways; return this; }

        public Builder setNegativeButton(CharSequence text, Executor on, DialogInterface.OnClickListener then) {
            if (TextUtils.isEmpty(text)) throw new IllegalArgumentException("Text must be set and non-empty");
            if (on == null) throw new IllegalArgumentException("Executor must not be null");
            if (then == null) throw new IllegalArgumentException("Listener must not be null");
            negative = text;
            return this;
        }

        public BiometricPrompt build() {
            if (TextUtils.isEmpty(title)) throw new IllegalArgumentException("Title must be set and non-empty");
            BiometricManager.check(ways);
            boolean lock = credential || (ways & BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0;
            if (TextUtils.isEmpty(negative) && !lock) throw new IllegalArgumentException("Negative text must be set and non-empty");
            if (!TextUtils.isEmpty(negative) && lock) throw new IllegalArgumentException("Can't have both negative button behavior and device credential enabled");
            return new BiometricPrompt(this, lock);
        }
    }

    private final Builder from;
    private final boolean lock;

    private BiometricPrompt(Builder from, boolean lock) { this.from = from; this.lock = lock; }
    public CharSequence getTitle() { return from.title; }
    public CharSequence getSubtitle() { return from.subtitle; }
    public CharSequence getDescription() { return from.description; }
    public CharSequence getNegativeButtonText() { return from.negative; }
    public boolean isConfirmationRequired() { return from.confirm; }
    public int getAllowedAuthenticators() { return from.ways; }

    public void authenticate(CryptoObject crypto, CancellationSignal cancel, Executor on, AuthenticationCallback then) {
        if (crypto == null) throw new IllegalArgumentException("Must supply a crypto object");
        authenticate(cancel, on, then);
    }

    public void authenticate(CancellationSignal cancel, Executor on, AuthenticationCallback then) {
        if (cancel == null) throw new IllegalArgumentException("Must supply a cancellation signal");
        if (on == null) throw new IllegalArgumentException("Must supply an executor");
        if (then == null) throw new IllegalArgumentException("Must supply a callback");
        if (cancel.isCanceled()) return;
        on.execute(() -> {
            if (lock) then.onAuthenticationError(BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL, "No PIN, pattern or password is set.");
            else then.onAuthenticationError(BIOMETRIC_ERROR_HW_NOT_PRESENT, "There is no sensor for this here.");
        });
    }
}
