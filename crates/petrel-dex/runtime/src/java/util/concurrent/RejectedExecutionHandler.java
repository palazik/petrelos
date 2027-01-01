// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public interface RejectedExecutionHandler {
    void rejectedExecution(Runnable task, ThreadPoolExecutor pool);
}
