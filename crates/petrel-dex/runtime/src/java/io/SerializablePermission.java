// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public final class SerializablePermission extends java.security.BasicPermission {
    public SerializablePermission(String name) { super(name); }
    public SerializablePermission(String name, String actions) { super(name, actions); }
}
