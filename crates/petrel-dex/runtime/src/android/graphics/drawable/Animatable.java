// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

public interface Animatable {
    void start();
    void stop();
    boolean isRunning();
}
