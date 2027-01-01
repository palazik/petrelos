// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public class ThreadGroup {
    private final String name;

    public ThreadGroup(String name) {
        this.name = name;
    }

    public final String getName() { return name; }
    public int activeCount() { return 1; }
}
