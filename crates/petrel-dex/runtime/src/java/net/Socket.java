// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Apps have no net yet, and no connection comes about. */
public class Socket implements Closeable {
    private boolean closed;

    public Socket() {}
    public Socket(String host, int port) throws IOException { throw refused(); }

    static IOException refused() { return new IOException("Network is unreachable: PetrelOS gives apps no connection"); }

    public void connect(Object address) throws IOException { throw refused(); }
    public void connect(Object address, int timeout) throws IOException { throw refused(); }
    public InputStream getInputStream() throws IOException { throw new IOException("Socket is not connected"); }
    public OutputStream getOutputStream() throws IOException { throw new IOException("Socket is not connected"); }
    public void setSoTimeout(int timeout) {}
    public void setTcpNoDelay(boolean on) {}
    public void setKeepAlive(boolean on) {}
    public boolean isConnected() { return false; }
    public boolean isClosed() { return closed; }
    public void close() throws IOException { closed = true; }
}
