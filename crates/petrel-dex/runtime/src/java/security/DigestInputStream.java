// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

import java.io.IOException;
import java.io.InputStream;

public class DigestInputStream extends java.io.FilterInputStream {
    protected MessageDigest digest;
    private boolean on = true;
    public DigestInputStream(InputStream in, MessageDigest digest) { super(in); this.digest = digest; }
    public MessageDigest getMessageDigest() { return digest; }
    public void setMessageDigest(MessageDigest digest) { this.digest = digest; }
    public void on(boolean on) { this.on = on; }

    public int read() throws IOException {
        int out = in.read();
        if (on && out >= 0) digest.update((byte) out);
        return out;
    }

    public int read(byte[] bytes, int start, int count) throws IOException {
        int out = in.read(bytes, start, count);
        if (on && out > 0) digest.update(bytes, start, out);
        return out;
    }
}
