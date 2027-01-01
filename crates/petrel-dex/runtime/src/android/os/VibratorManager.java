// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.util.concurrent.Executor;

public class VibratorManager {
    private final Vibrator one = Vibrator.petrelNew();
    VibratorManager() {}
    public int[] getVibratorIds() { return new int[] {0}; }
    public Vibrator getVibrator(int id) { return one; }
    public Vibrator getDefaultVibrator() { return one; }
    public void cancel() { one.cancel(); }
}
