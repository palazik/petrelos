// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

/** Hears how something ended that took a while. */
public interface OutcomeReceiver<R, E extends Throwable> {
    void onResult(R result);
    default void onError(E error) {}
}
