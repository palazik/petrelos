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
}
