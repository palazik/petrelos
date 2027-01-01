// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

public class GZIPInputStream extends InflaterInputStream {
    public GZIPInputStream(InputStream in) throws IOException {
        super(in, new Inflater(true));
        int[] head = new int[10];
        for (int i = 0; i < 10; i++) head[i] = some();
        if (head[0] != 0x1f || head[1] != 0x8b) throw new ZipException("Not in GZIP format");
        if ((head[3] & 4) != 0) for (int n = some() | some() << 8; n > 0; n--) some();
        for (int bit = 8; bit <= 16; bit *= 2) if ((head[3] & bit) != 0) while (some() != 0) {}
        if ((head[3] & 2) != 0) for (int i = 0; i < 2; i++) some();
    }

    public GZIPInputStream(InputStream in, int size) throws IOException {
        this(in);
    }

    private int some() throws IOException {
        int value = in.read();
        if (value < 0) throw new EOFException();
        return value;
    }
}
