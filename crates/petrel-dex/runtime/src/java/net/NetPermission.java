// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public final class NetPermission extends java.security.BasicPermission {
    public NetPermission(String name) { super(name); }
    public NetPermission(String name, String actions) { super(name, actions); }
}
