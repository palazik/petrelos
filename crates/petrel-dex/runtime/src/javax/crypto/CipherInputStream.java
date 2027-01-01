// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto;

import java.io.IOException;
import java.io.InputStream;

public class CipherInputStream extends java.io.FilterInputStream {
    private final Cipher cipher;
    private final byte[] raw = new byte[8192];
    private byte[] made = new byte[0];
    private int at;
    private boolean done;
    public CipherInputStream(InputStream in, Cipher cipher) { super(in); this.cipher = cipher; }

    private boolean fill() throws IOException {
        while (at == made.length) {
            if (done) return false;
            int count = in.read(raw);
            byte[] next;
            try {
                next = count < 0 ? cipher.doFinal() : cipher.update(raw, 0, count);
            } catch (java.security.GeneralSecurityException e) {
                done = true;
                throw new IOException(e);
            }
            done = count < 0;
            at = 0;
            made = next == null ? new byte[0] : next;
        }
        return true;
    }

    public int read() throws IOException { return fill() ? made[at++] & 255 : -1; }
    public int read(byte[] out) throws IOException { return read(out, 0, out.length); }

    public int read(byte[] out, int from, int count) throws IOException {
        if (count == 0) return 0;
        if (!fill()) return -1;
        int part = Math.min(count, made.length - at);
        System.arraycopy(made, at, out, from, part);
        at += part;
        return part;
    }

    public long skip(long count) { int part = (int) Math.min(count, made.length - at); at += part; return part; }
    public int available() { return made.length - at; }
    public boolean markSupported() { return false; }
}
