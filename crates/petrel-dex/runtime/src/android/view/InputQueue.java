// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

public final class InputQueue {
    public interface Callback {
        void onInputQueueCreated(InputQueue queue);
        void onInputQueueDestroyed(InputQueue queue);
    }
    private InputQueue() {}
}
