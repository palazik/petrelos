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

    public static VibrationEffect createWaveform(long[] times, int[] strengths, int repeat) {
        long sum = 0;
        for (int i = 0; i < times.length; i++) if (strengths[i] != 0) sum += times[i];
        return new VibrationEffect(sum);
    }

    public static Composition startComposition() { return new Composition(); }

    /** Short pulses after each other. The motor here only knows for how long it runs. */
    public static final class Composition {
        public static final int PRIMITIVE_CLICK = 1, PRIMITIVE_THUD = 2, PRIMITIVE_SPIN = 3, PRIMITIVE_QUICK_RISE = 4, PRIMITIVE_SLOW_RISE = 5, PRIMITIVE_QUICK_FALL = 6, PRIMITIVE_TICK = 7, PRIMITIVE_LOW_TICK = 8;
        private long millis;

        public Composition addPrimitive(int kind) { return addPrimitive(kind, 1, 0); }
        public Composition addPrimitive(int kind, float scale) { return addPrimitive(kind, scale, 0); }

        public Composition addPrimitive(int kind, float scale, int delay) {
            millis += kind == PRIMITIVE_TICK || kind == PRIMITIVE_LOW_TICK ? 5 : kind == PRIMITIVE_CLICK ? 10 : 20;
            return this;
        }

        public VibrationEffect compose() {
            if (millis == 0) throw new IllegalStateException("Composition must have at least one element to compose.");
            return new VibrationEffect(millis);
        }
    }

    public static VibrationEffect createWaveform(long[] pattern, int repeat) {
        long sum = 0;
        for (int i = 1; i < pattern.length; i += 2) sum += pattern[i];
        return new VibrationEffect(sum);
    }
}
