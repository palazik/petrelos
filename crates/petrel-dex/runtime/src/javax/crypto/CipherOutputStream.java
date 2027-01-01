// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto;

import java.io.IOException;
import java.io.OutputStream;

public class CipherOutputStream extends java.io.FilterOutputStream {
    private final Cipher cipher;
    private boolean closed;
    public CipherOutputStream(OutputStream out, Cipher cipher) { super(out); this.cipher = cipher; }
    public void write(int one) throws IOException { write(new byte[] {(byte) one}, 0, 1); }
    public void write(byte[] bytes) throws IOException { write(bytes, 0, bytes.length); }

    public void write(byte[] bytes, int from, int count) throws IOException {
        byte[] made = cipher.update(bytes, from, count);
        if (made != null) out.write(made);
    }

    public void close() throws IOException {
        if (closed) return;
        closed = true;
        try {
            out.write(cipher.doFinal());
        } catch (java.security.GeneralSecurityException e) {
            throw new IOException(e);
        }
        out.close();
    }
}
