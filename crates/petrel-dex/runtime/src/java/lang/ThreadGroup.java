// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public class ThreadGroup implements Thread.UncaughtExceptionHandler {
    private final String name;

    public ThreadGroup(String name) {
        this.name = name;
    }

    public final String getName() { return name; }
    public int activeCount() { return 1; }

    public void uncaughtException(Thread thread, Throwable error) {
        Thread.UncaughtExceptionHandler any = Thread.getDefaultUncaughtExceptionHandler();
        if (any != null) any.uncaughtException(thread, error);
        else petrel.Main.failed(error, false);
    }
}
