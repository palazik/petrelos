// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public interface Callable<V> {
    V call() throws Exception;
}
