// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

/** Nobody else changes the files of an app. */
public abstract class FileObserver {
    public static final int CREATE = 256, DELETE = 512, MODIFY = 2, CLOSE_WRITE = 8, ALL_EVENTS = 4095;

    public FileObserver(String path) {}

    public FileObserver(String path, int mask) {}

    public abstract void onEvent(int event, String path);
    public void startWatching() {}
    public void stopWatching() {}
}
