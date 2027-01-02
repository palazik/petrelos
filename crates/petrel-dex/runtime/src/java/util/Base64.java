// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;

/** Three bytes as four letters, and back. */
public class Base64 {
    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final byte[] LINE = {'\r', '\n'};
    private static final Encoder PLAIN = new Encoder(false, null, 0, true), URL = new Encoder(true, null, 0, true), MIME = new Encoder(false, LINE, 76, true);
    private static final Decoder FROM_PLAIN = new Decoder(false, false), FROM_URL = new Decoder(true, false), FROM_MIME = new Decoder(false, true);

    private Base64() {}

    public static Encoder getEncoder() { return PLAIN; }
    public static Encoder getUrlEncoder() { return URL; }
    public static Encoder getMimeEncoder() { return MIME; }
    public static Decoder getDecoder() { return FROM_PLAIN; }
    public static Decoder getUrlDecoder() { return FROM_URL; }
    public static Decoder getMimeDecoder() { return FROM_MIME; }

    public static Encoder getMimeEncoder(int length, byte[] line) {
        Objects.requireNonNull(line);
        for (byte b : line) if (b > 0 && values(false)[b] >= 0) throw new IllegalArgumentException("Illegal base64 line separator character 0x" + Integer.toString(b, 16));
        length &= ~3;
        return length <= 0 ? PLAIN : new Encoder(false, line.clone(), length, true);
    }

    private static byte[] letters(boolean url) {
        byte[] out = new byte[64];
        for (int i = 0; i < 62; i++) out[i] = (byte) LETTERS.charAt(i);
        out[62] = (byte) (url ? '-' : '+');
        out[63] = (byte) (url ? '_' : '/');
        return out;
    }

    private static byte[] values(boolean url) {
        byte[] out = new byte[256], letters = letters(url);
        Arrays.fill(out, (byte) -1);
        for (int i = 0; i < 64; i++) out[letters[i]] = (byte) i;
        out['='] = -2;
        return out;
    }

    private static String text(byte[] bytes) { return new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1); }

    public static class Encoder {
        private final byte[] letters, line;
        private final boolean url, pads;
        private final int length;

        Encoder(boolean url, byte[] line, int length, boolean pads) {
            this.url = url;
            this.line = line;
            this.length = length;
            this.pads = pads;
            letters = letters(url);
        }

        private int size(int count) {
            int out = pads ? (count + 2) / 3 * 4 : count / 3 * 4 + (count % 3 == 0 ? 0 : count % 3 + 1);
            return length > 0 && out > 0 ? out + (out - 1) / length * line.length : out;
        }

        private int write(byte[] in, int from, int count, byte[] out) {
            int at = 0, row = 0;
            for (int i = from, end = from + count; i < end; i += 3) {
                if (length > 0 && row == length) {
                    for (byte b : line) out[at++] = b;
                    row = 0;
                }
                int left = end - i, bits = (in[i] & 255) << 16 | (left > 1 ? (in[i + 1] & 255) << 8 : 0) | (left > 2 ? in[i + 2] & 255 : 0);
                out[at++] = letters[bits >> 18];
                out[at++] = letters[bits >> 12 & 63];
                if (left > 1) out[at++] = letters[bits >> 6 & 63];
                else if (pads) out[at++] = '=';
                if (left > 2) out[at++] = letters[bits & 63];
                else if (pads) out[at++] = '=';
                row += 4;
            }
            return at;
        }

        public byte[] encode(byte[] in) {
            byte[] out = new byte[size(in.length)];
            write(in, 0, in.length, out);
            return out;
        }

        public int encode(byte[] in, byte[] out) {
            byte[] made = encode(in);
            if (out.length < made.length) throw new IllegalArgumentException("Output byte array is too small for encoding all input bytes");
            System.arraycopy(made, 0, out, 0, made.length);
            return made.length;
        }

        public String encodeToString(byte[] in) { return text(encode(in)); }

        public ByteBuffer encode(ByteBuffer in) {
            byte[] all = new byte[in.remaining()];
            in.get(all);
            return ByteBuffer.wrap(encode(all));
        }

        public Encoder withoutPadding() { return pads ? new Encoder(url, line, length, false) : this; }

        public OutputStream wrap(OutputStream to) {
            Objects.requireNonNull(to);
            return new OutputStream() {
                private final byte[] three = new byte[3];
                private int held, row;
                private boolean closed;

                private void send() throws IOException {
                    if (length > 0 && row == length) {
                        to.write(line);
                        row = 0;
                    }
                    byte[] four = new byte[4];
                    to.write(four, 0, Encoder.this.write(three, 0, held, four));
                    row += 4;
                    held = 0;
                }

                public void write(int b) throws IOException {
                    if (closed) throw new IOException("Stream is closed");
                    three[held++] = (byte) b;
                    if (held == 3) send();
                }

                public void write(byte[] in, int from, int count) throws IOException {
                    if (closed) throw new IOException("Stream is closed");
                    if (from < 0 || count < 0 || count > in.length - from) throw new ArrayIndexOutOfBoundsException();
                    for (int i = 0; i < count; i++) write(in[from + i]);
                }

                public void flush() throws IOException { to.flush(); }

                public void close() throws IOException {
                    if (closed) return;
                    closed = true;
                    if (held > 0) send();
                    to.close();
                }
            };
        }
    }

    public static class Decoder {
        private final byte[] values;
        private final boolean skips;

        Decoder(boolean url, boolean skips) {
            values = values(url);
            this.skips = skips;
        }

        public byte[] decode(byte[] in) {
            int count = in.length;
            if (count == 1 && !skips) throw new IllegalArgumentException("Input byte[] should at least have 2 bytes for base64 bytes");
            byte[] out = new byte[count / 4 * 3 + 3];
            int at = 0, bits = 0, shift = 18, i = 0;
            while (i < count) {
                int value = values[in[i++] & 255];
                if (value == -2) {
                    // One sign ends three letters, two end two.
                    if (shift == 6 && (i == count || in[i++] != '=') || shift == 18) throw new IllegalArgumentException("Input byte array has wrong 4-byte ending unit");
                    break;
                }
                if (value < 0) {
                    if (skips) continue;
                    throw new IllegalArgumentException("Illegal base64 character " + Integer.toString(in[i - 1] & 255, 16));
                }
                bits |= value << shift;
                shift -= 6;
                if (shift < 0) {
                    out[at++] = (byte) (bits >> 16);
                    out[at++] = (byte) (bits >> 8);
                    out[at++] = (byte) bits;
                    shift = 18;
                    bits = 0;
                }
            }
            if (shift == 6) {
                out[at++] = (byte) (bits >> 16);
            } else if (shift == 0) {
                out[at++] = (byte) (bits >> 16);
                out[at++] = (byte) (bits >> 8);
            } else if (shift == 12) {
                throw new IllegalArgumentException("Last unit does not have enough valid bits");
            }
            while (i < count) {
                if (skips && values[in[i++] & 255] < 0) continue;
                throw new IllegalArgumentException("Input byte array has incorrect ending byte at " + i);
            }
            return Arrays.copyOf(out, at);
        }

        public byte[] decode(String text) {
            byte[] bytes = new byte[text.length()];
            for (int i = 0; i < bytes.length; i++) bytes[i] = text.charAt(i) > 255 ? (byte) '?' : (byte) text.charAt(i);
            return decode(bytes);
        }

        public int decode(byte[] in, byte[] out) {
            byte[] made = decode(in);
            if (out.length < made.length) throw new IllegalArgumentException("Output byte array is too small for decoding all input bytes");
            System.arraycopy(made, 0, out, 0, made.length);
            return made.length;
        }

        public ByteBuffer decode(ByteBuffer in) {
            int from = in.position();
            byte[] all = new byte[in.remaining()];
            in.get(all);
            try {
                return ByteBuffer.wrap(decode(all));
            } catch (IllegalArgumentException e) {
                in.position(from);
                throw e;
            }
        }

        public InputStream wrap(InputStream from) {
            Objects.requireNonNull(from);
            return new InputStream() {
                private byte[] ready = new byte[0];
                private int at;
                private boolean ended, closed;

                private boolean fill() throws IOException {
                    byte[] four = new byte[4];
                    int held = 0;
                    while (held < 4 && !ended) {
                        int b = from.read();
                        if (b < 0) ended = true;
                        else if (skips && values[b] == -1) continue;
                        else if (values[b] == -1) throw new IOException("Illegal base64 character " + Integer.toString(b, 16));
                        else four[held++] = (byte) b;
                    }
                    if (held == 0) return false;
                    if (four[held - 1] == '=') ended = true;
                    try {
                        ready = decode(Arrays.copyOf(four, held));
                    } catch (IllegalArgumentException e) {
                        throw new IOException(e.getMessage(), e);
                    }
                    at = 0;
                    return ready.length > 0;
                }

                public int read() throws IOException {
                    if (closed) throw new IOException("Stream is closed");
                    return at < ready.length || fill() ? ready[at++] & 255 : -1;
                }

                public int read(byte[] out, int start, int count) throws IOException {
                    if (closed) throw new IOException("Stream is closed");
                    if (start < 0 || count < 0 || count > out.length - start) throw new IndexOutOfBoundsException();
                    int done = 0;
                    while (done < count && (at < ready.length || fill())) out[start + done++] = ready[at++];
                    return done == 0 && count > 0 ? -1 : done;
                }

                public int available() throws IOException { return ready.length - at; }

                public void close() throws IOException {
                    if (closed) return;
                    closed = true;
                    from.close();
                }
            };
        }
    }
}
