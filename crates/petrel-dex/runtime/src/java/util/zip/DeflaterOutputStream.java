// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.zip;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;

public class DeflaterOutputStream extends FilterOutputStream {
    protected Deflater def;
    protected byte[] buf;
    private final boolean sync;
    private boolean closed;

    public DeflaterOutputStream(OutputStream out) { this(out, new Deflater(), 512, false); }
    public DeflaterOutputStream(OutputStream out, boolean sync) { this(out, new Deflater(), 512, sync); }
    public DeflaterOutputStream(OutputStream out, Deflater def) { this(out, def, 512, false); }
    public DeflaterOutputStream(OutputStream out, Deflater def, boolean sync) { this(out, def, 512, sync); }
    public DeflaterOutputStream(OutputStream out, Deflater def, int size) { this(out, def, size, false); }

    public DeflaterOutputStream(OutputStream out, Deflater def, int size, boolean sync) {
        super(out);
        if (size <= 0) throw new IllegalArgumentException("buffer size <= 0");
        this.def = def;
        this.sync = sync;
        buf = new byte[Math.max(size, 4096)];
    }

    public void write(int value) throws IOException { write(new byte[] {(byte) value}, 0, 1); }

    public void write(byte[] bytes, int start, int count) throws IOException {
        if (def.finished()) throw new IOException("write beyond end of stream");
        if (count == 0) return;
        def.setInput(bytes, start, count);
        while (!def.needsInput()) deflate();
    }

    protected void deflate() throws IOException {
        int count = def.deflate(buf, 0, buf.length);
        if (count > 0) out.write(buf, 0, count);
    }

    public void finish() throws IOException {
        if (def.finished()) return;
        def.finish();
        while (!def.finished()) deflate();
    }

    public void flush() throws IOException {
        if (sync && !def.finished()) {
            int count;
            do {
                count = def.deflate(buf, 0, buf.length, Deflater.SYNC_FLUSH);
                if (count > 0) out.write(buf, 0, count);
            } while (count == buf.length);
        }
        out.flush();
    }

    public void close() throws IOException {
        if (closed) return;
        closed = true;
        finish();
        out.close();
    }
}
