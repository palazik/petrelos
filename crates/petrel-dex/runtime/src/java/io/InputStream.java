// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public abstract class InputStream implements Closeable {
    public abstract int read() throws IOException;

    public int read(byte[] out) throws IOException {
        return read(out, 0, out.length);
    }

    public int read(byte[] out, int start, int count) throws IOException {
        petrel.Files.check(out.length, start, count);
        if (count == 0) return 0;
        int first = read();
        if (first < 0) return -1;
        out[start] = (byte) first;
        int done = 1;
        while (done < count) {
            int next = read();
            if (next < 0) break;
            out[start + done++] = (byte) next;
        }
        return done;
    }

    public byte[] readAllBytes() throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        transferTo(all);
        return all.toByteArray();
    }

    public long transferTo(OutputStream out) throws IOException {
        byte[] part = new byte[8192];
        long sum = 0;
        for (int n; (n = read(part)) >= 0; sum += n) out.write(part, 0, n);
        return sum;
    }

    public long skip(long count) throws IOException {
        byte[] part = new byte[(int) Math.max(0, Math.min(count, 4096))];
        long done = 0;
        while (done < count) {
            int n = read(part, 0, (int) Math.min(part.length, count - done));
            if (n < 0) break;
            done += n;
        }
        return done;
    }

    public int available() throws IOException { return 0; }
    public void close() throws IOException {}
    public void mark(int limit) {}
    public boolean markSupported() { return false; }

    public void reset() throws IOException {
        throw new IOException("mark/reset not supported");
    }
}
