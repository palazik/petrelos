// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.locks;

public interface ReadWriteLock {
    Lock readLock();
    Lock writeLock();
}
