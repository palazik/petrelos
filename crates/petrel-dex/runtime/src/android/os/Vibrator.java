// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class Vibrator {
    public static Vibrator petrelNew() { return new Vibrator(); }
    public boolean hasVibrator() { return true; }
    public boolean hasAmplitudeControl() { return false; }
    public void vibrate(long millis) { petrel.Host.vibrate(millis); }

    /** Every second number is a time of rest. Only the sum of the others is done. */
    public void vibrate(long[] pattern, int repeat) {
        long sum = 0;
        for (int i = 1; i < pattern.length; i += 2) sum += pattern[i];
        if (sum > 0) vibrate(sum);
    }

    public void vibrate(VibrationEffect effect) { vibrate(effect.millis); }
    public void vibrate(VibrationEffect effect, VibrationAttributes attributes) { vibrate(effect); }
    public void vibrate(VibrationEffect effect, android.media.AudioAttributes attributes) { vibrate(effect); }
    public int getId() { return 0; }
    public int areAllEffectsSupported(int... effects) { return 0; }
    public boolean areAllPrimitivesSupported(int... kinds) { return false; }
    public boolean[] arePrimitivesSupported(int... kinds) { return new boolean[kinds.length]; }
    public int[] getPrimitiveDurations(int... kinds) { return new int[kinds.length]; }
    public void cancel() {}
}
