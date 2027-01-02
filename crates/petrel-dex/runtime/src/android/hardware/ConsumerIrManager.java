// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware;

/** A lamp to speak to a television with. There is none. */
public final class ConsumerIrManager {
    ConsumerIrManager() {}
    public final class CarrierFrequencyRange {
        private final int least, most;
        public CarrierFrequencyRange(int least, int most) { this.least = least; this.most = most; }
        public int getMinFrequency() { return least; }
        public int getMaxFrequency() { return most; }
    }
    public boolean hasIrEmitter() { return false; }
    public void transmit(int frequency, int[] pattern) { throw new UnsupportedOperationException("IR emitter not available"); }
    public CarrierFrequencyRange[] getCarrierFrequencies() { throw new UnsupportedOperationException("IR emitter not available"); }
}
