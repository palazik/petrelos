// SPDX-License-Identifier: GPL-3.0-or-later
package android.net.ssl;

import javax.net.ssl.SSLSocket;

/** Connections here start anew every time, so there are no tickets to go on with an old one. */
public class SSLSockets {
    private SSLSockets() {}
    public static boolean isSupportedSocket(SSLSocket socket) { if (socket == null) throw new NullPointerException("socket == null"); return false; }
    public static void setUseSessionTickets(SSLSocket socket, boolean on) { isSupportedSocket(socket); throw new IllegalArgumentException("Socket is not a supported socket."); }
}
