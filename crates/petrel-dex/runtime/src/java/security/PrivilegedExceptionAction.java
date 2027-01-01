// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

public interface PrivilegedExceptionAction<T> {
    T run() throws Exception;
}
