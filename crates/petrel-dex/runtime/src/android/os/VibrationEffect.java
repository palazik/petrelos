// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class VibrationEffect {
    public static final int DEFAULT_AMPLITUDE = -1, EFFECT_CLICK = 0, EFFECT_DOUBLE_CLICK = 1, EFFECT_TICK = 2, EFFECT_HEAVY_CLICK = 5;
    final long millis;

    private VibrationEffect(long millis) {
        this.millis = millis;
    }

    public static VibrationEffect createOneShot(long millis, int strength) { return new VibrationEffect(millis); }
    public static VibrationEffect createPredefined(int kind) { return new VibrationEffect(kind == EFFECT_HEAVY_CLICK ? 20 : 10); }

    public static VibrationEffect createWaveform(long[] pattern, int repeat) {
        long sum = 0;
        for (int i = 1; i < pattern.length; i += 2) sum += pattern[i];
        return new VibrationEffect(sum);
    }
}
