// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

public class InflaterInputStream extends FilterInputStream {
    protected Inflater inf;
    private boolean read;

    public InflaterInputStream(InputStream in) {
        this(in, new Inflater());
    }

    public InflaterInputStream(InputStream in, Inflater inflater) {
        super(in);
        inf = inflater;
    }

    public InflaterInputStream(InputStream in, Inflater inflater, int size) {
        this(in, inflater);
    }

    public int read() throws IOException {
        byte[] one = new byte[1];
        return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
    }

    public int read(byte[] out, int start, int count) throws IOException {
        if (!read) inf.setInput(in.readAllBytes());
        read = true;
        try {
            int n = inf.inflate(out, start, count);
            if (n == 0 && count > 0 && !inf.finished()) throw new java.io.EOFException("Unexpected end of ZLIB input stream");
            return n == 0 && count > 0 ? -1 : n;
        } catch (DataFormatException e) {
            throw new ZipException(e.getMessage());
        }
    }

    public int available() { return inf.finished() ? 0 : 1; }
}
