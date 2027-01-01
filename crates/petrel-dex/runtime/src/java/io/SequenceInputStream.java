// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class SequenceInputStream extends InputStream {
    private InputStream now, next;

    public SequenceInputStream(InputStream first, InputStream second) {
        now = first;
        next = second;
    }

    public int read() throws IOException {
        int value = now.read();
        if (value >= 0 || next == null) return value;
        now = next;
        next = null;
        return now.read();
    }

    public void close() throws IOException {
        now.close();
        if (next != null) next.close();
    }
}
