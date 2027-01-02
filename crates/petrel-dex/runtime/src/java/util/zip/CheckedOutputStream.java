// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;

public class CheckedOutputStream extends FilterOutputStream {
    private final Checksum sum;

    public CheckedOutputStream(OutputStream out, Checksum sum) {
        super(out);
        this.sum = sum;
    }

    public void write(int b) throws IOException {
        out.write(b);
        sum.update(b);
    }

    public void write(byte[] data, int at, int length) throws IOException {
        out.write(data, at, length);
        sum.update(data, at, length);
    }

    public Checksum getChecksum() { return sum; }
}
