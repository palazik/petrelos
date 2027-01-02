// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public interface SocketOption<T> {
    String name();
    Class<T> type();
}
