// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

/** Sockets have no channels here. */
public abstract class SocketChannel implements Channel {
    protected SocketChannel() {}
    public static SocketChannel open() throws java.io.IOException { throw new java.io.IOException("Socket channels are not supported"); }
}
