// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels.spi;

import java.io.IOException;

public abstract class AbstractInterruptibleChannel implements java.nio.channels.Channel {
    private boolean closed;

    protected AbstractInterruptibleChannel() {}

    protected abstract void implCloseChannel() throws IOException;
    public final boolean isOpen() { return !closed; }

    public final void close() throws IOException {
        if (closed) return;
        closed = true;
        implCloseChannel();
    }
}
