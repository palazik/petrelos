// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;

public final class Channels {
    private Channels() {}

    public static ReadableByteChannel newChannel(final InputStream in) {
        return new ReadableByteChannel() {
            private boolean closed;

            public int read(ByteBuffer out) throws IOException {
                byte[] part = new byte[out.remaining()];
                int n = in.read(part);
                if (n > 0) out.put(part, 0, n);
                return n;
            }

            public boolean isOpen() { return !closed; }

            public void close() throws IOException {
                closed = true;
                in.close();
            }
        };
    }

    public static WritableByteChannel newChannel(final OutputStream out) {
        return new WritableByteChannel() {
            private boolean closed;

            public int write(ByteBuffer in) throws IOException {
                byte[] part = new byte[in.remaining()];
                in.get(part);
                out.write(part);
                return part.length;
            }

            public boolean isOpen() { return !closed; }

            public void close() throws IOException {
                closed = true;
                out.close();
            }
        };
    }
    public static InputStream newInputStream(ReadableByteChannel in) {
        java.util.Objects.requireNonNull(in, "ch");
        return new InputStream() {
            public int read() throws IOException {
                byte[] one = new byte[1];
                return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
            }

            public int read(byte[] out, int at, int length) throws IOException { return length == 0 ? 0 : in.read(ByteBuffer.wrap(out, at, length)); }
            public int available() throws IOException { return in instanceof SeekableByteChannel ? (int) Math.max(0, Math.min(Integer.MAX_VALUE, ((SeekableByteChannel) in).size() - ((SeekableByteChannel) in).position())) : 0; }
            public void close() throws IOException { in.close(); }
        };
    }

    public static OutputStream newOutputStream(WritableByteChannel out) {
        java.util.Objects.requireNonNull(out, "ch");
        return new OutputStream() {
            public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }

            public void write(byte[] data, int at, int length) throws IOException {
                ByteBuffer part = ByteBuffer.wrap(data, at, length);
                while (part.hasRemaining()) out.write(part);
            }

            public void close() throws IOException { out.close(); }
        };
    }

    public static java.io.Reader newReader(ReadableByteChannel in, java.nio.charset.CharsetDecoder decoder, int size) { return new java.io.InputStreamReader(newInputStream(in), decoder); }
    public static java.io.Reader newReader(ReadableByteChannel in, String charset) { return newReader(in, java.nio.charset.Charset.forName(charset)); }
    public static java.io.Reader newReader(ReadableByteChannel in, java.nio.charset.Charset charset) { return new java.io.InputStreamReader(newInputStream(in), charset); }
    public static java.io.Writer newWriter(WritableByteChannel out, java.nio.charset.CharsetEncoder encoder, int size) { return new java.io.OutputStreamWriter(newOutputStream(out), encoder); }
    public static java.io.Writer newWriter(WritableByteChannel out, String charset) { return newWriter(out, java.nio.charset.Charset.forName(charset)); }
    public static java.io.Writer newWriter(WritableByteChannel out, java.nio.charset.Charset charset) { return new java.io.OutputStreamWriter(newOutputStream(out), charset); }
}
