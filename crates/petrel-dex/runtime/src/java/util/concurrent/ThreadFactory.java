// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public interface ThreadFactory {
    Thread newThread(Runnable task);
}
