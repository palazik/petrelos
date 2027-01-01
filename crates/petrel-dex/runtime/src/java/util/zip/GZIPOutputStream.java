// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.IOException;
import java.io.OutputStream;

public class GZIPOutputStream extends DeflaterOutputStream {
    protected CRC32 crc = new CRC32();

    public GZIPOutputStream(OutputStream out) throws IOException { this(out, 512, false); }
    public GZIPOutputStream(OutputStream out, boolean sync) throws IOException { this(out, 512, sync); }
    public GZIPOutputStream(OutputStream out, int size) throws IOException { this(out, size, false); }

    public GZIPOutputStream(OutputStream out, int size, boolean sync) throws IOException {
        super(out, new Deflater(Deflater.DEFAULT_COMPRESSION, true), size, sync);
        out.write(new byte[] {31, (byte) 139, 8, 0, 0, 0, 0, 0, 0, 0});
    }

    public synchronized void write(byte[] bytes, int start, int count) throws IOException {
        super.write(bytes, start, count);
        crc.update(bytes, start, count);
    }

    public void finish() throws IOException {
        if (def.finished()) return;
        super.finish();
        long sum = crc.getValue(), size = def.getBytesRead();
        for (int i = 0; i < 4; i++) out.write((int) (sum >> 8 * i));
        for (int i = 0; i < 4; i++) out.write((int) (size >> 8 * i));
    }
}
