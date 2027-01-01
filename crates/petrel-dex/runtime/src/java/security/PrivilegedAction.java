// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

public interface PrivilegedAction<T> {
    T run();
}
