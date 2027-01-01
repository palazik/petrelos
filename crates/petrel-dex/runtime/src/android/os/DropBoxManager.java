// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class DropBoxManager {
    public static final int IS_TEXT = 2;
    public void addText(String tag, String text) {}
    public void addData(String tag, byte[] data, int flags) {}
    public boolean isTagEnabled(String tag) { return false; }
}
