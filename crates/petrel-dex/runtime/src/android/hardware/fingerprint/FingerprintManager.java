// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware.fingerprint;

import android.os.CancellationSignal;
import android.os.Handler;
import java.security.Signature;
import javax.crypto.Cipher;
import javax.crypto.Mac;

public class FingerprintManager {
    public static final int FINGERPRINT_ERROR_HW_UNAVAILABLE = 1, FINGERPRINT_ERROR_UNABLE_TO_PROCESS = 2,
        FINGERPRINT_ERROR_TIMEOUT = 3, FINGERPRINT_ERROR_NO_SPACE = 4, FINGERPRINT_ERROR_CANCELED = 5,
        FINGERPRINT_ERROR_UNABLE_TO_REMOVE = 6, FINGERPRINT_ERROR_LOCKOUT = 7, FINGERPRINT_ERROR_VENDOR = 8,
        FINGERPRINT_ERROR_LOCKOUT_PERMANENT = 9, FINGERPRINT_ERROR_USER_CANCELED = 10,
        FINGERPRINT_ERROR_NO_FINGERPRINTS = 11, FINGERPRINT_ERROR_HW_NOT_PRESENT = 12,
        FINGERPRINT_ERROR_NEGATIVE_BUTTON = 13, FINGERPRINT_ERROR_UNKNOWN = 17, FINGERPRINT_ERROR_BAD_CALIBRATION = 18,
        FINGERPRINT_ERROR_VENDOR_BASE = 1000, FINGERPRINT_ACQUIRED_GOOD = 0, FINGERPRINT_ACQUIRED_PARTIAL = 1,
        FINGERPRINT_ACQUIRED_INSUFFICIENT = 2, FINGERPRINT_ACQUIRED_IMAGER_DIRTY = 3, FINGERPRINT_ACQUIRED_TOO_SLOW = 4,
        FINGERPRINT_ACQUIRED_TOO_FAST = 5, FINGERPRINT_ACQUIRED_VENDOR = 6, FINGERPRINT_ACQUIRED_START = 7,
        FINGERPRINT_ACQUIRED_UNKNOWN = 8, FINGERPRINT_ACQUIRED_IMMOBILE = 9, FINGERPRINT_ACQUIRED_TOO_BRIGHT = 10,
        FINGERPRINT_ACQUIRED_POWER_PRESSED = 11, FINGERPRINT_ACQUIRED_RE_ENROLL_OPTIONAL = 12,
        FINGERPRINT_ACQUIRED_RE_ENROLL_FORCED = 13, FINGERPRINT_ACQUIRED_VENDOR_BASE = 1000;
    public static final class CryptoObject {
        private final Object what;
        public CryptoObject(Signature what) { this.what = what; }
        public CryptoObject(Cipher what) { this.what = what; }
        public CryptoObject(Mac what) { this.what = what; }
        public Signature getSignature() { return what instanceof Signature ? (Signature) what : null; }
        public Cipher getCipher() { return what instanceof Cipher ? (Cipher) what : null; }
        public Mac getMac() { return what instanceof Mac ? (Mac) what : null; }
    }

    public static class AuthenticationResult {
        private final CryptoObject crypto;
        AuthenticationResult(CryptoObject crypto) { this.crypto = crypto; }
        public CryptoObject getCryptoObject() { return crypto; }
    }

    public abstract static class AuthenticationCallback {
        public void onAuthenticationError(int code, CharSequence text) {}
        public void onAuthenticationHelp(int code, CharSequence text) {}
        public void onAuthenticationSucceeded(AuthenticationResult result) {}
        public void onAuthenticationFailed() {}
    }

    FingerprintManager() {}
    public boolean isHardwareDetected() { return false; }
    public boolean hasEnrolledFingerprints() { return false; }
    public void authenticate(CryptoObject crypto, CancellationSignal cancel, int flags, AuthenticationCallback callback, Handler handler) {
        callback.onAuthenticationError(FINGERPRINT_ERROR_HW_UNAVAILABLE, "There is no fingerprint sensor here.");
    }
}
