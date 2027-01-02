// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

import java.io.IOException;
import java.nio.ByteBuffer;

public interface ScatteringByteChannel extends ReadableByteChannel {
    long read(ByteBuffer[] out, int from, int count) throws IOException;
    long read(ByteBuffer[] out) throws IOException;
}
