// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public interface SocketOptions {
    int TCP_NODELAY = 1;
    int IP_TOS = 3;
    int SO_REUSEADDR = 4;
    int SO_KEEPALIVE = 8;
    int SO_REUSEPORT = 14;
    int SO_BINDADDR = 15;
    int IP_MULTICAST_IF = 16;
    int IP_MULTICAST_LOOP = 18;
    int IP_MULTICAST_IF2 = 31;
    int SO_BROADCAST = 32;
    int SO_LINGER = 128;
    int SO_SNDBUF = 4097;
    int SO_RCVBUF = 4098;
    int SO_OOBINLINE = 4099;
    int SO_TIMEOUT = 4102;
    void setOption(int option, Object value) throws SocketException;
    Object getOption(int option) throws SocketException;
}
