// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public class Proxy {
    public enum Type { DIRECT, HTTP, SOCKS }

    public static final Proxy NO_PROXY = new Proxy();

    private final Type type;
    private final SocketAddress address;

    private Proxy() {
        type = Type.DIRECT;
        address = null;
    }

    public Proxy(Type type, SocketAddress address) {
        if (type == Type.DIRECT || !(address instanceof InetSocketAddress)) throw new IllegalArgumentException("type " + type + " is not compatible with address " + address);
        this.type = type;
        this.address = address;
    }

    public Type type() { return type; }
    public SocketAddress address() { return address; }
    public final int hashCode() { return type.hashCode() + (address == null ? 0 : address.hashCode()); }
    public final boolean equals(Object other) { return other instanceof Proxy && ((Proxy) other).type == type && java.util.Objects.equals(((Proxy) other).address, address); }
    public String toString() { return address == null ? type.toString() : type + " @ " + address; }
}
