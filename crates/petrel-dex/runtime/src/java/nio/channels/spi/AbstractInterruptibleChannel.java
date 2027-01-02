// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels.spi;

import java.io.IOException;

public abstract class AbstractInterruptibleChannel implements java.nio.channels.InterruptibleChannel {
    private boolean closed;

    protected AbstractInterruptibleChannel() {}

    protected abstract void implCloseChannel() throws IOException;
    public final boolean isOpen() { return !closed; }

    public final void close() throws IOException {
        if (closed) return;
        closed = true;
        implCloseChannel();
    }
    protected final void begin() {}
    protected final void end(boolean done) throws java.nio.channels.AsynchronousCloseException { if (!done && closed) throw new java.nio.channels.AsynchronousCloseException(); }
}
