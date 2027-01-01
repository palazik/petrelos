// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

import java.nio.charset.Charset;

public class InputStreamReader extends Reader {
    private InputStream in;
    private final Charset charset;
    private final byte[] bytes = new byte[8192];
    /** Bytes of a letter that is not complete yet. */
    private int left;
    private String text = "";
    private int at;
    private boolean started;

    public InputStreamReader(InputStream in) {
        this(in, Charset.defaultCharset());
    }

    public InputStreamReader(InputStream in, String charset) throws UnsupportedEncodingException {
        this(in, Charset.named(charset));
    }

    public InputStreamReader(InputStream in, Charset charset) {
        this.in = java.util.Objects.requireNonNull(in);
        this.charset = charset;
    }

    public InputStreamReader(InputStream in, java.nio.charset.CharsetDecoder decoder) {
        this(in, decoder.charset());
    }

    public String getEncoding() { return charset.name(); }

    private boolean fill() throws IOException {
        if (in == null) throw new IOException("Stream closed");
        while (at >= text.length()) {
            int n = in.read(bytes, left, bytes.length - left);
            if (n < 0 && left == 0) return false;
            int size = left + Math.max(0, n);
            int whole = n < 0 ? size : charset.petrelWhole(bytes, size);
            text = new String(bytes, 0, whole, charset);
            if (!started && text.startsWith("\ufeff") && charset.name().equals("UTF-16")) text = text.substring(1);
            started = true;
            at = 0;
            left = size - whole;
            System.arraycopy(bytes, whole, bytes, 0, left);
        }
        return true;
    }

    public int read(char[] out, int start, int count) throws IOException {
        petrel.Files.check(out.length, start, count);
        if (count == 0) return 0;
        if (!fill()) return -1;
        int n = Math.min(count, text.length() - at);
        text.getChars(at, at + n, out, start);
        at += n;
        return n;
    }

    public int read() throws IOException { return fill() ? text.charAt(at++) : -1; }
    public boolean ready() throws IOException { return at < text.length() || in.available() > 0; }

    public void close() throws IOException {
        if (in != null) in.close();
        in = null;
    }
}
