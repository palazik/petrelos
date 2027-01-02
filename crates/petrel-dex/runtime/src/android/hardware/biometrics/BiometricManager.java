// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware.biometrics;

/** There is no sensor for fingers or faces yet, and no lock that an app could ask for. */
public class BiometricManager {
    public static final int BIOMETRIC_SUCCESS = 0, BIOMETRIC_ERROR_HW_UNAVAILABLE = 1, BIOMETRIC_ERROR_NONE_ENROLLED = 11,
        BIOMETRIC_ERROR_NO_HARDWARE = 12, BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED = 15;

    public interface Authenticators {
        int BIOMETRIC_STRONG = 15, BIOMETRIC_WEAK = 255, DEVICE_CREDENTIAL = 32768;
    }

    /** What to call the way in. There is none, so it has no name either. */
    public static class Strings {
        Strings() {}
        public CharSequence getButtonLabel() { return null; }
        public CharSequence getPromptMessage() { return null; }
        public CharSequence getSettingName() { return null; }
    }

    private BiometricManager() {}

    /** Only the two kinds of sensors and the lock of the phone may be asked for. */
    static void check(int ways) {
        int sensor = ways & ~Authenticators.DEVICE_CREDENTIAL;
        if (sensor != 0 && sensor != Authenticators.BIOMETRIC_STRONG && sensor != Authenticators.BIOMETRIC_WEAK) throw new IllegalArgumentException("Unsupported authenticators: " + ways);
    }

    public int canAuthenticate() { return BIOMETRIC_ERROR_NO_HARDWARE; }

    public int canAuthenticate(int ways) {
        check(ways);
        return (ways & Authenticators.DEVICE_CREDENTIAL) != 0 ? BIOMETRIC_ERROR_NONE_ENROLLED : BIOMETRIC_ERROR_NO_HARDWARE;
    }

    public long getLastAuthenticationTime(int ways) { check(ways); return -1; }
    public Strings getStrings(int ways) { check(ways); return new Strings(); }
}
