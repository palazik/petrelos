// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public final class Inet6Address extends InetAddress {
    Inet6Address(String name, byte[] bytes) { super(name, bytes); }
    public boolean isIPv4CompatibleAddress() { return false; }
    public int getScopeId() { return 0; }
}
