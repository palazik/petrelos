// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

public class CheckedInputStream extends FilterInputStream {
    private final Checksum sum;

    public CheckedInputStream(InputStream in, Checksum sum) {
        super(in);
        this.sum = sum;
    }

    public int read() throws IOException {
        int b = in.read();
        if (b >= 0) sum.update(b);
        return b;
    }

    public int read(byte[] out, int at, int length) throws IOException {
        int count = in.read(out, at, length);
        if (count > 0) sum.update(out, at, count);
        return count;
    }

    public long skip(long count) throws IOException {
        byte[] part = new byte[512];
        long done = 0;
        for (int got; done < count && (got = read(part, 0, (int) Math.min(part.length, count - done))) > 0; done += got) { }
        return done;
    }

    public Checksum getChecksum() { return sum; }
}
