// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public interface Delayed extends Comparable<Delayed> {
    long getDelay(TimeUnit unit);
}
