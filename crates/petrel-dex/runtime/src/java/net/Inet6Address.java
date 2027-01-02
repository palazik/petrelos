// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public final class Inet6Address extends InetAddress {
    Inet6Address(String name, byte[] bytes) { super(name, bytes); }
    public boolean isIPv4CompatibleAddress() {
        byte[] all = getAddress();
        for (int i = 0; i < 12; i++) if (all[i] != 0) return false;
        return true;
    }

    private static Inet6Address six(String host, byte[] address) throws UnknownHostException {
        if (address == null || address.length != 16) throw new UnknownHostException("addr is of illegal length");
        return new Inet6Address(host == null || host.isEmpty() ? null : host, address.clone());
    }

    public static Inet6Address getByAddress(String host, byte[] address, NetworkInterface scope) throws UnknownHostException { return six(host, address); }

    /** The number of a network, which apps are not told about, belongs to the address. */
    public static Inet6Address getByAddress(String host, byte[] address, int scope) throws UnknownHostException {
        Inet6Address out = six(host, address);
        out.scope = Math.max(scope, 0);
        out.scoped = scope >= 0;
        return out;
    }

    private int scope;
    private boolean scoped;
    public NetworkInterface getScopedInterface() { return null; }
    public String getHostAddress() { return scoped ? super.getHostAddress() + "%" + scope : super.getHostAddress(); }

    public int getScopeId() { return scope; }
}
