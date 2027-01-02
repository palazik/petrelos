// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

/** Only for those that bring a kind of connection of their own, which cannot be used here. */
public abstract class SocketImpl {
    protected java.io.FileDescriptor fd;
    protected InetAddress address;
    protected int port, localport;
    public SocketImpl() {}
}
