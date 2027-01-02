// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.util.HashMap;

/** What one thread writes and another one reads. The two ends are files with names of their own. */
public final class Pipes {
    public static final String PLACE = "pipe:";
    private static final int ROOM = 65536;
    private static final HashMap<String, Pipes> ALL = new HashMap<>();
    private static int count;

    private final byte[] ring = new byte[ROOM];
    private int from, held;
    private boolean readable = true, writable = true;

    private Pipes() {}

    /** The names of a new pipe's ends: where to read, and where to write. */
    public static synchronized String[] make() {
        Pipes made = new Pipes();
        String[] out = {PLACE + "r" + ++count, PLACE + "w" + count};
        for (String end : out) ALL.put(end, made);
        return out;
    }

    private static synchronized Pipes of(String end) throws IOException {
        Pipes out = ALL.get(end);
        if (out == null) throw new IOException("EBADF (Bad file descriptor)");
        return out;
    }

    private static boolean reads(String end) { return end.charAt(PLACE.length()) == 'r'; }

    static int read(String end, byte[] out, int start, int count) throws IOException { return of(end).take(out, start, count); }
    static void write(String end, byte[] bytes, int start, int count) throws IOException { of(end).put(bytes, start, count); }

    static void close(String end) {
        Pipes one;
        synchronized (Pipes.class) { one = ALL.remove(end); }
        if (one != null) one.end(reads(end));
    }

    private synchronized void end(boolean reader) {
        if (reader) readable = false;
        else writable = false;
        notifyAll();
    }

    private void pause() throws IOException {
        try {
            wait();
        } catch (InterruptedException e) {
            throw new java.io.InterruptedIOException();
        }
    }

    private synchronized int take(byte[] out, int start, int count) throws IOException {
        while (held == 0) {
            if (!writable) return -1;
            pause();
        }
        int n = Math.min(count, held), first = Math.min(n, ROOM - from);
        System.arraycopy(ring, from, out, start, first);
        System.arraycopy(ring, 0, out, start + first, n - first);
        from = (from + n) % ROOM;
        held -= n;
        notifyAll();
        return n;
    }

    private synchronized void put(byte[] bytes, int start, int count) throws IOException {
        while (count > 0) {
            while (held == ROOM && readable) pause();
            if (!readable) throw new IOException("write failed: EPIPE (Broken pipe)");
            int to = (from + held) % ROOM, n = Math.min(count, Math.min(ROOM - held, ROOM - to));
            System.arraycopy(bytes, start, ring, to, n);
            held += n;
            start += n;
            count -= n;
            notifyAll();
        }
    }
}
